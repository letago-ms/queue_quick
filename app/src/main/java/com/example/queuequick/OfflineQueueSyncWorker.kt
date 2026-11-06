package com.example.queuequick

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class OfflineQueueSyncWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    override fun doWork(): Result {
        if (!NetworkUtils.isNetworkAvailable(applicationContext)) return Result.retry()

        // Firestore callbacks are asynchronous, but WorkManager needs a synchronous result.
        val finished = CountDownLatch(1)
        val successful = AtomicBoolean(false)
        OfflineSyncManager.syncOfflineActions(applicationContext, onComplete = {
            successful.set(it)
            finished.countDown()
        })

        return try {
            // Retry rather than dropping pending actions if syncing stalls or encounters an error.
            if (!finished.await(8, TimeUnit.MINUTES) || !successful.get()) {
                Result.retry()
            } else {
                Result.success()
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "offline_queue_sync"

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<OfflineQueueSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                // Append new requests so already queued ticket actions keep their order.
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
        }
    }
}

object OfflineQueueSyncScheduler {
    fun enqueue(context: Context) = OfflineQueueSyncWorker.enqueue(context)
}
