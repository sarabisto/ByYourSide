package com.project.byyourside

import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class SelezionaUtenteActivity : AppCompatActivity() {

    private lateinit var listView: ListView
    private val db = FirebaseFirestore.getInstance()
    private val currentCaregiverEmail = FirebaseAuth.getInstance().currentUser?.email ?: ""
    private val utentiAssociati = mutableListOf<Pair<String, String>>()
    private lateinit var homeButton: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_seleziona_utente)

        listView = findViewById(R.id.utentiListView)
        setupListView()
        caricaUtentiAssociati()
    }

    private fun setupListView() {
        homeButton = findViewById(R.id.backButtonMenu)
        homeButton.setOnClickListener {
            finish()
        }
    }
    private fun caricaUtentiAssociati() {
        db.collection("relazioni")
            .whereEqualTo("caregiverId", currentCaregiverEmail)
            .get()
            .addOnSuccessListener { relazioni ->
                val emails = relazioni.documents.mapNotNull { it.getString("userId") }

                if (emails.isEmpty()) {
                    Toast.makeText(this, "Nessun utente associato", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                db.collection("users")
                    .whereIn("email", emails)
                    .get()
                    .addOnSuccessListener { utentiDocs ->
                        utentiAssociati.clear()
                        for (doc in utentiDocs) {
                            val email = doc.getString("email") ?: continue
                            val nome = doc.getString("name") ?: ""
                            val cognome = doc.getString("surname") ?: ""
                            utentiAssociati.add(email to "$nome $cognome")
                        }

                        val nomi = utentiAssociati.map { it.second }
                        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, nomi)
                        listView.adapter = adapter

                        listView.setOnItemClickListener { _, _, position, _ ->
                            val selectedUserEmail = utentiAssociati[position].first
                            val intent = Intent(this, ChatActivity::class.java)
                            intent.putExtra(ChatActivity.DESTINATARIO, selectedUserEmail)
                            startActivity(intent)
                        }
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore nel caricamento utenti", Toast.LENGTH_SHORT).show()
            }
    }
}
