package com.project.byyourside.ui.chat


import android.os.Bundle
import android.util.Log
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import android.widget.Toast
import com.google.firebase.Timestamp
import com.project.byyourside.adapter.chat.ChatAdapter
import com.project.byyourside.R
import com.project.byyourside.model.ChatMessage


class ChatActivity : AppCompatActivity() {

    companion object
    {
        const val DESTINATARIO = "userId"
        const val TYPE = "User"
        const val CHAT_ID = "CHAT_ID"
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

        chatId = intent.getStringExtra(CHAT_ID)
        recyclerView = findViewById(R.id.messagesRecyclerView)
        inputMessage = findViewById(R.id.inputMessage)
        sendButton = findViewById(R.id.sendButton)
        homeButton = findViewById(R.id.backButton)

        adapter = ChatAdapter(messages,currentUserId)
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)

        setupChat()

        if (!chatId.isNullOrEmpty()) {
            Log.d("CHAT_DEBUG", "Chat avviata da notifica con ID: $chatId")
            val users = chatId!!.split("_")
            otherUserId = users.firstOrNull { it != currentUserId }

            caricaNomeUser(currentUserId) {
                listenForMessages()
                markMessagesAsRead(chatId)
                sendButton.setOnClickListener { sendMessage() }
            }
        }else if(intent.getStringExtra(TYPE) == "User") {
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
                        Toast.makeText(this, getString(R.string.err_no_relationship_found), Toast.LENGTH_SHORT).show()                    }
                }
            } else{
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
            notificationSent = false,
            timestamp = Timestamp.now()
        )

        db.collection("chats")
            .document(chatId!!)
            .collection("messages")
            .add(message)
            .addOnSuccessListener {
                inputMessage.text.clear()
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.err_send_message), Toast.LENGTH_SHORT).show()            }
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
                messages.clear()
                for (doc in snapshots!!) {
                    val msg = doc.toObject(ChatMessage::class.java)
                    messages.add(msg)
                }
                adapter.notifyDataSetChanged()
                recyclerView.scrollToPosition(messages.size - 1)
            }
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
                currentUserName = getString(R.string.default_user_name)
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