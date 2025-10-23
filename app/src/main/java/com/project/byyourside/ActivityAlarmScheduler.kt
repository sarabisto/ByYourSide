package com.project.byyourside

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import java.util.concurrent.TimeUnit

class ActivityAlarmScheduler(private val context: Context) {

    fun scheduleActivityNotification(activityId: String, title: String, body: String, triggerTime: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("activityId", activityId)
            putExtra("title", title)
            putExtra("body", body)
            putExtra("triggerTime", triggerTime)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            activityId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerTime,
                pendingIntent
            )
            Log.d("AlarmScheduler", "Allarme schedulato per: $title alle $triggerTime")
        } catch (e: SecurityException) {
            Log.e("AlarmScheduler", "Errore sicurezza nella schedulazione: ${e.message}")
        } catch (e: Exception) {
            Log.e("AlarmScheduler", "Errore generico nella schedulazione: ${e.message}")
        }
    }

    fun cancelAlarm(activityId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("activityId", activityId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            activityId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        Log.d("AlarmScheduler", "Allarme cancellato per: $activityId")
    }
}