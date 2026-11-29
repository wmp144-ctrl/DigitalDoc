package com.digitaldoc.manager.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val settings = ServiceLocator.settings
        if (!settings.notificationsEnabled.value) return Result.success()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }

        return try {
            val until = Formats.todayStartUtc() +
                settings.reminderDays.value * 86_400_000L
            val dao = ServiceLocator.db.documentDao()
            val documents = dao.getUnnotifiedExpiring(until)
            val now = System.currentTimeMillis()
            documents.take(10).forEach { document ->
                val expiry = document.expiryDate ?: return@forEach
                NotificationHelper.showExpiryNotification(
                    applicationContext,
                    document,
                    Formats.daysUntil(expiry)
                )
                dao.markReminded(document.id, now)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object ReminderScheduler {
    private const val UNIQUE_WORK_NAME = "digital_docs_expiry_reminders"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
