package com.project.byyourside

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

class SearchCaregiverActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private val caregiverList = mutableListOf<Caregiver>()
    private lateinit var adapter: CaregiverAdapter
    private lateinit var confirmButton: Button

    private var selectedCaregiver: Caregiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search_caregiver)

        recyclerView = findViewById(R.id.recyclerViewCaregivers)
        confirmButton = findViewById(R.id.buttonConfirmCaregiver)
        confirmButton.visibility = View.GONE

        adapter = CaregiverAdapter(caregiverList) { caregiver ->
            selectedCaregiver = caregiver
            confirmButton.visibility = View.VISIBLE
        }

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        loadCaregivers()

        confirmButton.setOnClickListener {
            val currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            val caregiver = selectedCaregiver

            if (currentUser != null && caregiver != null) {
                val db = FirebaseFirestore.getInstance()

                // Salva la relazione
                val relazione = hashMapOf(
                    "userId" to currentUser.email,
                    "caregiverId" to caregiver.email
                )

                db.collection("relazioni")
                    .document(currentUser.uid)
                    .set(relazione)
                    .addOnSuccessListener {
                        startActivity(Intent(this, HomeUser::class.java))
                        finish()
                    }
            }
        }
    }

    private fun loadCaregivers() {
        val db = FirebaseFirestore.getInstance()
        db.collection("users")
            .whereEqualTo("userType", "Caregiver")
            .get()
            .addOnSuccessListener { result ->
                caregiverList.clear()
                for (doc in result) {
                    val caregiver = Caregiver(
                        id = doc.id,
                        name = doc.getString("name")?.replaceFirstChar { it.lowercase().replaceFirstChar { it.uppercaseChar() } } ?: "",
                        surname = doc.getString("surname")?.replaceFirstChar { it.lowercase().replaceFirstChar { it.uppercaseChar() } } ?: "",
                        email = doc.getString("email") ?: ""
                    )
                    caregiverList.add(caregiver)
                }
                adapter.notifyDataSetChanged()
            }
            .addOnFailureListener {
                // Gestione errore (puoi decidere se lasciare un messaggio)
            }
    }
}