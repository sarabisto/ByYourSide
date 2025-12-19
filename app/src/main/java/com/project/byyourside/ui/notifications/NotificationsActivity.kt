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
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.project.byyourside.R
import com.project.byyourside.adapter.notifications.NotificationsAdapter
import com.project.byyourside.model.Notification

class NotificationsActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val currentUserEmail = FirebaseAuth.getInstance().currentUser?.email ?: ""

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: NotificationsAdapter
    private var notificationsListener: ListenerRegistration? = null
    private lateinit var textViewEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifications)

        textViewEmpty = findViewById(R.id.textViewEmpty)
        recyclerView = findViewById(R.id.recyclerViewNotifications)

        // Setup RecyclerView
        adapter = NotificationsAdapter()
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        val btnBack = findViewById<ImageButton>(R.id.btnBackNotifications)
        btnBack.setOnClickListener { finish() }

        loadNotifications()
    }

    private fun loadNotifications() {
        notificationsListener = db.collection("notifications")
            .whereEqualTo("userId", currentUserEmail)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { notifications, error ->
                if (error != null) {
                    Log.e("Notifications", "Errore ascolto notifiche: ${error.message}")
                    return@addSnapshotListener
                }

                if (notifications != null && !notifications.isEmpty) {
                    textViewEmpty.visibility = View.GONE
                    recyclerView.visibility = View.VISIBLE

                    val notList = notifications.documents.mapNotNull { doc ->
                        // 1. Dati base
                        val timestamp = doc.getTimestamp("timestamp")
                        val id = doc.id

                        // 2. Generazione dinamica di Titolo e Body in base al "type"
                        val (title, body) = generateNotificationContent(doc)

                        // 3. Imposta "read" a true se necessario
                        if (doc.getBoolean("read") == false) {
                            doc.reference.update("read", true)
                        }

                        // Se non siamo riusciti a generare un contenuto valido (es. tipo sconosciuto), saltiamo
                        if (title.isEmpty()) return@mapNotNull null

                        Notification(
                            id = id,
                            title = title,
                            body = body,
                            timestamp = timestamp
                        )
                    }
                    adapter.submitList(notList)
                } else {
                    textViewEmpty.visibility = View.VISIBLE
                    recyclerView.visibility = View.GONE
                }
            }
    }

    /**
     * Analizza il campo "type" del documento Firestore e costruisce
     * il titolo e il corpo della notifica basandosi sui campi specifici
     * salvati dalle altre Activity.
     */
    private fun generateNotificationContent(doc: DocumentSnapshot): Pair<String, String> {
        val type = doc.getString("type") ?: return Pair("", "")

        // Funzione helper per evitare crash su stringhe null
        fun s(field: String, default: String = ""): String = doc.getString(field) ?: default

        return when (type) {
            // --- DA SEARCH CAREGIVER / USER ACTIVITY ---
            "new_user" -> {
                // Payload: userId, utente (nome)
                val nomeUtente = s("utente", "Un utente")
                Pair("Nuova Assegnazione", "$nomeUtente ti ha aggiunto come Caregiver.")
            }
            "new_caregiver" -> {
                // Payload: userId, utente (nome)
                val nomeCaregiver = s("utente", "Un caregiver")
                Pair("Nuovo Caregiver", "$nomeCaregiver è ora il tuo Caregiver.")
            }

            // --- DA MANAGE TASKS ACTIVITY ---
            "activity_updated" -> {
                // Payload: activityId, new (nuovo titolo/descrizione)
                val nuovoValore = s("new", "valore modificato")
                Pair("Attività Modificata", "Il titolo è stato aggiornato in: '$nuovoValore'.")
            }
            "subtask_updated" -> {
                // Payload: activityId, new (nuova descrizione)
                val nuovoValore = s("new", "descrizione modificata")
                Pair("Subtask Modificato", "Descrizione aggiornata: '$nuovoValore'.")
            }
            "subtask_deleted" -> {
                // Payload: subtask_titolo, activityId, subtaskId
                val subTitle = s("subtask_titolo", "Subtask")
                Pair("Subtask Eliminato", "Il subtask '$subTitle' è stato rimosso.")
            }
            "activity_deleted" -> {
                // Payload: activityName, activityId
                val actName = s("activityName", "Un'attività")
                Pair("Attività Eliminata", "L'attività '$actName' è stata eliminata.")
            }

            // --- DA ACTIVITY ADAPTER (Rating) ---
            "caregiver_activity_rating" -> { // Nota: nel tuo adapter hai usato questo type
                // Payload: activity_titolo, caregiver_rating, caregiver_comment
                val actTitle = s("activity_titolo", "Attività")
                val rating = doc.getLong("caregiver_rating") ?: 0
                val comment = s("caregiver_comment")

                val bodyText = if (comment.isNotBlank())
                    "Voto: $rating/5. Commento: $comment"
                else
                    "Valutazione ricevuta: $rating/5."

                Pair("Attività Valutata: $actTitle", bodyText)
            }

            // --- DA SUBTASK DIALOG FRAGMENT (Commenti) ---
            "user_subtask_comment", "caregiver_subtask_comment" -> {
                // Payload: subTaskTitle (o subTasktitle), utente (nome chi scrive), activityId

                // Gestione discrepanza key nel SubtaskDialog (Title vs title)
                val subTitle = doc.getString("subtasktitle")
                val autore = s("utente", "Utente")

                val titoloNotifica = if (type == "user_subtask_comment") "Commento dall'Utente" else "Commento dal Caregiver"

                Pair(titoloNotifica, "$autore ha commentato su: '$subTitle'")
            }
            "new_activity" -> {
                val actTitle = s("activityTitle")
                if (actTitle.isNotEmpty()) {
                    Pair("Nuova Attività", "Ti è stata assegnata una nuova attività: '$actTitle'.")
                } else {
                    Pair("Nuova Attività", "Ti è stata assegnata una nuova attività.")
                }
            }
            "activity_completed" -> {
                val actTitle = s("activityTitle", "Attività")
                val utente = s("utente", "Utente")

                Pair("Attività Completata", "$utente ha completato l'attività '$actTitle'.")
            }

            // --- DEFAULT / FALLBACK ---
            else -> {
                // Se ci sono vecchie notifiche con title/body espliciti
                val staticTitle = doc.getString("title") ?: "Notifica"
                val staticBody = doc.getString("body") ?: "Nuovo aggiornamento disponibile."
                Pair(staticTitle, staticBody)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        notificationsListener?.remove()
    }
}