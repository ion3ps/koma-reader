package com.koma.reader.data.download

import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.koma.reader.data.local.CachedChapterEntity
import com.koma.reader.data.local.ChapterDao
import com.koma.reader.data.local.PreferencesStore
import com.koma.reader.data.model.DownloadStatus
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadManager @Inject constructor(
    private val workManager: WorkManager,
    private val chapterDao: ChapterDao,
    private val storage: DownloadStorage,
    private val preferencesStore: PreferencesStore
) {
    suspend fun enqueueChapter(seriesId: Int, chapterId: Int) {
        if (storage.isChapterDownloaded(seriesId, chapterId)) {
            val bytes = storage.computeChapterSizeBytes(seriesId, chapterId)
            val pages = chapterDao.getChapter(chapterId)?.pages ?: 0
            chapterDao.updateDownloadState(chapterId, DownloadStatus.DOWNLOADED, pages, bytes)
            return
        }

        val prefs = preferencesStore.preferences.first()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (prefs.wifiOnlyDownloads) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .build()

        chapterDao.updateDownloadStatus(chapterId, DownloadStatus.QUEUED)

        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(
                Data.Builder()
                    .putInt(DownloadWorker.KEY_SERIES_ID, seriesId)
                    .putInt(DownloadWorker.KEY_CHAPTER_ID, chapterId)
                    .build()
            )
            .setConstraints(constraints)
            .addTag(workTagForChapter(chapterId))
            .addTag(WORK_TAG_ALL_DOWNLOADS)
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName(chapterId),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    suspend fun enqueueChapters(seriesId: Int, chapterIds: List<Int>) {
        chapterIds.forEach { chapterId ->
            enqueueChapter(seriesId, chapterId)
        }
    }

    suspend fun autoDownloadNextChapters(seriesId: Int, currentChapterId: Int) {
        val prefs = preferencesStore.preferences.first()
        val count = prefs.autoDownloadNextCount
        if (count <= 0) return

        val chapters = chapterDao.getChaptersForSeries(seriesId)
        val idx = chapters.indexOfFirst { it.id == currentChapterId }
        if (idx < 0) return

        chapters.drop(idx + 1)
            .take(count)
            .filter { it.downloadStatus == DownloadStatus.NOT_DOWNLOADED || it.downloadStatus == DownloadStatus.FAILED }
            .forEach { next ->
                enqueueChapter(seriesId, next.id)
            }
    }

    suspend fun handleChapterFinished(chapter: CachedChapterEntity) {
        val prefs = preferencesStore.preferences.first()
        if (prefs.autoDeleteAfterRead && !chapter.pinnedOffline && chapter.downloadStatus == DownloadStatus.DOWNLOADED) {
            deleteChapter(chapter.seriesId, chapter.id)
        }
    }

    suspend fun cancelChapter(chapterId: Int) {
        workManager.cancelUniqueWork(uniqueWorkName(chapterId))
        val chapter = chapterDao.getChapter(chapterId)
        if (chapter != null && chapter.downloadStatus != DownloadStatus.DOWNLOADED) {
            storage.deleteChapter(chapter.seriesId, chapterId)
            chapterDao.updateDownloadState(chapterId, DownloadStatus.NOT_DOWNLOADED, 0, 0L)
        }
    }

    suspend fun deleteChapter(seriesId: Int, chapterId: Int) {
        workManager.cancelUniqueWork(uniqueWorkName(chapterId))
        storage.deleteChapter(seriesId, chapterId)
        chapterDao.updateDownloadState(chapterId, DownloadStatus.NOT_DOWNLOADED, 0, 0L)
    }

    suspend fun deleteSeriesDownloads(seriesId: Int) {
        val chapters = chapterDao.getChaptersForSeries(seriesId)
        chapters.forEach { chapter ->
            workManager.cancelUniqueWork(uniqueWorkName(chapter.id))
            chapterDao.updateDownloadState(chapter.id, DownloadStatus.NOT_DOWNLOADED, 0, 0L)
        }
        storage.deleteSeries(seriesId)
    }

    companion object {
        private const val WORK_TAG_ALL_DOWNLOADS = "koma_all_downloads"
        private fun uniqueWorkName(chapterId: Int) = "koma_dl_chapter_$chapterId"
        private fun workTagForChapter(chapterId: Int) = "koma_dl_$chapterId"
    }
}
