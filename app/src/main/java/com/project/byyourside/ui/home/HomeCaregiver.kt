package com.project.byyourside.ui.home

import android.content.Intent
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.project.byyourside.ui.activities.add.AddActivity
import com.project.byyourside.R
import com.project.byyourside.model.User
import com.project.byyourside.adapter.home.UserCardAdapter

/**
 * Home del caregiver che mostra:
 * - pulsante per aggiungere una nuova attività ([AddActivity])
 * - lista di utenti associati al caregiver in forma di card, con contatori attività totali e completate
 *
 * I dati degli utenti sono recuperati dalla collection `relazioni` (filtrata per `caregiverId`) e
 * poi dalla collection `users`. Una volta ottenuta la lista utenti, viene avviato
 * un listener realtime sulla collection `activities` per aggiornare in tempo reale i contatori
 * (totale attività assegnate e completate) per ciascun utente.
 *
 * Collection:
 * - `relazioni`: associazioni caregiver <-> user (campo `caregiverId`, `userId`)
 * - `users`: utenti (name, surname, email, imageUrl)
 * - `activities`: attività assegnate dal caregiver (filtrate per `caregiverId`)
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class HomeCaregiver: BaseHomeActivity(){

    // Restituisce il layout associato a questa Home (usato da BaseHomeActivity).
    override fun getLayoutResource(): Int = R.layout.activity_home_caregiver

    // RecyclerView che mostra le card degli utenti associati.
    private lateinit var recyclerView: RecyclerView
    private lateinit var utentiAdapter: UserCardAdapter

    // Listener realtime sulle attività del caregiver, usato per aggiornare i contatori utenti.
    private var activitiesListener: ListenerRegistration? = null

    //Lista base degli utenti associati (senza contatori), usata come riferimento per gli aggiornamenti.
    private val listaUtentiBase = mutableListOf<User>()

    /**
     * Hook di [BaseHomeActivity] per inizializzare le view specifiche della HomeCaregiver.
     */
    override fun setupSpecificViews() {
        showSetAlarmsMenuItem(false)
        setupAddActivity()
        setupCardUsers()
    }

    /**
     * Configura il FAB pulsante che apre la schermata di creazione attività ([AddActivity]).
     */
    private fun setupAddActivity(){
        val fabAddActivity = findViewById<ExtendedFloatingActionButton>(R.id.fabAddActivity)
        fabAddActivity.setOnClickListener {
            startActivity(Intent(this, AddActivity::class.java))
        }

    }

    /**
     * Inizializza la RecyclerView delle card utenti e avvia il caricamento degli utenti associati
     * al caregiver loggato.
     */
    private fun setupCardUsers(){
        recyclerView = findViewById(R.id.recyclerUsers)
        recyclerView.layoutManager = LinearLayoutManager(this)
        val caregiverEmail = FirebaseAuth.getInstance().currentUser?.email
        if (caregiverEmail != null) {
            loadUsers(caregiverEmail)
        }
    }

    /**
     * Carica gli utenti associati al caregiver e aggiorna la UI con i contatori attività.
     * 1) legge da `relazioni` tutte le associazioni con `caregiverId = caregiverEmail`
     * 2) estrae la lista di email utenti (`userId`)
     * 3) per ciascun userId legge il relativo documento da `users` e costruisce `listaUtentiBase`
     * 4) quando tutti gli utenti sono stati caricati:
     *    - avvia (o sostituisce) un listener realtime su `activities` filtrate per `caregiverId`
     *    - raggruppa le attività per userId e calcola totale e completate
     *    - crea una lista aggiornata di utenti e aggiorna l’adapter della RecyclerView
     *
     * @param caregiverEmail email del caregiver loggato
     */
    private fun loadUsers(caregiverEmail: String) {
        val db = FirebaseFirestore.getInstance()

        db.collection("relazioni")
            .whereEqualTo("caregiverId", caregiverEmail)
            .get()
            .addOnSuccessListener { relazioniSnapshot ->
                val userIds = relazioniSnapshot.mapNotNull { it.getString("userId") }

                if (userIds.isEmpty()) return@addOnSuccessListener

                listaUtentiBase.clear()
                var caricati = 0
                for (userId in userIds) {
                    db.collection("users").whereEqualTo("email", userId).get()
                        .addOnSuccessListener { userDoc ->
                            val doc = userDoc.documents.firstOrNull()
                            if(doc!=null){
                                val user = User(
                                    doc.getString("name") ?: "",
                                    doc.getString("surname") ?: "",
                                    doc.getString("email") ?: "",
                                    doc.getString("imageUrl"),
                                    0, 0
                                )
                                listaUtentiBase.add(user)
                                caricati++
                                if (caricati == userIds.size) {
                                    val db = FirebaseFirestore.getInstance()

                                    activitiesListener?.remove()

                                    activitiesListener = db.collection("activities")
                                        .whereEqualTo("caregiverId", caregiverEmail)
                                        .addSnapshotListener { snapshot, e ->

                                            if (e != null || snapshot == null) return@addSnapshotListener

                                            val utentiAggiornati = mutableListOf<User>()

                                            val mapAttivita = snapshot.documents.groupBy { it.getString("userId") }

                                            for (userBase in listaUtentiBase) {
                                                val attivitaDellUtente = mapAttivita[userBase.email] ?: emptyList()

                                                val totale = attivitaDellUtente.size
                                                val completate = attivitaDellUtente.count { it.getBoolean("isCompleted") == true }

                                                // Ricrea l'utente con i dati aggiornati
                                                utentiAggiornati.add(
                                                    User(userBase.name, userBase.surname, userBase.email, userBase.imageUrl, totale, completate)
                                                )
                                            }

                                            // Aggiorna la lista a video
                                            utentiAdapter = UserCardAdapter(utentiAggiornati)
                                            recyclerView.adapter = utentiAdapter
                                        }
                                }
                            }
                        }
                }
            }
            .addOnFailureListener { e ->
                e.printStackTrace()
                Toast.makeText(this, getString(R.string.err_load_users), Toast.LENGTH_SHORT).show()            }
    }

}