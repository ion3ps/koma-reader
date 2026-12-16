package com.koma.reader.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.koma.reader.data.local.PendingProgressDao
import com.koma.reader.data.model.ProgressDto
import com.koma.reader.data.remote.KavitaApi
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class ProgressSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val pendingProgressDao: PendingProgressDao,
    private val kavitaApi: KavitaApi
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val pending = pendingProgressDao.getAll()
        if (pending.isEmpty()) return Result.success()

        var anyFailed = false
        for (item in pending) {
            val ok = runCatching {
                val resp = kavitaApi.saveProgress(
                    ProgressDto(
                        volumeId = item.volumeId,
                        chapterId = item.chapterId,
                        pageNum = item.pageNum,
                        seriesId = item.seriesId,
                        libraryId = item.libraryId
                    )
                )
                resp.isSuccessful
            }.getOrDefault(false)

            if (ok) {
                pendingProgressDao.deleteSynced(item.chapterId, item.updatedAtMs)
            } else {
                anyFailed = true
            }
        }
        return if (anyFailed) Result.retry() else Result.success()
    }

    companion object {
        private const val UNIQUE_NAME = "koma_progress_sync"

        fun enqueue(workManager: WorkManager) {
            val request = OneTimeWorkRequestBuilder<ProgressSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            workManager.enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
