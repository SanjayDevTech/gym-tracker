package com.example.gymtracker.data.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.gymtracker.GymTrackerApp
import java.util.concurrent.TimeUnit

/** Automatic backup's choices: the interval in hours (0 = off). */
enum class BackupCadence(val hours: Int, val label: String) {
    Off(0, "Off"),
    Daily(24, "Daily"),
    Weekly(24 * 7, "Weekly");

    companion object {
        fun fromHours(hours: Int): BackupCadence = entries.firstOrNull { it.hours == hours } ?: Off
    }
}

/** Owns the one periodic job that writes automatic backups. */
class BackupScheduler(private val context: Context) {

    /** 0 cancels the job; anything else (re)schedules it, keeping its place if unchanged. */
    fun apply(intervalHours: Int) {
        val work = WorkManager.getInstance(context)
        if (intervalHours <= 0) {
            work.cancelUniqueWork(WORK_NAME)
            return
        }
        // Not time-critical: wait out a low battery or full storage rather than add to them.
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .setRequiresStorageNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<BackupWorker>(intervalHours.toLong(), TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        work.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    private companion object {
        const val WORK_NAME = "automatic-backup"
    }
}

/** One automatic backup per run; retried later if the write fails. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? GymTrackerApp ?: return Result.success()
        return if (app.container.backup.saveLocalBackup().isSuccess) Result.success() else Result.retry()
    }
}
