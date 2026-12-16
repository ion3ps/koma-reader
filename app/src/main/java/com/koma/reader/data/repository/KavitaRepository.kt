package com.koma.reader.data.repository

import androidx.work.WorkManager
import com.koma.reader.data.download.DownloadStorage
import com.koma.reader.data.local.AuthStore
import com.koma.reader.data.local.CachedChapterEntity
import com.koma.reader.data.local.CachedSeriesEntity
import com.koma.reader.data.local.ChapterDao
import com.koma.reader.data.local.PendingProgressDao
import com.koma.reader.data.local.PendingProgressEntity
import com.koma.reader.data.local.ReaderSettingsDao
import com.koma.reader.data.local.SeriesDao
import com.koma.reader.data.local.SeriesReaderSettingsEntity
import com.koma.reader.data.model.ChapterInfoDto
import com.koma.reader.data.model.CollectionDto
import com.koma.reader.data.model.DownloadStatus
import com.koma.reader.data.model.FilterStatementDto
import com.koma.reader.data.model.FilterV2Dto
import com.koma.reader.data.model.LibraryDto
import com.koma.reader.data.model.LoginRequest
import com.koma.reader.data.model.MarkMultipleReadRequest
import com.koma.reader.data.model.MarkSeriesReadRequest
import com.koma.reader.data.model.ProgressDto
import com.koma.reader.data.model.ReadingListDto
import com.koma.reader.data.model.ReadingListItemDto
import com.koma.reader.data.model.RecentlyAddedItemDto
import com.koma.reader.data.model.SearchResultGroupDto
import com.koma.reader.data.model.SeriesDto
import com.koma.reader.data.model.SeriesMetadataDto
import com.koma.reader.data.model.SortOptionsDto
import com.koma.reader.data.model.UserDto
import com.koma.reader.data.model.VolumeDto
import com.koma.reader.data.model.WantToReadRequest
import com.koma.reader.data.remote.KavitaApi
import com.koma.reader.data.sync.ProgressSyncWorker
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

data class HomeFeed(
    val onDeck: List<SeriesDto>,
    val recentlyUpdated: List<RecentlyAddedItemDto>,
    val recentlyAdded: List<SeriesDto>,
    val wantToRead: List<SeriesDto>
)

data class SeriesFullBundle(
    val series: CachedSeriesEntity,
    val metadata: SeriesMetadataDto?,
    val volumes: List<VolumeDto>,
    val isWantToRead: Boolean
)

