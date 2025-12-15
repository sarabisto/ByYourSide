package com.project.byyourside.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

        val triggerDate = Date(triggerTime)
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        Log.d("ALARM_DEBUG", "📅 SCHEDULING ALARM:")
        Log.d("ALARM_DEBUG", "   ID: $activityId")
        Log.d("ALARM_DEBUG", "   Title: $title")
        Log.d("ALARM_DEBUG", "   Trigger: ${dateFormat.format(triggerDate)}")
        Log.d("ALARM_DEBUG", "   Request Code: ${activityId.hashCode()}")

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
        Log.d("ALARM_DEBUG", "🗑️ CANCELLING ALARM: $activityId")
        Log.d("ALARM_DEBUG", "   Request Code: ${activityId.hashCode()}")

        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        Log.d("AlarmScheduler", "Allarme cancellato per: $activityId")
    }

    fun isAlarmScheduled(activityId: String): Boolean {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            activityId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )

        val isScheduled = pendingIntent != null
        Log.d("ALARM_DEBUG", "🔍 CHECK ALARM $activityId: ${if (isScheduled) "SCHEDULED" else "NOT SCHEDULED"}")

        return isScheduled
    }
}