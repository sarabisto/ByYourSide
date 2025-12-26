package com.project.byyourside.ui.search

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.R
import com.project.byyourside.adapter.user.UserAdapter
import com.project.byyourside.model.User

/**
 * Activity che permette a un caregiver di cercare e selezionare un utente non ancora associato.
 *
 * 1) carica tutte le relazioni esistenti da `relazioni` per ottenere la lista di utenti già associati
 * 2) carica da `users` tutti gli utenti con `userType = "User"`
 * 3) filtra quelli già presenti nelle relazioni e mostra solo gli utenti ancora selezionabili
 * 4) alla selezione di un utente mostra il pulsante di conferma
 * 5) al click su conferma salva una nuova relazione su `relazioni` e invia una notifica all’utente selezionato
 *
 * Collection Firestore coinvolte:
 * - `users`: utenti
 * - `relazioni`: associazione caregiver <-> user
 * - `notifications`: notifiche per l’utente destinatario
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class SearchUserActivity : AppCompatActivity() {

    //RecyclerView che mostra la lista utenti selezionabili.
    private lateinit var recyclerView: RecyclerView
    private lateinit var confirmButton: Button
    //Adapter che gestisce la lista utenti e la selezione.
    private lateinit var adapter: UserAdapter
    private lateinit var emptyText: TextView
    private var selectedUser: User? = null

    private val db = FirebaseFirestore.getInstance()
    private val currentCaregiverId = FirebaseAuth.getInstance().currentUser?.email

    /**
     * Inizializza la schermata:
     * - setup view e RecyclerView
     * - inizializza adapter con callback di selezione
     * - carica gli utenti disponibili
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search_user)

        findViewById<ImageButton>(R.id.btnBackStatus).setOnClickListener { finish() }
        emptyText = findViewById(R.id.tvEmptyUsers)

        recyclerView = findViewById(R.id.recyclerViewUsers)
        confirmButton = findViewById(R.id.buttonConfirmUser)
        confirmButton.visibility = View.GONE

        adapter = UserAdapter { user ->
            selectedUser = user
            confirmButton.visibility = View.VISIBLE
        }

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        confirmButton.setOnClickListener {
            selectedUser?.let { user ->
                saveRelation(user)
            }
        }

        loadUsers()
    }

    /**
     * Carica gli utenti selezionabili:
     * - legge tutte le relazioni esistenti da `relazioni` per ottenere gli userId già associati
     * - recupera tutti i documenti `users` con `userType = "User"`
     * - filtra gli utenti già associati e invia la lista all’adapter
     * - gestisce lo stato vuoto (nessun utente disponibile)
     */
    private fun loadUsers() {
        db.collection("relazioni")
            .get()
            .addOnSuccessListener { relazioni ->
                val emails = relazioni.mapNotNull { it.getString("userId")}

                db.collection("users")
                    .whereEqualTo("userType", "User")
                    .get()
                    .addOnSuccessListener { result ->
                        val userList = mutableListOf<User>()
                        for (doc in result) {
                            if (!emails.contains(doc.getString("email"))) {
                                val user = User(
                                    name = doc.getString("name")
                                        ?.replaceFirstChar { it.uppercaseChar() } ?: "",
                                    surname = doc.getString("surname")
                                        ?.replaceFirstChar { it.uppercaseChar() } ?: "",
                                    email = doc.getString("email") ?: ""
                                )
                                userList.add(user)
                            }
                        }
                        adapter.submitList(userList)
                        if (userList.isEmpty()) {
                            emptyText.visibility = View.VISIBLE
                            recyclerView.visibility = View.GONE
                            confirmButton.visibility = View.GONE
                            selectedUser = null
                        } else {
                            emptyText.visibility = View.GONE
                            recyclerView.visibility = View.VISIBLE
                        }
                    }
            }
    }

    /**
     * Salva l’associazione caregiver-utente su Firestore (collection `relazioni`).
     *
     * Con successo:
     * - costruisce il nome completo del caregiver dai dati passati nell’intent (`name`, `surname`)
     * - invia una notifica all’utente selezionato
     * - chiude l’activity
     *
     * @param user utente selezionato da associare al caregiver loggato
     */
    private fun saveRelation(user: User) {
        if (currentCaregiverId == null) return

        val data = mapOf(
            "userId" to user.email,
            "caregiverId" to currentCaregiverId
        )

        db.collection("relazioni")
            .document()
            .set(data)
            .addOnSuccessListener {
                val fullname = getString(R.string.full_name_format, intent.getStringExtra("name"), intent.getStringExtra("surname"))
                addNotification(
                    user.email,
                    fullname,
                )
                finish()
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.err_save_relation), Toast.LENGTH_SHORT).show()            }
    }

    /**
     * Aggiunge una notifica su Firestore (collection `notifications`) per informare l’utente
     * che è stato associato a un nuovo caregiver.
     *
     * Campi:
     * - `userId`: destinatario della notifica (email utente)
     * - `utente`: nome completo del caregiver (come testo mostrabile)
     * - `type`: tipo notifica (`new_caregiver`)
     * - `read`: stato lettura
     * - `timestamp`: data/ora creazione
     *
     * @param userId email del destinatario
     * @param utente stringa con il nome del caregiver
     */
    private fun addNotification(userId:String?,utente:String){
        val notification = hashMapOf(
            "userId" to userId,
            "utente" to utente,
            "type" to "new_caregiver",
            "read" to false,
            "timestamp" to com.google.firebase.Timestamp.now()
        )
        db.collection("notifications")
            .add(notification)
            .addOnSuccessListener {
                Log.d("Notifications", "Notifica aggiunta con successo")
            }
            .addOnFailureListener{
                Log.e("Notifications", "Errore durante l'aggiunta della notifica: ${it.message}")
            }
    }
}