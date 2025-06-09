package com.project.byyourside

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody


class ChatActivity : AppCompatActivity() {

    companion object
    {
        const val DESTINATARIO = "userId"
        const val TYPE = "User"
    }

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: ChatAdapter
    private val messages = mutableListOf<ChatMessage>()

    private lateinit var inputMessage: EditText
    private lateinit var sendButton: ImageButton
    private lateinit var homeButton: ImageButton

    private val db = FirebaseFirestore.getInstance()
    private var currentUserId = FirebaseAuth.getInstance().currentUser?.email ?: ""
    private var currentUserName: String? = null

    private var chatId: String? = null
    private var otherUserId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chat)

        recyclerView = findViewById(R.id.messagesRecyclerView)
        inputMessage = findViewById(R.id.inputMessage)
        sendButton = findViewById(R.id.sendButton)
        homeButton = findViewById(R.id.backButton)

        adapter = ChatAdapter(messages,currentUserId)
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)

        setupChat()
        createNotificationChannel()

        // Carica utente correlato e inizia la chat
        if(intent.getStringExtra(TYPE) == "User") {
            trovaAltroUtente(currentUserId) { altroId ->
                if (altroId != null) {
                    otherUserId = altroId
                    chatId = listOf(currentUserId, altroId).sorted().joinToString("_")
                    caricaNomeUser(currentUserId) {
                        listenForMessages()
                        markMessagesAsRead(chatId)
                        sendButton.setOnClickListener { sendMessage() }
                    }
                } else {
                    Toast.makeText(this, "Nessuna relazione trovata", Toast.LENGTH_SHORT).show()
                }
            }
        }
        else{
            otherUserId = intent.getStringExtra(DESTINATARIO)
            chatId = listOf(currentUserId,otherUserId.toString()).sorted().joinToString("_")
            caricaNomeUser(currentUserId) {
                listenForMessages()
                markMessagesAsRead(chatId)
                    sendButton.setOnClickListener { sendMessage() }
            }
        }

        homeButton.setOnClickListener {
            finish()
        }
    }


    private fun setupChat(){
        val chatTitle = findViewById<TextView>(R.id.chatTitle)
        if(intent.getStringExtra(TYPE) == "User") {
            chatTitle.text = getString(R.string.chatCaregiver)
        }
        else {
            chatTitle.text = getString(R.string.chatUser)

        }
    }

    private fun sendMessage() {
        val text = inputMessage.text.toString().trim()
        if (text.isEmpty() || chatId == null) return

        val message = ChatMessage(
            senderId = currentUserId,
            nome = currentUserName,
            text = text,
            read = false,
            timestamp = com.google.firebase.Timestamp.now()
        )

        db.collection("chats")
            .document(chatId!!)
            .collection("messages")
            .add(message)
            .addOnSuccessListener {
                inputMessage.text.clear()
                inviaNotifica()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore nell'invio", Toast.LENGTH_SHORT).show()
            }
    }

    private fun inviaNotifica(){
        db.collection("users")
            .whereEqualTo("email", otherUserId)
            .get()
            .addOnSuccessListener { docs ->
                if (!docs.isEmpty) {
                    val userDoc = docs.documents[0]
                    val destinatarioFcmToken = userDoc.getString("token") ?: return@addOnSuccessListener

                    val json = JSONObject()
                    json.put("token", destinatarioFcmToken)
                    json.put("title", currentUserName ?: "Nuovo messaggio")
                    json.put("body", "Hai ricevuto un messaggio")

                    val mediaType = "application/json".toMediaType()
                    val body = json.toString().toRequestBody(mediaType)

                    val request = Request.Builder()
                        .url("https://us-central1-TUO_PROJECT.cloudfunctions.net/sendNotification")
                        .post(body)
                        .build()

                    val client = OkHttpClient()
                    client.newCall(request).enqueue(object : Callback {
                        override fun onFailure(call: Call, e: IOException) {
                            Log.e("FCM", "Errore invio: ${e.message}")
                        }

                        override fun onResponse(call: Call, response: Response) {
                            Log.d("FCM", "Notifica inviata: ${response.body?.string()}")
                        }
                    })
                }
            }
    }

    private fun listenForMessages() {
        if (chatId == null) return

        db.collection("chats")
            .document(chatId!!)
            .collection("messages")
            .orderBy("timestamp")
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    Log.e("Chat", "Errore nel listening", error)
                    return@addSnapshotListener
                }

                val previousSize = messages.size
                messages.clear()
                for (doc in snapshots!!) {
                    val msg = doc.toObject(ChatMessage::class.java)
                    messages.add(msg)
                }
                adapter.notifyDataSetChanged()
                recyclerView.scrollToPosition(messages.size - 1)

                val latestMessage = messages.lastOrNull()
                if (latestMessage != null && latestMessage.senderId != currentUserId && messages.size > previousSize) {
                    showLocalNotification(latestMessage.nome, latestMessage.text)
                }
            }
    }

    private fun showLocalNotification(name: String?, message: String?) {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return // Permesso non concesso
        }

        val builder = NotificationCompat.Builder(this, "chat_channel")
            .setSmallIcon(R.drawable.ic_message)
            .setContentTitle(name ?: "Nuovo messaggio")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        with(NotificationManagerCompat.from(this)) {
            notify(1001, builder.build())
        }
    }

    private fun createNotificationChannel(){
        val name = "Chat Notifiche"
        val descriptionText = "Notifiche per nuovi messaggi in chat"
        val importance = NotificationManager.IMPORTANCE_HIGH
        val channel = NotificationChannel("chat_channel", name, importance).apply {
            description = descriptionText
        }
        val notificationManager: NotificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)

    }

    private fun trovaAltroUtente(currentUserId: String, onResult: (String?) -> Unit) {
        val relazioniRef = db.collection("relazioni")
        relazioniRef
            .whereEqualTo("userId", currentUserId)
            .get()
            .addOnSuccessListener { snapshot1 ->
                if (!snapshot1.isEmpty) {
                    val doc = snapshot1.documents.first()
                    onResult(doc.getString("caregiverId"))
                    return@addOnSuccessListener
                }

                // Prova come secondo utente
                relazioniRef
                    .whereEqualTo("caregiverId", currentUserId)
                    .get()
                    .addOnSuccessListener { snapshot2 ->
                        if (!snapshot2.isEmpty) {
                            val doc = snapshot2.documents.first()
                            onResult(doc.getString("userId"))
                        } else {
                            onResult(null)
                        }
                    }
            }
            .addOnFailureListener {
                onResult(null)
            }
    }

    private fun caricaNomeUser(email: String?, onComplete: () -> Unit) {
        db.collection("users")
            .whereEqualTo("email",email)
            .get()
            .addOnSuccessListener { doc ->
                val document = doc.documents[0]
                val nome = document.getString("name") ?: ""
                val cognome = document.getString("surname") ?: ""
                currentUserName = "$nome $cognome"
                onComplete()
            }
            .addOnFailureListener {
                Log.e("Chat", "Errore caricamento nome caregiver", it)
                currentUserName = "Utente"
                onComplete()
            }
    }

    private fun markMessagesAsRead(chatId: String?) {
        db.collection("chats")
            .document(chatId!!)
            .collection("messages")
            .whereEqualTo("read", false)
            .whereEqualTo("senderId",otherUserId)
            .get()
            .addOnSuccessListener { msgs ->
                val batch = db.batch()
                for (msg in msgs) {
                    batch.update(msg.reference, "read", true)
                }
                batch.commit()
            }
    }
}