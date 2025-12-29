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

/**
 * Activity di chat 1-a-1 tra User e Caregiver.
 *
 * Supporta tre modalità di apertura:
 * 1) Da notifica: viene passato un `chatId` via Intent ([CHAT_ID]).
 * 2) Modalità User: non viene passato il destinatario, si ricava il caregiver dalla collection `relazioni`.
 * 3) Modalità Caregiver: viene passato esplicitamente il destinatario via Intent ([DESTINATARIO]).
 *
 * Funzionalità principali:
 * - visualizzazione messaggi in RecyclerView tramite [ChatAdapter]
 * - invio messaggio su Firestore (`chats/{chatId}/messages`)
 * - ascolto realtime dei messaggi ordinati per timestamp
 * - marcatura come letti dei messaggi ricevuti dall’altro utente (`read=true`)
 *
 * Collection Firestore coinvolte:
 * - `relazioni`: per determinare il destinatario (User <-> Caregiver)
 * - `users`: per recuperare il nome dell’utente corrente da salvare nei messaggi
 * - `chats/{chatId}/messages`: storico messaggi e stato `read`
 *
 * Extra Intent:
 * - [CHAT_ID]: id chat (quando si entra da notifica)
 * - [TYPE]: stringa per distinguere l’apertura “User”/“Caregiver”
 * - [DESTINATARIO]: email dell’altro utente (usata in apertura caregiver)
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class ChatActivity : AppCompatActivity() {

    companion object
    {
        //Extra Intent: email del destinatario (usato quando apre il caregiver).
        const val DESTINATARIO = "userId"
        //Extra Intent: tipo schermata ("User" o altro).
        const val TYPE = "User"
        //Extra Intent: chatId (usato quando si entra da notifica).
        const val CHAT_ID = "CHAT_ID"
    }

    //RecyclerView per la lista messaggi.
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: ChatAdapter
    //Lista locale dei messaggi mostrati.
    private val messages = mutableListOf<ChatMessage>()

    private lateinit var inputMessage: EditText
    private lateinit var sendButton: ImageButton
    private lateinit var homeButton: ImageButton

    private val db = FirebaseFirestore.getInstance()
    private var currentUserId = FirebaseAuth.getInstance().currentUser?.email ?: ""
    private var currentUserName: String? = null
    //Id della chat (combinazione ordinata delle email).
    private var chatId: String? = null
    private var otherUserId: String? = null

    /**
     * Inizializza UI e determina chat/destinatario in base all’apertura:
     * - se arriva [CHAT_ID], usa quello e ricava l’altro utente
     * - altrimenti se TYPE == "User", ricava caregiver da `relazioni`
     * - altrimenti (caregiver), prende destinatario da [DESTINATARIO]
     *
     * Poi:
     * - carica nome utente
     * - avvia listener realtime
     * - marca come letti i messaggi dell’altro utente
     * - abilita invio
     */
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

    /**
     * Imposta il titolo della chat in base al tipo utente che apre la schermata.
     */
    private fun setupChat(){

        val chatTitle = findViewById<TextView>(R.id.chatTitle)
        if(intent.getStringExtra(TYPE) == "User") {
            chatTitle.text = getString(R.string.chatCaregiver)
        }
        else {
            chatTitle.text = getString(R.string.chatUser)
        }
    }

    /**
     * Invia un messaggio su Firestore nella subcollection:
     * `chats/{chatId}/messages`
     *
     * Campi principali salvati nel documento:
     * - senderId: email utente corrente
     * - nome: nome completo utente corrente
     * - text: testo del messaggio
     * - read: false (sarà impostato true dal destinatario quando apre la chat)
     * - notificationSent: false
     * - timestamp: Timestamp.now()
     */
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

    /**
     * Listener realtime sui messaggi della chat:
     * - ordina per timestamp
     * - aggiorna la lista locale e notifica l’adapter
     * - scroll automatico all’ultimo messaggio
     */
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

    /**
     * Trova l’altro utente della chat a partire dall’email corrente usando la collection `relazioni`.
     * - Prima prova a cercare `userId == currentUserId` (caso User -> caregiverId)
     * - Se non trova, prova `caregiverId == currentUserId` (caso Caregiver -> userId)
     *
     * @param currentUserId email utente corrente
     * @param onResult callback che restituisce l’email dell’altro utente o null
     */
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

    /**
     * Recupera da collection `users` nome e cognome dell’utente corrente.
     * Il nome completo viene salvato in [currentUserName] e usato nei messaggi inviati.
     *
     * @param email email utente di cui recuperare il nome
     * @param onComplete callback eseguita al termine (success o fallback)
     */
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

    /**
     * Marca come letti (`read=true`) tutti i messaggi ricevuti dall’altro utente nella chat,
     * cioè i documenti con: read == false e senderId == otherUserId
     * Usa un batch per aggiornare più documenti in un commit.
     *
     * @param chatId id della chat
     */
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