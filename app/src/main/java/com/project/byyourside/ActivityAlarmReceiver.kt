package com.project.byyourside

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

import androidx.core.app.NotificationCompat

class ActivityAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val activityId = intent.getStringExtra("activity_id") ?: return
        val activityTitle = intent.getStringExtra("activity_title") ?: "Attività"

        showNotification(context, activityId, activityTitle)
    }

    private fun showNotification(context: Context, activityId: String, activityTitle: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        createNotificationChannel(notificationManager)

        val contentIntent = Intent(context, HomeUser::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("activity_id", activityId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            activityId.hashCode(),
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, "ALARM_CHANNEL")
            .setContentTitle("📋 È il momento!")
            .setContentText("Attività: $activityTitle")
            .setSmallIcon(R.drawable.ic_notifications) // Assicurati di avere questa icona
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setStyle(NotificationCompat.BigTextStyle().bigText("È il momento di iniziare l'attività: $activityTitle"))
            .build()

        notificationManager.notify(activityId.hashCode(), notification)

    }

    private fun createNotificationChannel(notificationManager: NotificationManager) {
        val channel = NotificationChannel(
            "ALARM_CHANNEL",
            "Allarmi Attività",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifiche per gli allarmi delle attività"
            enableVibration(true)
        }
        notificationManager.createNotificationChannel(channel)
    }
}