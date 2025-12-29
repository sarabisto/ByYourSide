package com.project.byyourside.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Classe per la gestione della pianificazione degli allarmi tramite [AlarmManager].
 *
 * Questa classe funge da wrapper attorno al sistema di allarmi di Android, semplificando la creazione,
 * la cancellazione e la verifica di notifiche programmate per le attività dell'utente.
 * Utilizza allarmi "Esatti" che possono svegliare il dispositivo dalla modalità Doze per garantire
 * che le notifiche arrivino puntuali.
 *
 * @property context Il contesto dell'applicazione, necessario per accedere ai servizi di sistema.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class ActivityAlarmScheduler(private val context: Context) {

    /**
     * Pianifica una notifica futura per una specifica attività.
     *
     * Utilizza [AlarmManager.setExactAndAllowWhileIdle] con tipo [AlarmManager.RTC_WAKEUP],
     * l'allarme verrà attivato all'orario preciso specificato,
     *
     * **Gestione ID Univoci:**
     * Il `requestCode` del [PendingIntent] viene generato usando `activityId.hashCode()`.
     * Questo assicura che ogni attività abbia il proprio allarme distinto e che ripianificando
     * la stessa attività (stesso ID), l'allarme precedente venga aggiornato ([PendingIntent.FLAG_UPDATE_CURRENT]).
     *
     * @param activityId L'ID univoco dell'attività.
     * @param title Il titolo dell'allarme.
     * @param body Il testo del messaggio dell'allarme.
     * @param triggerTime Il timestamp (in millisecondi) in cui far scattare l'allarme.
     */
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

    /**
     * Cancella un allarme precedentemente pianificato per una specifica attività.
     *
     * Ricostruisce il [PendingIntent] utilizzando lo stesso `requestCode` (hash dell'ID)
     * usato durante la creazione, permettendo all'AlarmManager di identificare e rimuovere l'allarme.
     *
     * @param activityId L'ID dell'attività di cui cancellare l'allarme.
     */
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

    /**
     * Verifica se esiste già un allarme pianificato per una data attività.
     *
     * Utilizza il flag [PendingIntent.FLAG_NO_CREATE]: se il PendingIntent esiste, viene restituito;
     * se non esiste, restituisce `null` senza crearne uno nuovo.
     *
     * @param activityId L'ID dell'attività da controllare.
     * @return `true` se l'allarme è attivo/pianificato, `false` altrimenti.
     */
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