@Singleton
class KavitaRepository @Inject constructor(
    private val api: KavitaApi,
    private val authStore: AuthStore,
    private val seriesDao: SeriesDao,
    private val chapterDao: ChapterDao,
    private val readerSettingsDao: ReaderSettingsDao,
    private val pendingProgressDao: PendingProgressDao,
    private val downloadStorage: DownloadStorage,
    private val workManager: WorkManager
) {
    suspend fun login(serverUrl: String, username: String, password: String): Result<UserDto> = runCatching {
        val normalized = AuthStore.normalizeServerUrl(serverUrl)
        require(normalized.startsWith("https://")) { "Server URL must use HTTPS" }
        authStore.setPendingServerUrl(normalized)
        val user = api.login(LoginRequest(username = username.trim(), password = password))
        require(user.token.isNotBlank()) { "Server returned an empty auth token" }
        authStore.saveSession(
            serverUrl = normalized,
            username = user.username.ifBlank { username.trim() },
            token = user.token,
            refreshToken = user.refreshToken,
            apiKey = user.apiKey
        )
        user
    }

    fun logout() {
        authStore.clearSession()
    }

    suspend fun loadHomeFeed(): Result<HomeFeed> = runCatching {
        val onDeck = runCatching { api.getOnDeck() }.getOrDefault(emptyList())
        val updated = runCatching { api.getRecentlyUpdated() }.getOrDefault(emptyList())
        val added = runCatching { api.getRecentlyAdded() }.getOrDefault(emptyList())
        val wantToRead = runCatching { api.getWantToRead() }.getOrDefault(emptyList())

        val toCache = (onDeck + added + wantToRead).distinctBy { it.id }.map { it.toEntity() }
        if (toCache.isNotEmpty()) {
            seriesDao.upsertSeries(toCache)
        }

        HomeFeed(
            onDeck = onDeck,
            recentlyUpdated = updated,
            recentlyAdded = added,
            wantToRead = wantToRead
        )
    }

    suspend fun getLibraries(): Result<List<LibraryDto>> = runCatching {
        api.getLibraries()
    }

    suspend fun getLibrarySeries(
        libraryId: Int?,
        sortField: Int = 1,
        ascending: Boolean = true,
        readStatusFilter: Int? = null,
        collectionId: Int? = null
    ): Result<List<SeriesDto>> = runCatching {
        val statements = buildList {
            if (libraryId != null && libraryId > 0) {
                add(FilterStatementDto(comparison = 0, field = 19, value = libraryId.toString()))
            }
            if (collectionId != null && collectionId > 0) {
                add(FilterStatementDto(comparison = 5, field = 17, value = collectionId.toString()))
            }
            when (readStatusFilter) {
                1 -> add(FilterStatementDto(comparison = 0, field = 20, value = "0")) // Unread
                2 -> add(FilterStatementDto(comparison = 1, field = 20, value = "0")) // In progress / read
                3 -> add(FilterStatementDto(comparison = 0, field = 20, value = "100")) // Completed
            }
        }
        val filter = FilterV2Dto(
            statements = statements,
            sortOptions = SortOptionsDto(sortField = sortField, isAscending = ascending)
        )
        val list = api.getAllSeries(pageNumber = 1, pageSize = 200, filter = filter)
        if (list.isNotEmpty()) {
            seriesDao.upsertSeries(list.map { it.toEntity() })
        }
        list
    }

    suspend fun getCollections(): Result<List<CollectionDto>> = runCatching {
        api.getCollections()
    }

    suspend fun getReadingLists(): Result<List<ReadingListDto>> = runCatching {
        api.getReadingLists()
    }

    suspend fun getReadingListItems(readingListId: Int): Result<List<ReadingListItemDto>> = runCatching {
        api.getReadingListItems(readingListId)
    }

    suspend fun search(query: String): Result<SearchResultGroupDto> = runCatching {
        api.search(query.trim())
    }

    suspend fun loadSeriesFull(seriesId: Int): Result<SeriesFullBundle> = runCatching {
        val remoteSeries = runCatching { api.getSeries(seriesId) }.getOrNull()
        val metadata = runCatching { api.getSeriesMetadata(seriesId) }.getOrNull()
        val volumes = runCatching { api.getVolumes(seriesId) }.getOrNull()
        val wantToRead = runCatching { api.isWantToRead(seriesId) }.getOrDefault(false)

        if (remoteSeries != null) {
            val entity = remoteSeries.toEntity(metadata)
            seriesDao.upsertSingle(entity)
        }

        if (volumes != null) {
            val existing = chapterDao.getChaptersForSeries(seriesId).associateBy { it.id }
            val chapters = volumes.flatMap { volume ->
                volume.chapters.map { ch ->
                    val prev = existing[ch.id]
                    val downloadedOnDisk = downloadStorage.isChapterDownloaded(seriesId, ch.id)
                    val resolvedStatus = when {
                        downloadedOnDisk -> DownloadStatus.DOWNLOADED
                        prev?.downloadStatus == DownloadStatus.DOWNLOADING ||
                            prev?.downloadStatus == DownloadStatus.QUEUED -> prev.downloadStatus
                        else -> DownloadStatus.NOT_DOWNLOADED
                    }
                    CachedChapterEntity(
                        id = ch.id,
                        seriesId = seriesId,
                        volumeId = volume.id,
                        volumeName = volume.displayName,
                        volumeNumber = volume.minNumber,
                        number = ch.number,
                        title = ch.displayTitle,
                        sortOrder = ch.sortOrder,
                        pages = ch.pages,
                        pagesRead = maxOf(ch.pagesRead, prev?.pagesRead ?: 0),
                        isSpecial = ch.isSpecial,
                        downloadStatus = resolvedStatus,
                        downloadedPages = if (downloadedOnDisk) ch.pages else (prev?.downloadedPages ?: 0),
                        sizeBytes = if (downloadedOnDisk) {
                            prev?.sizeBytes?.takeIf { it > 0 } ?: downloadStorage.computeChapterSizeBytes(seriesId, ch.id)
                        } else 0L,
                        pinnedOffline = prev?.pinnedOffline ?: false
                    )
                }
            }
            if (chapters.isNotEmpty()) {
                chapterDao.upsertChapters(chapters)
            }
        }

        val cachedSeries = seriesDao.getSeries(seriesId)
            ?: throw IllegalStateException("Series #$seriesId unavailable offline")

        SeriesFullBundle(
            series = cachedSeries,
            metadata = metadata,
            volumes = volumes.orEmpty(),
            isWantToRead = wantToRead
        )
    }

    fun observeSeries(seriesId: Int): Flow<CachedSeriesEntity?> = seriesDao.observeSeries(seriesId)

    fun observeChapters(seriesId: Int): Flow<List<CachedChapterEntity>> =
        chapterDao.observeChaptersForSeries(seriesId)

    fun observeDownloadedSeries(): Flow<List<CachedSeriesEntity>> = seriesDao.observeDownloadedSeries()

    fun observeActiveDownloads(): Flow<List<CachedChapterEntity>> = chapterDao.observeActiveDownloads()

    fun observeDownloadedChapters(): Flow<List<CachedChapterEntity>> = chapterDao.observeDownloadedChapters()

    fun observeTotalDownloadedBytes(): Flow<Long> = chapterDao.observeTotalDownloadedBytes()

    fun observePendingSyncCount(): Flow<Int> = pendingProgressDao.observePendingCount()

    suspend fun getChapterInfoOrCached(chapterId: Int): ChapterInfoDto? {
        val remote = runCatching { api.getChapterInfo(chapterId) }.getOrNull()
        if (remote != null) return remote
        val local = chapterDao.getChapter(chapterId) ?: return null
        val series = seriesDao.getSeries(local.seriesId)
        return ChapterInfoDto(
            chapterNumber = local.number,
            volumeNumber = local.volumeName,
            volumeId = local.volumeId,
            seriesName = series?.name.orEmpty(),
            seriesId = local.seriesId,
            libraryId = series?.libraryId ?: 0,
            chapterTitle = local.title,
            pages = local.pages,
            isSpecial = local.isSpecial
        )
    }

    suspend fun getChapterProgress(chapterId: Int): Int {
        val local = chapterDao.getChapter(chapterId)?.pagesRead ?: 0
        val remote = runCatching { api.getProgress(chapterId).pageNum }.getOrNull()
        return if (remote != null) maxOf(local, remote) else local
    }

    suspend fun saveProgress(
        seriesId: Int,
        volumeId: Int,
        chapterId: Int,
        libraryId: Int,
        pageNum: Int
    ) {
        chapterDao.updatePagesRead(chapterId, pageNum)
        val synced = runCatching {
            api.saveProgress(
                ProgressDto(
                    volumeId = volumeId,
                    chapterId = chapterId,
                    pageNum = pageNum,
                    seriesId = seriesId,
                    libraryId = libraryId
                )
            ).isSuccessful
        }.getOrDefault(false)

        if (!synced) {
            pendingProgressDao.upsert(
                PendingProgressEntity(
                    chapterId = chapterId,
                    seriesId = seriesId,
                    volumeId = volumeId,
                    libraryId = libraryId,
                    pageNum = pageNum
                )
            )
            ProgressSyncWorker.enqueue(workManager)
        }
    }

    suspend fun toggleWantToRead(seriesId: Int, wantToRead: Boolean): Result<Boolean> = runCatching {
        val req = WantToReadRequest(listOf(seriesId))
        val resp = if (wantToRead) api.addWantToRead(req) else api.removeWantToRead(req)
        require(resp.isSuccessful) { "Failed to update Want to Read" }
        wantToRead
    }

    suspend fun markSeriesRead(seriesId: Int, read: Boolean): Result<Unit> = runCatching {
        val req = MarkSeriesReadRequest(seriesId)
        val resp = if (read) api.markSeriesRead(req) else api.markSeriesUnread(req)
        require(resp.isSuccessful) { "Failed to update series read status" }
        val chapters = chapterDao.getChaptersForSeries(seriesId)
        chapters.forEach { ch ->
            chapterDao.updatePagesRead(ch.id, if (read) ch.pages else 0)
        }
    }

    suspend fun markChaptersRead(seriesId: Int, chapterIds: List<Int>, read: Boolean): Result<Unit> = runCatching {
        val req = MarkMultipleReadRequest(seriesId = seriesId, chapterIds = chapterIds)
        val resp = if (read) api.markMultipleRead(req) else api.markMultipleUnread(req)
        require(resp.isSuccessful) { "Failed to update chapter read status" }
        chapterIds.forEach { id ->
            val ch = chapterDao.getChapter(id)
            if (ch != null) {
                chapterDao.updatePagesRead(id, if (read) ch.pages else 0)
            }
        }
    }

    suspend fun removeFromOnDeck(seriesId: Int): Result<Unit> = runCatching {
        val resp = api.removeFromOnDeck(seriesId)
        require(resp.isSuccessful) { "Failed to remove from On Deck" }
    }

    fun observeSeriesReaderSettings(seriesId: Int): Flow<SeriesReaderSettingsEntity?> =
        readerSettingsDao.observeSettings(seriesId)

    suspend fun saveSeriesReaderSettings(settings: SeriesReaderSettingsEntity) {
        readerSettingsDao.upsert(settings)
    }

    private fun SeriesDto.toEntity(metadata: SeriesMetadataDto? = null): CachedSeriesEntity {
        return CachedSeriesEntity(
            id = id,
            name = name,
            libraryId = libraryId,
            libraryName = libraryName,
            pages = pages,
            pagesRead = pagesRead,
            summary = metadata?.summary,
            releaseYear = metadata?.releaseYear ?: 0,
            genresCsv = metadata?.genres?.joinToString(",") { it.title }.orEmpty(),
            writersCsv = metadata?.writers?.joinToString(",") { it.name }.orEmpty(),
            lastUpdatedMs = System.currentTimeMillis()
        )
    }
}
