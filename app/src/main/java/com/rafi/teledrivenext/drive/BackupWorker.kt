package com.rafi.teledrivenext.drive

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import android.provider.MediaStore
import java.util.concurrent.TimeUnit

/** Periodic auto backup; reuses the single TDLib client via BackupEngine. */
class BackupWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = BackupStore(applicationContext).load()
        if (!settings.enabled || !settings.hasAnySource()) return Result.success()
        // Best effort: keep TDLib alive via the upload FGS. Starting an
        // FGS from background work can be restricted; WorkManager itself
        // still keeps this worker running either way.
        UploadQueue.backupActive.value = true
        UploadQueue.startService(applicationContext)
        val result = try {
            BackupEngine.run(applicationContext)
        } finally {
            UploadQueue.backupActive.value = false
        }
        // Re-arm the media-change trigger for the next new photo/video.
        BackupScheduler.scheduleTrigger(applicationContext, settings.wifiOnly)
        // Skipped reasons are recorded in BackupStore.lastResult by the engine.
        return if (result.failed > 0 && result.uploaded == 0) Result.retry() else Result.success()
    }
}

object BackupScheduler {
    private const val WORK_NAME = "teledrive_auto_backup"
    private const val TRIGGER_NAME = "teledrive_auto_backup_trigger"

    fun schedule(context: Context, wifiOnly: Boolean) {
        // Never crash the UI if WorkManager init fails on a device.
        runCatching { scheduleInternal(context, wifiOnly) }
        runCatching { scheduleTrigger(context, wifiOnly) }
    }

    /**
     * MediaStore change trigger (1.0.5, Dropbox/MEGA pattern): wakes a
     * one-time scan shortly after new photos/videos appear instead of
     * waiting for the 6h periodic run. Unique KEEP = never duplicates;
     * the scan itself is the existing cloud-aware dedupe path, so a
     * trigger with nothing new uploads nothing.
     */
    fun scheduleTrigger(context: Context, wifiOnly: Boolean) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .addContentUriTrigger(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true)
            .addContentUriTrigger(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
            .setTriggerContentUpdateDelay(60, TimeUnit.SECONDS)
            .setTriggerContentMaxDelay(15, TimeUnit.MINUTES)
            .build()
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            TRIGGER_NAME, ExistingWorkPolicy.KEEP, request,
        )
    }

    private fun scheduleInternal(context: Context, wifiOnly: Boolean) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<BackupWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request,
        )
    }

    fun cancel(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(TRIGGER_NAME)
        }
    }
}
