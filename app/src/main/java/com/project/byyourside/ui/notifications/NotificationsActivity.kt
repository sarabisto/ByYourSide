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

/**
 * Activity che mostra l’elenco delle notifiche dell’utente loggato.
 *
 * Le notifiche vengono lette dalla collection `notifications` filtrando per `userId`
 * (email dell’utente) e ordinate per `timestamp` decrescente.
 * L’aggiornamento avviene in tempo reale tramite snapshot listener.
 *
 * Per ogni notifica, il contenuto (titolo e body) viene generato in base al campo `type`
 * del documento.
 * Se una notifica risulta non letta (`read = false`), viene automaticamente marcata come letta.
 *
 * Collection Firestore:
 * - `notifications`
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */

class NotificationsActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val currentUserEmail = FirebaseAuth.getInstance().currentUser?.email ?: ""

    //RecyclerView che mostra la lista delle notifiche.
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: NotificationsAdapter

    //Listener realtime sulle notifiche, da rimuovere a fine lifecycle.
    private var notificationsListener: ListenerRegistration? = null
    private lateinit var textViewEmpty: TextView

    /**
     * Inizializza la schermata:
     * - setup RecyclerView + adapter
     * - configura il pulsante indietro
     * - avvia il listener realtime per caricare le notifiche
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifications)

        textViewEmpty = findViewById(R.id.textViewEmpty)
        recyclerView = findViewById(R.id.recyclerViewNotifications)

        adapter = NotificationsAdapter()
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        val btnBack = findViewById<ImageButton>(R.id.btnBackNotifications)
        btnBack.setOnClickListener { finish() }

        loadNotifications()
    }

    /**
     * Avvia un listener realtime sulle notifiche dell’utente corrente:
     * - se la lista è non vuota: mostra RecyclerView e nasconde il testo "vuoto"
     * - se la lista è vuota: mostra il testo "vuoto" e nasconde RecyclerView
     * - per ogni documento:
     *   - genera titolo e body tramite [generateNotificationContent]
     *   - marca la notifica come letta se `read = false`
     *   - crea un oggetto [Notification] per l’adapter
     */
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

                        // Se non reisce a generare un contenuto valido, salta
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
     * Genera il contenuto di una notifica (titolo e body) a partire dal suo documento Firestore.
     *
     * La generazione dipende dal campo `type` del documento.
     * Alcuni tipi richiedono campi aggiuntivi
     *
     * In caso di tipo non riconosciuto, utilizza un fallback:
     * - usa eventuali campi statici `title` e `body` nel documento
     * - altrimenti usa stringhe di default da risorse.
     *
     * @param doc documento Firestore della notifica
     * @return coppia (titolo, body). Se non generabile, restituisce ("","")
     */
    private fun generateNotificationContent(doc: DocumentSnapshot): Pair<String, String> {
        val type = doc.getString("type") ?: return Pair("", "")

        fun s(field: String, default: String = ""): String = doc.getString(field) ?: default

        return when (type) {

            "new_user" -> {
                val nomeUtente = s("utente", getString(R.string.notif_generic_user))
                Pair(
                    getString(R.string.notif_title_new_assignment),
                    getString(R.string.notif_body_user_added_caregiver, nomeUtente)
                )
            }

            "new_caregiver" -> {
                val nomeCaregiver = s("utente", getString(R.string.notif_generic_caregiver))
                Pair(
                    getString(R.string.notif_title_new_caregiver),
                    getString(R.string.notif_body_caregiver_is_now_yours, nomeCaregiver)
                )
            }

            "activity_updated" -> {
                val nuovoValore = s("new", getString(R.string.notif_generic_value_modified))
                Pair(
                    getString(R.string.notif_title_activity_updated),
                    getString(R.string.notif_body_activity_title_updated, nuovoValore)
                )
            }

            "subtask_updated" -> {
                val nuovoValore = s("new", getString(R.string.notif_generic_desc_modified))
                Pair(
                    getString(R.string.notif_title_subtask_updated),
                    getString(R.string.notif_body_subtask_desc_updated, nuovoValore)
                )
            }

            "subtask_deleted" -> {
                val subTitle = s("subtask_titolo", getString(R.string.notif_generic_subtask))
                Pair(
                    getString(R.string.notif_title_subtask_deleted),
                    getString(R.string.notif_body_subtask_removed, subTitle)
                )
            }

            "activity_deleted" -> {
                val actName = s("activityName", getString(R.string.notif_generic_activity))
                Pair(
                    getString(R.string.notif_title_activity_deleted),
                    getString(R.string.notif_body_activity_removed, actName)
                )
            }

            "caregiver_activity_rating" -> {
                val actTitle = s("activity_titolo", getString(R.string.notif_generic_activity_name))
                val rating = (doc.getLong("caregiver_rating") ?: 0).toInt()
                val comment = s("caregiver_comment")

                val bodyText = if (comment.isNotBlank()) {
                    getString(R.string.notif_body_rating_with_comment, rating, comment)
                } else {
                    getString(R.string.notif_body_rating_no_comment, rating)
                }

                Pair(
                    getString(R.string.notif_title_activity_rated_prefix, actTitle),
                    bodyText
                )
            }

            "user_subtask_comment", "caregiver_subtask_comment" -> {
                val subTitle = (doc.getString("subtasktitle") ?: doc.getString("subTaskTitle"))
                    ?: getString(R.string.notif_generic_subtask)

                val autore = s("utente", getString(R.string.notif_generic_user_name))

                val titoloNotifica = if (type == "user_subtask_comment") {
                    getString(R.string.notif_title_user_comment)
                } else {
                    getString(R.string.notif_title_caregiver_comment)
                }

                Pair(
                    titoloNotifica,
                    getString(R.string.notif_body_commented_on, autore, subTitle)
                )
            }

            "new_activity" -> {
                val actTitle = s("activityTitle")
                if (actTitle.isNotEmpty()) {
                    Pair(
                        getString(R.string.notif_title_new_activity),
                        getString(R.string.notif_body_new_activity_with_title, actTitle)
                    )
                } else {
                    Pair(
                        getString(R.string.notif_title_new_activity),
                        getString(R.string.notif_body_new_activity_generic)
                    )
                }
            }

            "activity_completed" -> {
                val actTitle = s("activityTitle", getString(R.string.notif_generic_activity_name))
                val utente = s("utente", getString(R.string.notif_generic_user_name))

                Pair(
                    getString(R.string.notif_title_activity_completed),
                    getString(R.string.notif_body_activity_completed, utente, actTitle)
                )
            }
            "activity_overdue" -> {
                val actTitle = s("activityTitle", getString(R.string.notif_title_activity_overdue))
                val utente = s("utente", getString(R.string.notif_generic_activity_name))
                val title = s("activityName", getString(R.string.notif_generic_activity_name))

                Pair(
                    actTitle,
                    getString(R.string.notif_body_activity_overdue, utente, title)
                )
            }

            else -> {
                val staticTitle = doc.getString("title") ?: getString(R.string.notif_default_title)
                val staticBody = doc.getString("body") ?: getString(R.string.notif_default_body)
                Pair(staticTitle, staticBody)
            }
        }
    }

    /**
     * Rimuove il listener realtime alle notifiche per evitare leak.
     */
    override fun onDestroy() {
        super.onDestroy()
        notificationsListener?.remove()
    }
}