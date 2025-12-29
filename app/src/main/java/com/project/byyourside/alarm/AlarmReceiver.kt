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

/**
 * Componente [BroadcastReceiver] responsabile della ricezione degli eventi di allarme.
 *
 * Questa classe viene istanziata dal sistema Android quando scatta un allarme programmato tramite
 * [android.app.AlarmManager]. Il suo compito è duplice:
 * 1. Mostrare una notifica visiva e sonora all'utente.
 * 2. Aggiornare lo stato dell'allarme su Firestore (disattivandolo se è un evento singolo).
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class AlarmReceiver : BroadcastReceiver() {

    private val db = FirebaseFirestore.getInstance()

    /**
     * Metodo invocato dal sistema quando viene ricevuto l'Intent dell'allarme.
     *
     * Estrae i dati (ID attività, titolo, corpo) passati nell'Intent e avvia la logica di notifica.
     *
     * @param context Il contesto in cui opera il ricevitore.
     * @param intent L'Intent contenente i dati extra settati durante la schedulazione.
     */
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

    /**
     * Costruisce e invia la notifica di sistema.
     *
     * Gestisce la creazione del [NotificationChannel],
     * impostando vibrazione e priorità alta per garantire che l'utente noti l'avviso.
     * Configura inoltre un [PendingIntent] per aprire la Home dell'utente ([HomeUser]) al click.
     *
     * @param context Il contesto per accedere al NotificationManager.
     * @param body Il testo del messaggio da mostrare.
     * @param activityId L'ID dell'attività.
     */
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
            .setContentTitle(notificationTitle)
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

    /**
     * Aggiorna lo stato dell'allarme su Firestore dopo che è scattato.
     *
     * - **Allarmi Singoli:** Se la lista `repeatDays` è vuota, l'allarme viene impostato su
     * `isEnabled = false` nel database, così non apparirà più attivo nella lista.
     * - **Allarmi Ripetitivi:** Se `repeatDays` contiene giorni, l'allarme rimane `isEnabled = true`
     * perché deve scattare nuovamente la settimana successiva.
     *
     * @param activityId L'ID del documento dell'allarme su Firestore.
     */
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