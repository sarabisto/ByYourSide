package com.project.byyourside.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.R
import com.project.byyourside.ui.home.HomeUser

class AlarmReceiver : BroadcastReceiver() {

    private val db = FirebaseFirestore.getInstance()

    override fun onReceive(context: Context, intent: Intent) {
        val activityId = intent.getStringExtra("activityId")
        val title = intent.getStringExtra("title")
        val body = intent.getStringExtra("body")

        Log.d("AlarmReceiver", "Allarme ricevuto per: $title")

        if (activityId != null && title != null && body != null) {
            showNotification(context, body, activityId)
            updateAlarmStatus(activityId)
        }
    }

    private fun showNotification(context: Context, body: String, activityId: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Prendi i testi tradotti
        val channelName = context.getString(R.string.alarm_channel_name)
        val channelDescription = context.getString(R.string.alarm_channel_description)
        val notificationTitle = context.getString(R.string.alarm_notification_title)

        // Crea il canale di notifica
        val channel = NotificationChannel(
            "ALARM_CHANNEL",
            channelName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = channelDescription
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 200, 500)
        }
        notificationManager.createNotificationChannel(channel)

        // Intent per aprire l'app al click
        val mainIntent = Intent(context, HomeUser::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            activityId.hashCode(),
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Notifica
        val notification = NotificationCompat.Builder(context, "ALARM_CHANNEL")
            .setContentTitle(notificationTitle)   // <-- Tradotto
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSmallIcon(R.drawable.ic_notifications)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            .build()

        notificationManager.notify(activityId.hashCode(), notification)
    }

    private fun updateAlarmStatus(activityId: String) {
        db.collection("alarms").document(activityId)
            .get()
            .addOnSuccessListener { document ->
                val repeatDays = document.get("repeatDays") as? List<Any?> ?: emptyList()

                // Disabilita solo se NON è un allarme ripetitivo
                if (repeatDays.isEmpty()) {
                    db.collection("alarms").document(activityId)
                        .update("isEnabled", false)
                        .addOnSuccessListener {
                            Log.d("AlarmReceiver", "Allarme one-time disabilitato: $activityId")
                        }
                } else {
                    Log.d("AlarmReceiver", "Allarme ripetitivo mantenuto abilitato: $activityId")
                }
            }
    }
}