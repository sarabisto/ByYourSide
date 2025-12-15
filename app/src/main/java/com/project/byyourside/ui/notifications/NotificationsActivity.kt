package com.project.byyourside.ui.notifications

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.project.byyourside.model.Notification
import com.project.byyourside.adapter.notifications.NotificationsAdapter
import com.project.byyourside.R

class NotificationsActivity:AppCompatActivity() {
    private val db = FirebaseFirestore.getInstance()
    private val currentUserEmail = FirebaseAuth.getInstance().currentUser?.email?:""
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: NotificationsAdapter
    private var notificationsListener: ListenerRegistration? = null
    private lateinit var textViewEmpty: TextView


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifications)

        textViewEmpty = findViewById(R.id.textViewEmpty)
        recyclerView = findViewById(R.id.recyclerViewNotifications)
        adapter = NotificationsAdapter()
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        loadNotifications()
        val btnBack = findViewById<ImageButton>(R.id.btnBackNotifications)
        btnBack.setOnClickListener { finish() }
    }

    private fun loadNotifications(){
        notificationsListener = db.collection("notifications")
            .whereEqualTo("userId", currentUserEmail)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { notifications, error ->
                if (error != null) {
                    Log.e("Notifications", "Errore durante l'ascolto delle notifiche: ${error.message}")
                    return@addSnapshotListener
                }
                if (notifications != null && !notifications.isEmpty) {

                    textViewEmpty.visibility = View.GONE
                    recyclerView.visibility = View.VISIBLE
                    Log.d("Notifications", "Notifiche ricevute: ${notifications.documents[0].id}")

                    val not = notifications.documents.mapNotNull { doc ->
                        val title = doc.getString("title") ?: return@mapNotNull null
                        val body = doc.getString("body") ?: return@mapNotNull null
                        val timestamp = doc.getTimestamp("timestamp")
                        val id = doc.id

                        // Imposta "read" su true
                        if (doc.getBoolean("read") == false) {
                            doc.reference.update("read", true)
                        }

                        Notification(id = id, title = title, body = body, timestamp = timestamp)
                    }
                    adapter.submitList(not)
                }
                else {
                    textViewEmpty.visibility = View.VISIBLE
                    recyclerView.visibility = View.GONE
                    Log.d("Notifications", "Nessuna notifica ricevuta")
                }
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        notificationsListener?.remove()
    }

}