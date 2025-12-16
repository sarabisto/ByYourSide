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

class MyFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val CHANNEL_ID_CHAT = "chat_messages_channel"
        private const val CHANNEL_ID_ACTIVITIES = "activities_channel"
        private const val NOTIFICATION_ID_CHAT = 1
        private const val NOTIFICATION_ID_ACTIVITIES = 2

    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM_DEBUG", "NUOVO TOKEN RICEVUTO: $token")
        updateTokenInFirestore(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d("FCM_DEBUG", "📱 MESSAGGIO RICEVUTO SUL DISPOSITIVO")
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

    private fun handleActivityCompletedNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica ATTIVITÀ COMPLETATA")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Attività Completata"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Un'attività è stata completa"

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

    private fun handleSubtaskCommentUserNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica SOTTO-ATTIVITÀ Commento USER")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Nuovo commento sotto-attività"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Un nuovo commento è stato aggiunto/modificato"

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
    private fun handleSubtaskCommentCaregiverNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica SOTTO-ATTIVITÀ Commento CAREGIVER")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Nuovo commento sotto-attività"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Un nuovo commento è stato aggiunto/modificato"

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

    private fun handleChatNotification(remoteMessage: RemoteMessage){
        Log.d("FCM_DEBUG", "Gestione notifica CHAT")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Nuovo messaggio"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Hai un nuovo messaggio nella chat"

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

    private fun handleActivityNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "📋 Gestione notifica ATTIVITÀ")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Nuova Attività"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Ti è stata assegnata una nuova attività"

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

    private fun handleActivityUpdatedNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica ATTIVITÀ MODIFICATA")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Attività Aggiornata"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Un'attività è stata modificata"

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

    private fun handleSubtaskUpdatedNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica SOTTO-ATTIVITÀ MODIFICATA")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Sotto-attività Aggiornata"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Una sotto-attività è stata modificata"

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

    private fun handleActivityDeletedNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica ATTIVITÀ ELIMINATA")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Attività Eliminata"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Un'attività è stata eliminata"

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

    private fun handleSubtaskDeletedNotification(remoteMessage: RemoteMessage) {
        Log.d("FCM_DEBUG", "Gestione notifica SOTTO-ATTIVITÀ ELIMINATA")

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Sotto-attività Eliminata"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Una sotto-attività è stata eliminata"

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

    private fun showNotification(
        title: String,
        body: String,
        channelId: String,
        notificationId: Int,
        pendingIntent: PendingIntent,
        smallIcon: Int
    ) {
        Log.d("FCM_DEBUG", "🛎 Creazione notifica: $title - $body")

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

    private fun createPendingIntent(intent: Intent): PendingIntent {
        return PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(), // Request code unico
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNotificationChannel(channelId: String) {
        val channelName = when(channelId) {
            CHANNEL_ID_CHAT -> "Messaggi Chat"
            CHANNEL_ID_ACTIVITIES -> "Attività"
            else -> "Notifiche Generali"
        }

        val channel = NotificationChannel(
            channelId,
            channelName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifiche per $channelName"
            enableLights(true)
            enableVibration(true)
        }

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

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