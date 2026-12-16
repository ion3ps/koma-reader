package com.koma.reader.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.koma.reader.data.model.DownloadStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeries(series: List<CachedSeriesEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSingle(series: CachedSeriesEntity)

    @Query("SELECT * FROM cached_series WHERE id = :seriesId")
    fun observeSeries(seriesId: Int): Flow<CachedSeriesEntity?>

    @Query("SELECT * FROM cached_series WHERE id = :seriesId")
    suspend fun getSeries(seriesId: Int): CachedSeriesEntity?

    @Query("SELECT * FROM cached_series ORDER BY lastUpdatedMs DESC")
    fun observeAllSeries(): Flow<List<CachedSeriesEntity>>

    @Query(
        """
        SELECT DISTINCT s.* FROM cached_series s
        INNER JOIN cached_chapters c ON c.seriesId = s.id
        WHERE c.downloadStatus = 'DOWNLOADED'
        ORDER BY s.name ASC
        """
    )
    fun observeDownloadedSeries(): Flow<List<CachedSeriesEntity>>
}

@Dao
interface ChapterDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapters(chapters: List<CachedChapterEntity>)

    @Query("SELECT * FROM cached_chapters WHERE seriesId = :seriesId ORDER BY volumeNumber ASC, sortOrder ASC, id ASC")
    fun observeChaptersForSeries(seriesId: Int): Flow<List<CachedChapterEntity>>

    @Query("SELECT * FROM cached_chapters WHERE seriesId = :seriesId ORDER BY volumeNumber ASC, sortOrder ASC, id ASC")
    suspend fun getChaptersForSeries(seriesId: Int): List<CachedChapterEntity>

    @Query("SELECT * FROM cached_chapters WHERE id = :chapterId")
    suspend fun getChapter(chapterId: Int): CachedChapterEntity?

    @Query("SELECT * FROM cached_chapters WHERE id = :chapterId")
    fun observeChapter(chapterId: Int): Flow<CachedChapterEntity?>

    @Query("UPDATE cached_chapters SET pagesRead = :pagesRead WHERE id = :chapterId")
    suspend fun updatePagesRead(chapterId: Int, pagesRead: Int)

    @Query(
        """
        UPDATE cached_chapters
        SET downloadStatus = :status, downloadedPages = :downloadedPages, sizeBytes = :sizeBytes
        WHERE id = :chapterId
        """
    )
    suspend fun updateDownloadState(
        chapterId: Int,
        status: DownloadStatus,
        downloadedPages: Int,
        sizeBytes: Long
    )

    @Query("UPDATE cached_chapters SET downloadStatus = :status WHERE id = :chapterId")
    suspend fun updateDownloadStatus(chapterId: Int, status: DownloadStatus)

    @Query(
        """
        SELECT * FROM cached_chapters
        WHERE downloadStatus IN ('QUEUED', 'DOWNLOADING', 'FAILED')
        ORDER BY seriesId ASC, volumeNumber ASC, sortOrder ASC
        """
    )
    fun observeActiveDownloads(): Flow<List<CachedChapterEntity>>

    @Query(
        """
        SELECT * FROM cached_chapters
        WHERE downloadStatus = 'DOWNLOADED'
        ORDER BY seriesId ASC, volumeNumber ASC, sortOrder ASC
        """
    )
    fun observeDownloadedChapters(): Flow<List<CachedChapterEntity>>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM cached_chapters WHERE downloadStatus = 'DOWNLOADED'")
    fun observeTotalDownloadedBytes(): Flow<Long>
}

@Dao
interface ReaderSettingsDao {
    @Query("SELECT * FROM series_reader_settings WHERE seriesId = :seriesId")
    fun observeSettings(seriesId: Int): Flow<SeriesReaderSettingsEntity?>

    @Query("SELECT * FROM series_reader_settings WHERE seriesId = :seriesId")
    suspend fun getSettings(seriesId: Int): SeriesReaderSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: SeriesReaderSettingsEntity)
}

@Dao
interface PendingProgressDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: PendingProgressEntity)

    @Query("SELECT * FROM pending_progress ORDER BY updatedAtMs ASC")
    suspend fun getAll(): List<PendingProgressEntity>

    @Query("DELETE FROM pending_progress WHERE chapterId = :chapterId AND updatedAtMs <= :updatedAtMs")
    suspend fun deleteSynced(chapterId: Int, updatedAtMs: Long)

    @Query("SELECT COUNT(*) FROM pending_progress")
    fun observePendingCount(): Flow<Int>
}

@Dao
interface BookmarkDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: PageBookmarkEntity)

    @Query("DELETE FROM page_bookmarks WHERE chapterId = :chapterId AND pageIndex = :pageIndex")
    suspend fun delete(chapterId: Int, pageIndex: Int)

    @Query("SELECT * FROM page_bookmarks WHERE seriesId = :seriesId ORDER BY createdAtMs DESC")
    fun observeForSeries(seriesId: Int): Flow<List<PageBookmarkEntity>>

    @Query("SELECT * FROM page_bookmarks WHERE chapterId = :chapterId ORDER BY pageIndex ASC")
    fun observeForChapter(chapterId: Int): Flow<List<PageBookmarkEntity>>
}
