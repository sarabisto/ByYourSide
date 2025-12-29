package com.project.byyourside.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.project.byyourside.R
import com.project.byyourside.ui.chat.ChatActivity
import com.project.byyourside.ui.home.HomeCaregiver
import com.project.byyourside.ui.home.HomeUser

/**
 * Servizio per la gestione della messaggistica Firebase Cloud Messaging (FCM).
 *
 * Questo servizio gira in background e intercetta due tipi di eventi principali:
 * 1. **Aggiornamento del Token:** Quando il device ottiene un nuovo token FCM, questo deve essere inviato al database.
 * 2. **Messaggi in Arrivo:** Quando arriva una notifica push, questo servizio decide come visualizzarla e quale Activity aprire.
 *
 * La logica di smistamento si basa sul campo `data["type"]` del payload della notifica.
 *
 *  @author Asia Baselice
 *  @author Sara Bistoncini
 */
class MyFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        /* ID del canale di notifica per i messaggi di chat. */
        private const val CHANNEL_ID_CHAT = "chat_messages_channel"
        /* ID del canale di notifica per le attività (aggiornamenti, completamenti, ecc.). */
        private const val CHANNEL_ID_ACTIVITIES = "activities_channel"
        private const val NOTIFICATION_ID_CHAT = 1
        private const val NOTIFICATION_ID_ACTIVITIES = 2

    }

    /**
     * Invocato quando viene generato un nuovo token FCM per il dispositivo.
     * Questo accade alla prima installazione o se il token precedente viene invalidato.
     *
     * @param token Il nuovo token di registrazione.
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM_DEBUG", "NUOVO TOKEN RICEVUTO: $token")
        updateTokenInFirestore(token)
    }

    /**
     * Invocato quando un messaggio viene ricevuto mentre l'app è in primo piano (o sempre, se si tratta di Data Message).
     *
     * Analizza il campo `type` nel payload `data` e delega la gestione al metodo specifico.
     *
     * Tipi supportati:
     * - `CHAT_MESSAGE`: Nuovi messaggi chat.
     * - `ACTIVITY_UPDATED`, `ACTIVITY_COMPLETED`, `ACTIVITY_DELETED`: Eventi sulle Attività.
     * - `SUBTASK_UPDATED`, `SUBTASK_DELETED`, `SUBTASK_COMMENT`: Eventi sui Subtask.
     *
     * @param remoteMessage L'oggetto messaggio ricevuto da Firebase.
     */
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d("FCM_DEBUG", "MESSAGGIO RICEVUTO SUL DISPOSITIVO")
        val notificationType = remoteMessage.data["type"] ?: ""

        when (notificationType) {
            "CHAT_MESSAGE" -> handleChatNotification(remoteMessage)
            "ACTIVITY_UPDATED" -> handleActivityUpdatedNotification(remoteMessage)
            "ACTIVITY_COMPLETED" -> handleActivityCompletedNotification(remoteMessage)
            "SUBTASK_UPDATED" -> handleSubtaskUpdatedNotification(remoteMessage)
            "ACTIVITY_DELETED" -> handleActivityDeletedNotification(remoteMessage)
            "SUBTASK_DELETED" -> handleSubtaskDeletedNotification(remoteMessage)
            "SUBTASK_COMMENT" -> handleSubtaskCommentUserNotification(remoteMessage)
            "SUBTASK_CAREGIVER_COMMENT" -> handleSubtaskCommentCaregiverNotification(remoteMessage)
            else -> handleActivityNotification(remoteMessage)
        }
    }

    /**
     * Gestisce la notifica di completamento attività (dal User al Caregiver).
     * Apre la Home del Caregiver.
     */
    private fun handleActivityCompletedNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica ATTIVITÀ COMPLETATA")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.notif_activity_completed_title)

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: getString(R.string.notif_activity_completed_body)

        val intent = Intent(this, HomeCaregiver::class.java)

        showNotification(
            title = title,
            body = body,
            channelId = CHANNEL_ID_ACTIVITIES,
            notificationId = System.currentTimeMillis().toInt(),
            pendingIntent = createPendingIntent(intent),
            smallIcon = R.drawable.ic_activity
        )
    }

    /**
     * Gestisce la notifica di un commento lasciato dall'Utente su un Subtask.
     * Destinatario: Caregiver.
     */
    private fun handleSubtaskCommentUserNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica SOTTO-ATTIVITÀ Commento USER")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.notif_subtask_comment_title)

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: getString(R.string.notif_subtask_comment_body)

        // Intent per aprire HomeUser
        val intent = Intent(this, HomeCaregiver::class.java)

        showNotification(
            title = title,
            body = body,
            channelId = CHANNEL_ID_ACTIVITIES,
            notificationId = System.currentTimeMillis().toInt(),
            pendingIntent = createPendingIntent(intent),
            smallIcon = R.drawable.ic_activity
        )
    }

    /**
     * Gestisce la notifica di un commento lasciato dal Caregiver su un Subtask.
     * Destinatario: Utente.
     */
    private fun handleSubtaskCommentCaregiverNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica SOTTO-ATTIVITÀ Commento CAREGIVER")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.notif_subtask_comment_title)

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: getString(R.string.notif_subtask_comment_body)

        // Intent per aprire HomeUser
        val intent = Intent(this, HomeUser::class.java)

        showNotification(
            title = title,
            body = body,
            channelId = CHANNEL_ID_ACTIVITIES,
            notificationId = System.currentTimeMillis().toInt(),
            pendingIntent = createPendingIntent(intent),
            smallIcon = R.drawable.ic_activity
        )
    }

    /**
     * Gestisce le notifiche di chat.
     */
    private fun handleChatNotification(remoteMessage: RemoteMessage){
        Log.d("FCM_DEBUG", "Gestione notifica CHAT")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.notif_chat_title)

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: getString(R.string.notif_chat_body)

        // Intent per aprire la ChatActivity
        val intent = Intent(this, ChatActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            remoteMessage.data["chatId"]?.let { chatId ->
                putExtra("CHAT_ID", chatId)
            }
        }

        showNotification(
            title = title,
            body = body,
            channelId = CHANNEL_ID_CHAT,
            notificationId = NOTIFICATION_ID_CHAT,
            pendingIntent = createPendingIntent(intent),
            smallIcon = R.drawable.ic_chat
        )
    }

    /**
     * Gestore generico per notifiche di nuove attività.
     */
    private fun handleActivityNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica ATTIVITÀ")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.notif_activity_new_title)

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: getString(R.string.notif_activity_new_body)

        // Intent per aprire l'Activity delle attività
        val intent = Intent(this, HomeUser::class.java)

        showNotification(
            title = title,
            body = body,
            channelId = CHANNEL_ID_ACTIVITIES,
            notificationId = NOTIFICATION_ID_ACTIVITIES,
            pendingIntent = createPendingIntent(intent),
            smallIcon = R.drawable.ic_activity
        )
    }

    /**
     * Gestisce la notifica di aggiornamento attività.
     */
    private fun handleActivityUpdatedNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica ATTIVITÀ MODIFICATA")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.notif_activity_updated_title)

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: getString(R.string.notif_activity_updated_body)

        // Intent per aprire HomeUser
        val intent = Intent(this, HomeUser::class.java)

        showNotification(
            title = title,
            body = body,
            channelId = CHANNEL_ID_ACTIVITIES,
            notificationId = System.currentTimeMillis().toInt(),
            pendingIntent = createPendingIntent(intent),
            smallIcon = R.drawable.ic_activity
        )
    }

    /**
     * Gestisce la notifica di aggiornamento di un subtask.
     */
    private fun handleSubtaskUpdatedNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica SOTTO-ATTIVITÀ MODIFICATA")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.notif_subtask_updated_title)

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: getString(R.string.notif_subtask_updated_body)

        // Intent per aprire HomeUser
        val intent = Intent(this, HomeUser::class.java)

        showNotification(
            title = title,
            body = body,
            channelId = CHANNEL_ID_ACTIVITIES,
            notificationId = System.currentTimeMillis().toInt(),
            pendingIntent = createPendingIntent(intent),
            smallIcon = R.drawable.ic_activity
        )
    }

    /**
     * Gestisce la notifica di eliminazione di un'attività.
     */
    private fun handleActivityDeletedNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica ATTIVITÀ ELIMINATA")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.notif_activity_deleted_title)

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: getString(R.string.notif_activity_deleted_body)

        val intent = Intent(this, HomeUser::class.java)

        showNotification(
            title = title,
            body = body,
            channelId = CHANNEL_ID_ACTIVITIES,
            notificationId = System.currentTimeMillis().toInt(),
            pendingIntent = createPendingIntent(intent),
            smallIcon = R.drawable.ic_activity
        )
    }

    /**
     * Gestisce la notifica di eliminazione di un subtask.
     */
    private fun handleSubtaskDeletedNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica SOTTO-ATTIVITÀ ELIMINATA")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.notif_subtask_deleted_title)

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: getString(R.string.notif_subtask_deleted_body)

        val intent = Intent(this, HomeUser::class.java)

        showNotification(
            title = title,
            body = body,
            channelId = CHANNEL_ID_ACTIVITIES,
            notificationId = System.currentTimeMillis().toInt(),
            pendingIntent = createPendingIntent(intent),
            smallIcon = R.drawable.ic_activity
        )
    }

    /**
     * Metodo helper centrale per creare e visualizzare la notifica nella barra di stato.
     *
     * @param title Titolo della notifica.
     * @param body Corpo del messaggio.
     * @param channelId ID del canale su cui pubblicare.
     * @param notificationId ID numerico della notifica (per sovrascrivere o crearne di nuove).
     * @param pendingIntent L'intent da eseguire al click.
     * @param smallIcon Risorsa drawable per l'icona.
     */
    private fun showNotification(
        title: String,
        body: String,
        channelId: String,
        notificationId: Int,
        pendingIntent: PendingIntent,
        smallIcon: Int
    ) {
        Log.d("FCM_DEBUG", "Creazione notifica: $title - $body")

        createNotificationChannel(channelId)

        val notificationBuilder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL) // Suono e vibrazione

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(notificationId, notificationBuilder.build())
    }

    /**
     * Crea un PendingIntent immutabile per l'apertura dell'Activity target.
     */
    private fun createPendingIntent(intent: Intent): PendingIntent {
        return PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(), // Request code unico
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Crea il canale di notifica.
     */
    private fun createNotificationChannel(channelId: String) {
        val channelName = when (channelId) {
            CHANNEL_ID_CHAT -> getString(R.string.channel_chat_name)
            CHANNEL_ID_ACTIVITIES -> getString(R.string.channel_activity_name)
            else -> getString(R.string.channel_generic_name)
        }

        val channel = NotificationChannel(
            channelId,
            channelName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.channel_description, channelName)
            enableLights(true)
            enableVibration(true)
        }

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    /**
     * Aggiorna il token FCM nel documento Firestore dell'utente corrente.
     * Questo permette al backend (o ad altri client) di inviare notifiche a questo specifico dispositivo.
     */
    private fun updateTokenInFirestore(token: String) {
        val currentUser = FirebaseAuth.getInstance().currentUser
        val currentEmail = currentUser?.email ?: "unknown"

        FirebaseFirestore.getInstance().collection("users")
            .whereEqualTo("email", currentEmail)
            .get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.isEmpty) {
                    val userDoc = snapshot.documents[0]
                    userDoc.reference.update("token", token)
                        .addOnSuccessListener {
                            Log.d("FCM_DEBUG", "Token aggiornato nel database")
                        }
                }
            }
    }
}