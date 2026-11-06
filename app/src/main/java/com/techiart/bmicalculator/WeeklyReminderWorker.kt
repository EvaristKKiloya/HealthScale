package com.techiart.bmicalculator

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Worker
import androidx.work.WorkerParameters

class WeeklyReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Weekly reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        manager.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("HealthScale check-in")
                .setContentText("Take a moment to record this week's measurement.")
                .setAutoCancel(true)
                .build()
        )
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "healthscale-weekly-reminder"
        private const val CHANNEL_ID = "weekly-reminders"
        private const val NOTIFICATION_ID = 7001
    }
}
