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
import java.util.Calendar
import java.util.Date

class AlarmReceiver : BroadcastReceiver() {

    private val db = FirebaseFirestore.getInstance()

    override fun onReceive(context: Context, intent: Intent) {
        val activityId = intent.getStringExtra("activityId")
        val title = intent.getStringExtra("title")
        val body = intent.getStringExtra("body")

        Log.d("AlarmReceiver", "Allarme ricevuto per: $title")

        if (activityId != null && title != null && body != null) {
            showNotification(context, title, body, activityId)
            updateAlarmStatus(activityId)
        }
    }

    private fun showNotification(context: Context, title: String, body: String, activityId: String) {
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

    private fun handleAlarmScheduling(
        context: Context,
        activityId: String,
        title: String,
        body: String,
        originalTriggerTime: Long
    ) {
        db.collection("alarms").document(activityId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val repeatDays = document.get("repeatDays") as? List<Long> ?: emptyList()
                    val isEnabled = document.getBoolean("isEnabled") ?: true

                    if (!isEnabled) {
                        Log.d("AlarmReceiver", "Allarme disabilitato, nessuna rischedulazione")
                        return@addOnSuccessListener
                    }

                    if (repeatDays.isNotEmpty()) {
                        // Allarme ripetitivo - calcola prossima data
                        val nextTriggerTime =
                            calculateNextTriggerTime(originalTriggerTime, repeatDays)
                        if (nextTriggerTime > System.currentTimeMillis()) {
                            // Rischedula per la prossima occorrenza
                            val alarmScheduler = ActivityAlarmScheduler(context)
                            alarmScheduler.scheduleActivityNotification(
                                activityId,
                                title,
                                body,
                                nextTriggerTime
                            )
                            Log.d(
                                "AlarmReceiver",
                                "Allarme rischedulato per: ${Date(nextTriggerTime)}"
                            )
                        } else {
                            Log.d("AlarmReceiver", "Nessuna prossima occorrenza trovata")
                        }
                    } else {
                        // Allarme one-time - disabilita
                        db.collection("alarms").document(activityId)
                            .update("isEnabled", false)
                            .addOnSuccessListener {
                                Log.d("AlarmReceiver", "Allarme one-time disabilitato: $activityId")
                            }
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e("AlarmReceiver", "Errore nel recupero allarme: ${e.message}")
            }
    }

    private fun calculateNextTriggerTime(originalTriggerTime: Long, repeatDays: List<Long>): Long {

        if (repeatDays.isEmpty()) {
            return 0
        }

        val calendar = Calendar.getInstance().apply {
            timeInMillis = originalTriggerTime
        }

        // Ordina i giorni della settimana (1=Lun, 7=Dom)
        val sortedDays = repeatDays.sorted()

        // Cerca il prossimo giorno nella stessa settimana
        val currentDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val adjustedCurrentDay = when (currentDayOfWeek) {
            Calendar.MONDAY -> 1L
            Calendar.TUESDAY -> 2L
            Calendar.WEDNESDAY -> 3L
            Calendar.THURSDAY -> 4L
            Calendar.FRIDAY -> 5L
            Calendar.SATURDAY -> 6L
            Calendar.SUNDAY -> 7L
            else -> 1L
        }

        // Cerca il prossimo giorno nella stessa settimana
        val nextDayInWeek = sortedDays.find { it > adjustedCurrentDay }

        return if (nextDayInWeek != null) {
            // Prossimo giorno nella stessa settimana
            val daysToAdd = (nextDayInWeek - adjustedCurrentDay).toInt()
            calendar.add(Calendar.DAY_OF_MONTH, daysToAdd)
            calendar.timeInMillis
        } else {
            // Prossimo giorno nella settimana successiva (primo giorno della lista)
            val firstDay = sortedDays.first()
            val daysToAdd = (7 - adjustedCurrentDay + firstDay).toInt()
            calendar.add(Calendar.DAY_OF_MONTH, daysToAdd)
            calendar.timeInMillis
        }
    }

    private fun updateAlarmStatus(activityId: String) {
        db.collection("alarms").document(activityId)
            .get()
            .addOnSuccessListener { document ->
                val repeatDays = document.get("repeatDays") as? List<Long> ?: emptyList()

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