package com.project.byyourside.ui.search

import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.R
import com.project.byyourside.adapter.user.SelezionaUtenteAdapter
import com.project.byyourside.model.User
import com.project.byyourside.ui.chat.ChatActivity

/**
 * Activity che mostra al caregiver la lista degli utenti a lui associati.
 *
 * La lista viene ricavata dalla collection `relazioni` filtrando per `caregiverId`
 * (email del caregiver loggato). Per ciascun utente recuperato da `users`, viene inoltre
 * attivato un listener realtime sulla chat corrispondente per aggiornare il numero di
 * messaggi non letti ricevuti dall’utente.
 *
 * Selezionando un utente si apre la [ChatActivity] impostando il destinatario.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class SelezionaUtenteActivity : AppCompatActivity() {

    //RecyclerView che mostra la lista degli utenti associati.
    private lateinit var recyclerView: RecyclerView
    private val db = FirebaseFirestore.getInstance()
    private val currentCaregiverEmail = FirebaseAuth.getInstance().currentUser?.email ?: ""
    private val utentiAssociati = mutableListOf<User>()
    //Adapter della RecyclerView per visualizzare e aggiornare gli utenti.
    private lateinit var adapter: SelezionaUtenteAdapter
    private lateinit var homeButton: ImageButton

    /**
     * Inizializza la schermata:
     * - set layout
     * - setup RecyclerView + adapter
     * - carica gli utenti associati al caregiver
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_seleziona_utente)

        recyclerView = findViewById(R.id.utentiRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)
        setupListView()
        adapter = SelezionaUtenteAdapter(utentiAssociati){ user ->
            val intent = Intent(this, ChatActivity::class.java)
            intent.putExtra(ChatActivity.DESTINATARIO, user.email)
            startActivity(intent)
        }
        recyclerView.adapter = adapter
        caricaUtentiAssociati()
    }

    /**
     * Configura gli elementi di navigazione della schermata.
     * In particolare, il pulsante back chiude l’activity.
     */
    private fun setupListView() {
        homeButton = findViewById(R.id.backButtonMenu)
        homeButton.setOnClickListener {
            finish()
        }
    }


    /**
     * Carica da Firestore la lista degli utenti associati al caregiver loggato.
     *
     * Flusso:
     * 1) legge le relazioni dalla collection `relazioni` filtrando per `caregiverId`
     * 2) estrae la lista di email utenti (`userId`)
     * 3) recupera i documenti dalla collection `users` tramite `whereIn("email", emails)`
     * 4) per ogni utente, crea l’id chat e attiva un listener realtime sui messaggi non letti
     *    per aggiornare il contatore di unread sull’item della lista
     */
    private fun caricaUtentiAssociati() {
        adapter.clearAll()
        db.collection("relazioni")
            .whereEqualTo("caregiverId", currentCaregiverEmail)
            .get()
            .addOnSuccessListener { relazioni ->
                val emails = relazioni.documents.mapNotNull { it.getString("userId") }

                if (emails.isEmpty()) {
                    Toast.makeText(this, getString(R.string.err_no_associated_users), Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                db.collection("users")
                    .whereIn("email", emails)
                    .get()
                    .addOnSuccessListener { utentiDocs ->
                        for (doc in utentiDocs) {
                            val email = doc.getString("email") ?: continue
                            val nome = doc.getString("name") ?: ""
                            val cognome = doc.getString("surname") ?: ""
                            val chatId = listOf(currentCaregiverEmail, email).sorted().joinToString("_")

                            db.collection("chats/$chatId/messages")
                                .whereEqualTo("read", false)
                                .whereEqualTo("senderId", email)
                                .addSnapshotListener{ messages,error ->
                                    if(error!=null){
                                        Toast.makeText(this, getString(R.string.err_load_messages), Toast.LENGTH_SHORT).show()
                                        return@addSnapshotListener
                                    }
                                    val unreadCount = messages?.size() ?:0
                                    val user = User(nome, cognome, email, "",0,0, unreadCount)
                                    adapter.updateUser(user)
                                }
                        }
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.err_load_users), Toast.LENGTH_SHORT).show()
            }
    }
}
