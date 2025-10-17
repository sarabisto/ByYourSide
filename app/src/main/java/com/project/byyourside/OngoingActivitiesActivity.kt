package com.project.byyourside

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
    private var listenerCare: ListenerRegistration? = null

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

        startRealtime()
    }

    private fun startRealtime() {
        val email = auth.currentUser?.email ?: return

        // 1) Attività dove l'utente corrente è userId (se è un normale utente)
        listenerUser?.remove()
        listenerUser = db.collection("activities")
            .whereEqualTo("isCompleted", false)
            .whereEqualTo("userId", email)
            .addSnapshotListener { snap, _ ->
                val userItems = snap?.documents?.map { d ->
                    OngoingActivityUi(
                        id = d.id,
                        title = d.getString("title") ?: "(Senza titolo)",
                        deadline = d.getString("scheduledDate") // "dd/MM/yyyy" o null
                    )
                }.orEmpty()
                mergeAndRender(userItems, from = "user")
            }

        // 2) Attività dove il corrente è caregiverId (se è caregiver, vede quelle dei suoi utenti)
        listenerCare?.remove()
        listenerCare = db.collection("activities")
            .whereEqualTo("isCompleted", false)
            .whereEqualTo("caregiverId", email)
            .addSnapshotListener { snap, _ ->
                val careItems = snap?.documents?.map { d ->
                    OngoingActivityUi(
                        id = d.id,
                        title = d.getString("title") ?: "(Senza titolo)",
                        deadline = d.getString("scheduledDate")
                    )
                }.orEmpty()
                mergeAndRender(careItems, from = "care")
            }
    }

    // Memoria locale per unire i due listener
    private val cache = mutableMapOf<String, OngoingActivityUi>()

    private fun mergeAndRender(items: List<OngoingActivityUi>, from: String) {
        // aggiorna cache con i nuovi
        items.forEach { cache[it.id] = it }

        // ordina: prima quelle con data (più prossime per prime), poi senza data
        val sorted = cache.values.sortedWith(compareBy(
            { it.deadline.isNullOrBlank() }, // false (ha data) prima di true (senza data)
            {
                if (it.deadline.isNullOrBlank()) Long.MAX_VALUE
                else runCatching { df.parse(it.deadline)!!.time }.getOrElse { Long.MAX_VALUE }
            }
        ))

        adapter.submitList(sorted)
        empty.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroy() {
        super.onDestroy()
        listenerUser?.remove()
        listenerCare?.remove()
    }
}