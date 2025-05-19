package com.project.byyourside

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ChatListenerService : Service() {
    private val firestore = FirebaseFirestore.getInstance()
    private val currentUserEmail = FirebaseAuth.getInstance().currentUser?.email ?: ""

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundServiceWithNotification()
        listenToAllChats()
        return START_STICKY
    }

    private fun startForegroundServiceWithNotification(){
        val channelId = "listener_channel"

        val channel = NotificationChannel(
            channelId,
            "Chat Listener",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Notifiche attive")
            .setContentText("In ascolto delle nuove conversazioni")
            .setSmallIcon(R.drawable.ic_message)
            .build()

        startForeground(1002, notification)
    }

    private fun listenToAllChats(){
        val relazioni = firestore.collection("relazioni")

        relazioni.whereEqualTo("userId",currentUserEmail).get()
            .addOnSuccessListener { snapshotUser ->
                relazioni.whereEqualTo("caregiverId",currentUserEmail).get()
                    .addOnSuccessListener { snapshotCaregiver ->
                        val chats = mutableSetOf<String>()

                        snapshotUser.documents.forEach{ doc ->
                            doc.getString("caregiverId")?.let { caregiver ->
                                chats.add(createChatId(currentUserEmail,caregiver))
                            }
                        }

                        snapshotCaregiver.documents.forEach{ doc ->
                            doc.getString("userId")?.let { caregiver ->
                                chats.add(createChatId(currentUserEmail,caregiver))
                            }
                        }

                        for (chatId in chats) {
                            firestore.collection("chats")
                                .document(chatId)
                                .collection("messages")
                                .orderBy("timestamp")
                                .addSnapshotListener { snapshots, error ->
                                    if (snapshots != null && error == null && snapshots.size() > 0) {
                                        val latestMsg = snapshots.documents.lastOrNull()
                                            ?.toObject(ChatMessage::class.java)

                                        if (latestMsg?.senderId != null &&
                                            latestMsg.senderId != currentUserEmail
                                        ) {
                                            showLocalNotification(
                                                latestMsg.nome ?: "Nuovo messaggio",
                                                latestMsg.text
                                            )
                                        }
                                    }
                                }
                        }
                    }
            }

    }

    private fun createChatId(id1: String, id2: String): String {
        return listOf(id1, id2).sorted().joinToString("_")
    }

    private fun showLocalNotification(title: String, body: String) {
        val builder = NotificationCompat.Builder(this, "chat_channel")
            .setSmallIcon(R.drawable.ic_message)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
    }

    override fun onBind(intent: Intent?): IBinder? = null
}