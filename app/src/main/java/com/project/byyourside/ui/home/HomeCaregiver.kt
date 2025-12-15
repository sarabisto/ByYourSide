package com.project.byyourside.ui.home

import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.core.content.edit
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

class HomeCaregiver: BaseHomeActivity(){

    override fun getLayoutResource(): Int = R.layout.activity_home_caregiver
    private lateinit var recyclerView: RecyclerView
    private lateinit var utentiAdapter: UserCardAdapter

    private var activitiesListener: ListenerRegistration? = null
    private val listaUtentiBase = mutableListOf<User>()
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private val PREFS_NAME = "CaregiverProgress"


    override fun setupSpecificViews() {
        showSetAlarmsMenuItem(false)
        setupAddActivity()
        setupCardUsers()
        syncUserDataToPreferences()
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
            loadUsers(caregiverEmail)
        }
    }

    private fun syncUserDataToPreferences() {
        val currentEmail = auth.currentUser?.email ?: return

        db.collection("users")
            .whereEqualTo("email", currentEmail)
            .limit(1)
            .get()
            .addOnSuccessListener { qs ->
                val doc = qs.documents.firstOrNull()
                if (doc != null) {
                    val name = doc.getString("name") ?: ""
                    val surname = doc.getString("surname") ?: ""
                    val completeName = getString(R.string.full_name_format,name,surname)

                    getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit {
                        putString("completeName",completeName)
                        putBoolean("isUser",false)
                    }

                }
            }
            .addOnFailureListener {
                Log.e("HomeCaregiver", "Errore sync gamification", it)
            }
    }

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
                                                // Conta quelle con isCompleted == true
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