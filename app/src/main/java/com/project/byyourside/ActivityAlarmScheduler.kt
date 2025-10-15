package com.project.byyourside

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.util.Date

class ActivityAlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleActivityNotification(activityId: String, activityTitle: String, triggerTime: Long) {

        val intent = Intent(context, ActivityAlarmReceiver::class.java).apply {
            putExtra("activity_id", activityId)
            putExtra("activity_title", activityTitle)
        }

        val requestCode = generateRequestCode(activityId)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerTime,
                pendingIntent
            )
            Log.d("AlarmScheduler", "Allarme esatto schedulato")
        } catch (e: SecurityException) {
            // Se fallisce, usa set() normale
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                triggerTime,
                pendingIntent
            )
            Log.d("AlarmScheduler", "Allarme normale schedulato (fallback)")
        }
    }

    private fun scheduleInexactAlarm(activityId: String, activityTitle: String, triggerTime: Long) {
        Log.w("AlarmScheduler", "Utilizzando allarme approssimativo per: $activityTitle")

        val intent = Intent(context, ActivityAlarmReceiver::class.java).apply {
            putExtra("activity_id", activityId)
            putExtra("activity_title", activityTitle)
        }

        val requestCode = generateRequestCode(activityId)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Usa set invece di setExact
        alarmManager.set(
            AlarmManager.RTC_WAKEUP,
            triggerTime,
            pendingIntent
        )

        Log.d("AlarmScheduler", "Allarme approssimativo schedulato con successo")
    }

    private fun generateRequestCode(activityId: String): Int {
        return activityId.hashCode() and 0xfffffff
    }
}