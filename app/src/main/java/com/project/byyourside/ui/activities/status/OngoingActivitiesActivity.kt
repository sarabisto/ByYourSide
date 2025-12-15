package com.project.byyourside.ui.activities.status

import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.project.byyourside.adapter.activity.OngoingActivitiesAdapter
import com.project.byyourside.R
import java.text.SimpleDateFormat
import java.util.Locale

data class OngoingActivityUi(
    val id: String,
    val title: String,
    val deadline: String?,        // "dd/MM/yyyy" se presente, altrimenti null
)

class OngoingActivitiesActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }
    private var listenerUser: ListenerRegistration? = null

    private lateinit var rv: RecyclerView
    private lateinit var empty: TextView
    private val adapter = OngoingActivitiesAdapter()
    private val df = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ongoing_activities)

        rv = findViewById(R.id.rvOngoing)
        empty = findViewById(R.id.tvEmpty)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        // Consenti la pagina solo agli utenti "User"
        val email = auth.currentUser?.email
        if (email == null) { finish(); return }

        FirebaseFirestore.getInstance().collection("users")
            .whereEqualTo("email", email)
            .limit(1)
            .get()
            .addOnSuccessListener { qs ->
                val userType = qs.documents.firstOrNull()?.getString("userType") ?: "User"
                if (userType == "User") {
                    startRealtime()
                } else {
                    // Se è caregiver, chiudi la pagina
                    finish()
                }
            }
            .addOnFailureListener {
                // In caso di errore di lettura, chiudi per sicurezza
                finish()
            }
    }

    private fun startRealtime() {
        val email = auth.currentUser?.email ?: return

        // Solo attività NON completate dell'UTENTE loggato
        // Campo usato: userId (email dell’utente a cui è assegnata l’attività)
        listenerUser?.remove()
        listenerUser = db.collection("activities")
            .whereEqualTo("isCompleted", false)
            .whereEqualTo("userId", email)
            .addSnapshotListener { snap, _ ->
                val items = snap?.documents?.map { d ->
                    OngoingActivityUi(
                        id = d.id,
                        title = d.getString("title") ?: getString(R.string.completed_title_placeholder),
                        deadline = d.getString("scheduledDate") // "dd/MM/yyyy" o null
                    )
                }.orEmpty()

                // Ordina: prima con data (più prossime), poi senza data
                val df = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
                val sorted = items.sortedWith(compareBy(
                    { it.deadline.isNullOrBlank() }, // false (ha data) prima di true
                    {
                        if (it.deadline.isNullOrBlank()) Long.MAX_VALUE
                        else runCatching { df.parse(it.deadline)!!.time }.getOrElse { Long.MAX_VALUE }
                    }
                ))

                adapter.submitList(sorted)
                empty.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        listenerUser?.remove()
    }
}