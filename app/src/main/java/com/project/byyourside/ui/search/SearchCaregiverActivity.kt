package com.project.byyourside.ui.search

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.adapter.user.CaregiverAdapter
import com.project.byyourside.R
import com.project.byyourside.model.Caregiver
import com.project.byyourside.ui.home.HomeUser

/**
 * Activity che consente a un utente di cercare e selezionare un caregiver.
 *
 * 1) carica tutti i caregiver dalla collection `users` filtrando per `userType = "Caregiver"`
 * 2) mostra la lista tramite [CaregiverAdapter]
 * 3) alla selezione di un caregiver abilita il pulsante di conferma
 * 4) al click su conferma salva la relazione su `relazioni` e invia una notifica al caregiver selezionato
 * 5) al termine reindirizza l’utente alla [HomeUser]
 *
 * Collection Firestore coinvolte:
 * - `users`: elenco caregiver disponibili
 * - `relazioni`: associazione user <-> caregiver (un utente è associato a un solo caregiver)
 * - `notifications`: notifica inviata al caregiver quando un nuovo utente si associa
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class SearchCaregiverActivity : AppCompatActivity() {

    //RecyclerView che mostra l’elenco dei caregiver disponibili.
    private lateinit var recyclerView: RecyclerView
    //Adapter per la lista caregiver e gestione della selezione.
    private lateinit var adapter: CaregiverAdapter
    private lateinit var confirmButton: Button
    private val currentUser = FirebaseAuth.getInstance().currentUser
    private val db = FirebaseFirestore.getInstance()

    private var selectedCaregiver: Caregiver? = null

    /**
     * Inizializza la schermata:
     * - setup UI e RecyclerView
     * - carica caregiver disponibili
     * - gestisce conferma associazione e navigazione a [HomeUser]
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search_caregiver)
        findViewById<ImageButton>(R.id.backButtonMenu).setOnClickListener { finish() }

        recyclerView = findViewById(R.id.recyclerViewCaregivers)
        confirmButton = findViewById(R.id.buttonConfirmCaregiver)
        confirmButton.visibility = View.GONE

        adapter = CaregiverAdapter { caregiver ->
            selectedCaregiver = caregiver
            confirmButton.visibility = View.VISIBLE
        }

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        loadCaregivers()

        confirmButton.setOnClickListener {

            val caregiver = selectedCaregiver
            if (currentUser != null && caregiver != null) {
                // Salva la relazione
                val relazione = hashMapOf(
                    "userId" to currentUser.email,
                    "caregiverId" to caregiver.email
                )

                db.collection("relazioni")
                    .document(currentUser.uid)
                    .set(relazione)
                    .addOnSuccessListener {
                        val fullname = getString(R.string.full_name_format, intent.getStringExtra("name"), intent.getStringExtra("surname"))
                        addNotification(
                            caregiver.email,
                            fullname
                        )
                        startActivity(Intent(this@SearchCaregiverActivity, HomeUser::class.java))
                        finish()
                    }
            }
        }
    }

    /**
     * Aggiunge una notifica su Firestore (collection `notifications`) per informare il caregiver
     * che un nuovo utente si è associato.
     *
     * Campi:
     * - `userId`: destinatario della notifica (email caregiver)
     * - `utente`: nome completo dell’utente che ha effettuato l’associazione
     * - `type`: tipo notifica (`new_user`)
     * - `read`: stato lettura
     * - `timestamp`: data/ora creazione
     *
     * @param userId email del destinatario (caregiver)
     * @param utente stringa mostrabile con il nome dell’utente
     */
    private fun addNotification(userId:String?,utente:String){
        val notification = hashMapOf(
            "userId" to userId,
            "utente" to utente,
            "type" to "new_user",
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

    /**
     * Carica da Firestore la lista dei caregiver disponibili.
     *
     * Recupera tutti i documenti dalla collection `users` con `userType = "Caregiver"`,
     * li mappa in oggetti [Caregiver] e invia la lista all’adapter.
     */
    private fun loadCaregivers() {
        val db = FirebaseFirestore.getInstance()
        db.collection("users")
            .whereEqualTo("userType", "Caregiver")
            .get()
            .addOnSuccessListener { result ->
                val caregiverList = mutableListOf<Caregiver>()
                for (doc in result) {
                    val caregiver = Caregiver(
                        id = doc.id,
                        name = doc.getString("name")?.replaceFirstChar { ch -> ch.lowercase().replaceFirstChar { it.uppercaseChar() } } ?: "",
                        surname = doc.getString("surname")?.replaceFirstChar { ch -> ch.lowercase().replaceFirstChar { it.uppercaseChar() } } ?: "",
                        email = doc.getString("email") ?: ""
                    )
                    caregiverList.add(caregiver)
                }
                adapter.submitList(caregiverList)
            }
    }
}