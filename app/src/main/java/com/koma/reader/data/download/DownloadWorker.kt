package com.koma.reader.data.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.koma.reader.data.local.ChapterDao
import com.koma.reader.data.model.DownloadStatus
import com.koma.reader.data.remote.KavitaApi
import com.koma.reader.data.remote.KavitaImageUrlProvider
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicInteger

@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val chapterDao: ChapterDao,
    private val kavitaApi: KavitaApi,
    private val imageUrlProvider: KavitaImageUrlProvider,
    private val okHttpClient: OkHttpClient,
    private val storage: DownloadStorage
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val seriesId = inputData.getInt(KEY_SERIES_ID, -1)
        val chapterId = inputData.getInt(KEY_CHAPTER_ID, -1)
        if (seriesId <= 0 || chapterId <= 0) return@withContext Result.failure()

        val cached = chapterDao.getChapter(chapterId)
        val totalPages = if (cached != null && cached.pages > 0) {
            cached.pages
        } else {
            runCatching { kavitaApi.getChapterInfo(chapterId).pages }.getOrDefault(0)
        }

        if (totalPages <= 0) {
            chapterDao.updateDownloadStatus(chapterId, DownloadStatus.FAILED)
            return@withContext Result.failure()
        }

        val chapterLabel = cached?.title?.ifBlank { "Chapter ${cached.number}" } ?: "Chapter $chapterId"
        ensureNotificationChannel()
        setForeground(createForegroundInfo(chapterId, chapterLabel, 0, totalPages))

        val dir = storage.chapterDir(seriesId, chapterId).apply { mkdirs() }
        storage.completeMarker(seriesId, chapterId).delete()
        chapterDao.updateDownloadState(chapterId, DownloadStatus.DOWNLOADING, 0, 0L)

        val completed = AtomicInteger(0)
        val semaphore = Semaphore(3)

        val allSucceeded = try {
            coroutineScope {
                (0 until totalPages).map { page ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            if (isStopped) return@withPermit false
                            val target = storage.pageFile(seriesId, chapterId, page)
                            if (!target.exists() || target.length() == 0L) {
                                val url = imageUrlProvider.readerPage(chapterId, page)
                                if (url.isBlank()) return@withPermit false
                                val req = Request.Builder().url(url).build()
                                val ok = okHttpClient.newCall(req).execute().use { resp ->
                                    if (!resp.isSuccessful) return@use false
                                    val body = resp.body ?: return@use false
                                    val temp = java.io.File(dir, "${target.name}.tmp")
                                    FileOutputStream(temp).use { out ->
                                        body.byteStream().copyTo(out)
                                    }
                                    temp.renameTo(target)
                                }
                                if (!ok) return@withPermit false
                            }
                            val done = completed.incrementAndGet()
                            if (done % 3 == 0 || done == totalPages) {
                                val bytes = storage.computeChapterSizeBytes(seriesId, chapterId)
                                chapterDao.updateDownloadState(chapterId, DownloadStatus.DOWNLOADING, done, bytes)
                                setForeground(createForegroundInfo(chapterId, chapterLabel, done, totalPages))
                            }
                            true
                        }
                    }
                }.awaitAll().all { it }
            }
        } catch (_: Exception) {
            false
        }

        if (allSucceeded && !isStopped) {
            storage.completeMarker(seriesId, chapterId).createNewFile()
            val bytes = storage.computeChapterSizeBytes(seriesId, chapterId)
            chapterDao.updateDownloadState(chapterId, DownloadStatus.DOWNLOADED, totalPages, bytes)
            Result.success()
        } else {
            val bytes = storage.computeChapterSizeBytes(seriesId, chapterId)
            chapterDao.updateDownloadState(
                chapterId,
                if (isStopped) DownloadStatus.NOT_DOWNLOADED else DownloadStatus.FAILED,
                completed.get(),
                bytes
            )
            if (isStopped) Result.failure() else Result.retry()
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Chapter Downloads",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
    }

    private fun createForegroundInfo(
        chapterId: Int,
        label: String,
        progress: Int,
        max: Int
    ): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading $label")
            .setContentText("$progress / $max pages")
            .setProgress(max, progress, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_BASE_ID + (chapterId % 1000),
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_BASE_ID + (chapterId % 1000), notification)
        }
    }

    companion object {
        const val KEY_SERIES_ID = "series_id"
        const val KEY_CHAPTER_ID = "chapter_id"
        private const val CHANNEL_ID = "koma_downloads"
        private const val NOTIFICATION_BASE_ID = 4100
    }
}
