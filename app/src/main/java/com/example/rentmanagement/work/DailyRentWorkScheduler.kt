package com.example.rentmanagement.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object DailyRentWorkScheduler {
    private const val PERIODIC_WORK_NAME = "daily-rent-maintenance"
    private const val INITIAL_WORK_NAME = "daily-rent-maintenance-initial"

    fun enqueue(context: Context) {
        val workManager = WorkManager.getInstance(context)
        val nextMidnight = LocalDate.now(ZoneId.systemDefault())
            .plusDays(1)
            .atStartOfDay(ZoneId.systemDefault())
        val initialDelay = Duration.between(ZonedDateTime.now(), nextMidnight).toMillis()
            .coerceAtLeast(0)

        val periodicWork = PeriodicWorkRequestBuilder<DailyRentWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicWork,
        )

        workManager.enqueueUniqueWork(
            INITIAL_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<DailyRentWorker>().build(),
        )
    }
}
