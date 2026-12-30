package com.example.rentmanagement.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.rentmanagement.data.local.AppDatabase
import com.example.rentmanagement.data.repository.DailyRentRunResult
import com.example.rentmanagement.data.repository.RoomLedgerRepository
import com.example.rentmanagement.data.repository.TenantDueSummary
import java.time.LocalDate

class DailyRentWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val database = AppDatabase.getInstance(applicationContext)
        val result = RoomLedgerRepository(database).runDailyMaintenance(LocalDate.now())
        notifyDueTenants(result)
        return Result.success()
    }

    private fun notifyDueTenants(result: DailyRentRunResult) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Rent reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val notifications = NotificationManagerCompat.from(applicationContext)
        if (result.tenantsDue.isEmpty()) {
            notifications.cancel(NOTIFICATION_ID)
            return
        }

        val names = result.tenantsDue.map(TenantDueSummary::tenantName)
        val inbox = NotificationCompat.InboxStyle()
            .setSummaryText("${names.size} tenant(s) have rent due today or overdue")
        names.take(MAX_NOTIFICATION_LINES).forEach { inbox.addLine(it) }
        if (names.size > MAX_NOTIFICATION_LINES) {
            inbox.addLine("And ${names.size - MAX_NOTIFICATION_LINES} more")
        }
        val content = names.take(MAX_NOTIFICATION_LINES).joinToString()
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Rent due today or overdue")
            .setContentText(content)
            .setStyle(inbox)
            .setAutoCancel(true)
            .build()
        notifications.notify(NOTIFICATION_ID, notification)
    }

    private companion object {
        const val CHANNEL_ID = "rent_due_reminders"
        const val NOTIFICATION_ID = 1001
        const val MAX_NOTIFICATION_LINES = 5
    }
}
