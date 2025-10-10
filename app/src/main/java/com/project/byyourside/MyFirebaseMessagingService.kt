package com.project.byyourside

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MyFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val CHANNEL_ID = "chat_messages_channel"
        private const val NOTIFICATION_ID = 1
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM_DEBUG", "🔥 NUOVO TOKEN RICEVUTO: $token")
        updateTokenInFirestore(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d("FCM_DEBUG", "📱 MESSAGGIO RICEVUTO SUL DISPOSITIVO")

        // Mostra SEMPRE la notifica, anche quando l'app è in foreground
        remoteMessage.notification?.let { notification ->
            showNotification(notification.title ?: "Nuovo messaggio",
                notification.body ?: "Hai un nuovo messaggio")
        }

        // Se non c'è notification payload, crea una notifica dai data
        if (remoteMessage.notification == null && remoteMessage.data.isNotEmpty()) {
            val title = remoteMessage.data["title"] ?: "Nuovo messaggio"
            val body = remoteMessage.data["body"] ?: "Hai un nuovo messaggio nella chat"
            showNotification(title, body)
        }
    }

    private fun showNotification(title: String, body: String) {
        Log.d("FCM_DEBUG", "🛎 Creazione notifica: $title - $body")

        // Crea un intent per aprire l'app quando si clicca la notifica
        val intent = Intent(this, ChatActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        createNotificationChannel()

        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_chat)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL) // Suono e vibrazione

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notificationBuilder.build())

        Log.d("FCM_DEBUG", "✅ NOTIFICA VISUALE CREATA")
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Chat Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifiche per i messaggi della chat"
            enableLights(true)
            enableVibration(true)
        }

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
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