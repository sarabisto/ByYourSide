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

class SearchCaregiverActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: CaregiverAdapter
    private lateinit var confirmButton: Button
    private val currentUser = FirebaseAuth.getInstance().currentUser
    private val db = FirebaseFirestore.getInstance()

    private var selectedCaregiver: Caregiver? = null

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