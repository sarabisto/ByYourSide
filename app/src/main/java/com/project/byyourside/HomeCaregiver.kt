package com.project.byyourside

import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class HomeCaregiver: BaseHomeActivity(){

    override fun getLayoutResource(): Int = R.layout.activity_home_caregiver
    private lateinit var recyclerView: RecyclerView
    private lateinit var utentiAdapter: UserCardAdapter

    override fun setupSpecificViews() {
        showSetAlarmsMenuItem(false)
        setupAddActivity()
        setupCardUsers()
    }

    private fun setupAddActivity(){
        val fabAddActivity = findViewById<ExtendedFloatingActionButton>(R.id.fabAddActivity)
        fabAddActivity.setOnClickListener {
            startActivity(Intent(this, AddActivity::class.java))
        }

    }

    private fun setupCardUsers(){
        recyclerView = findViewById(R.id.recyclerUsers)
        recyclerView.layoutManager = LinearLayoutManager(this)
        val caregiverEmail = FirebaseAuth.getInstance().currentUser?.email
        if (caregiverEmail != null) {
            caricaUtentiAssociati(caregiverEmail)
        }
    }

    private fun caricaUtentiAssociati(caregiverEmail: String) {
        val db = FirebaseFirestore.getInstance()
        val utenti = mutableListOf<User>()

        db.collection("relazioni")
            .whereEqualTo("caregiverId", caregiverEmail)
            .get()
            .addOnSuccessListener { relazioniSnapshot ->
                val userIds = relazioniSnapshot.mapNotNull { it.getString("userId") }

                if (userIds.isEmpty()) {
                    utentiAdapter = UserCardAdapter(emptyList())
                    recyclerView.adapter = utentiAdapter
                    return@addOnSuccessListener
                }

                var caricati = 0
                for (userId in userIds) {
                    db.collection("users").whereEqualTo("email", userId).get()
                        .addOnSuccessListener { userDoc ->
                            val doc = userDoc.documents.firstOrNull()
                            if(doc!=null){
                            val nome = doc.getString("name") ?: ""
                            val cognome = doc.getString("surname") ?: ""
                            val email = doc.getString("email") ?: ""
                            val imageUrl = doc.getString("imageUrl")
                            Log.d("HOMECAREGIVERDEBUG","nome: $nome, cognome: $cognome, email: $email, imageUrl: $imageUrl")

                            db.collection("activities")
                                .whereEqualTo("userId", userId)
                                .whereEqualTo("caregiverId", caregiverEmail)
                                .get()
                                .addOnSuccessListener { attivitaDocs ->
                                    val attivitaAssegnate = attivitaDocs.size()
                                    val attivitaCompletate = attivitaDocs.count { it.getBoolean("isCompleted") == true }

                                    val utente = User(nome, cognome, email, imageUrl, attivitaAssegnate, attivitaCompletate)
                                    utenti.add(utente)

                                    caricati++
                                    if (caricati == userIds.size) {
                                        // Tutti gli utenti caricati: aggiorna adapter
                                        utentiAdapter = UserCardAdapter(utenti)
                                        recyclerView.adapter = utentiAdapter
                                    }
                                }
                            }
                        }
                }
            }
            .addOnFailureListener { e ->
                e.printStackTrace()
                Toast.makeText(this, "Errore nel caricamento utenti", Toast.LENGTH_SHORT).show()
            }
    }

}