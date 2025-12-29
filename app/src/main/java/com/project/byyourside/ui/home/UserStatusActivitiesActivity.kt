package com.project.byyourside.ui.home

import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.R
import com.project.byyourside.adapter.activity.ActivityAdapter
import com.project.byyourside.model.Activity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Activity che mostra l’elenco delle attività di un utente filtrate per uno specifico stato.
 *
 * L’utente viene identificato tramite extra `email`.
 * Lo stato richiesto viene passato tramite extra `status` e può essere:
 * - `completed`: attività completate (campo `isCompleted = true`)
 * - `ongoing`: attività non completate con almeno una sotto-attività completata ma non tutte
 * - `to_start`: attività non completate con nessuna sotto-attività iniziata (tutte non completate) e data oggi/futura
 * - `overdue`: attività non completate con nessuna sotto-attività iniziata e data nel passato
 * - `to_do`: tutte le attività non completate
 *
 * Per determinare alcuni stati l’activity recupera anche le sotto-attività
 * dalla collection `subtasks` e calcola per ogni `activityId` quante sono totali e quante completate.
 *
 * Collection:
 * - `activities`: attività principali dell’utente
 * - `subtasks`: sotto-attività collegate tramite campo `activityId`
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class UserStatusActivitiesActivity : AppCompatActivity() {

    //Istanza Firestore per recuperare attività e sotto-attività.
    private val db = FirebaseFirestore.getInstance()

    // Formatter per interpretare e ordinare la data pianificata delle attività (`scheduledDate`).
    private val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    private lateinit var email: String
    private lateinit var status: String

    //Titolo della pagina (dinamico in base allo stato).
    private lateinit var tvTitleStatus: TextView
    private lateinit var tvEmptyStatus: TextView

    // RecyclerView delle attività filtrate.
    private lateinit var recyclerStatus: RecyclerView
    private lateinit var adapter: ActivityAdapter

    //SharedPreferences usate per recuperare la vista/ruolo (user/caregiver) e impostare l’adapter.
    private lateinit var sharedPreferences: SharedPreferences
    private val prefsName = "UserProgress"
    private val isUser = "isUser"

    /**
     * Struttura di supporto per ridurre letture ripetute:
     * contiene id attività, data pianificata in stringa e flag completamento.
     */
    data class Row(
        val id: String,
        val dateStr: String,
        val completed: Boolean
    )

    /**
     * Inizializza la schermata:
     * - recupera extra (email, status)
     * - setup RecyclerView e adapter
     * - imposta titolo dinamico in base allo stato
     * - avvia il caricamento dati
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_status_activities)
        sharedPreferences = getSharedPreferences(prefsName, MODE_PRIVATE)

        //extras
        email = intent.getStringExtra("email") ?: ""
        status = intent.getStringExtra("status") ?: "ongoing"

        //view refs
        tvTitleStatus = findViewById(R.id.tvTitleStatus)
        tvEmptyStatus = findViewById(R.id.tvEmptyStatus)
        recyclerStatus = findViewById(R.id.recyclerStatus)

        val isUserView = sharedPreferences.getBoolean(isUser, false)
        adapter = ActivityAdapter(isUser = isUserView)
        recyclerStatus.layoutManager = LinearLayoutManager(this)
        recyclerStatus.adapter = adapter

        findViewById<ImageButton>(R.id.btnBackStatus).setOnClickListener { finish() }

        // titolo dinamico
        tvTitleStatus.text = when (status) {
            "ongoing"   -> getString(R.string.ongoing_activities_title)
            "completed" -> getString(R.string.completed_activities_title)
            "to_start"  -> getString(R.string.to_start_activities_title)
            "overdue"   -> getString(R.string.overdue_activities_title)
            "to_do"     -> getString(R.string.ongoing_activities_title)
            else        -> getString(R.string.activities)
        }

        loadDataForStatus()
    }

    /**
     * Carica attività e sotto-attività e filtra in base allo stato richiesto:
     * 1) valida l’email utente
     * 2) legge tutte le attività da `activities` filtrando per `userId = email`
     * 3) recupera tutte le sotto-attività da `subtasks` con `whereIn("activityId", activityIds)`
     * 4) calcola per ogni attività: numero totale di subtasks e numero di subtasks completate
     * 5) filtra i documenti attività in base allo stato richiesto
     * 6) mappa i documenti filtrati in oggetti [Activity], ordina per data e startTime e aggiorna l’adapter
     */
    private fun loadDataForStatus() {
        if (email.isEmpty()) {
            Toast.makeText(this, getString(R.string.err_no_user_selected), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        db.collection("activities")
            .whereEqualTo("userId", email)
            .get()
            .addOnSuccessListener { qs ->
                val rows = qs.documents.map { doc ->
                    Row(
                        id = doc.id,
                        dateStr = doc.getString("scheduledDate") ?: "",
                        completed = doc.getBoolean("isCompleted") ?: false
                    )
                }

                if (rows.isEmpty()) {
                    showEmpty()
                    return@addOnSuccessListener
                }

                val activityIds = rows.map { it.id }

                db.collection("subtasks")
                    .whereIn("activityId", activityIds)
                    .get()
                    .addOnSuccessListener { subtasksSnap ->
                        // mappa activityId -> (totSub, completedSub)
                        val mapCounts = mutableMapOf<String, Pair<Int, Int>>()
                        subtasksSnap.documents.forEach { sDoc ->
                            val aId = sDoc.getString("activityId") ?: return@forEach
                            val isCompleted = sDoc.getBoolean("isCompleted") ?: false

                            val (tot, done) = mapCounts[aId] ?: (0 to 0)
                            mapCounts[aId] = if (isCompleted) (tot + 1 to done + 1) else (tot + 1 to done)
                        }

                        val today = LocalDate.now()

                        // costruisce la lista di Activity in base allo status richiesto
                        val filteredDocs = qs.documents.filter { doc ->
                            val row = rows.first { it.id == doc.id }
                            val (totSub, doneSub) = mapCounts[row.id] ?: (0 to 0)

                            // data dell'attività (se valida)
                            val date = row.dateStr.takeIf { it.isNotEmpty() }?.let {
                                runCatching { LocalDate.parse(it, fmt) }.getOrNull()
                            }

                            val noneStarted = (totSub == 0 || doneSub == 0)
                            val someButNotAll = (doneSub in 1 until totSub)

                            val isPast = date?.isBefore(today) == true

                            val isTodayOrFuture = date == null || !date.isBefore(today)

                            when (status) {
                                // COMPLETED: come nei contatori, solo se isCompleted == true
                                "completed" -> row.completed

                                // ONGOING: almeno una sub completata ma non tutte, attività non completata
                                "ongoing" ->
                                    !row.completed && someButNotAll

                                // TO START: nessuna sub iniziata, data oggi o futura (o nulla)
                                "to_start" ->
                                    !row.completed && noneStarted && isTodayOrFuture

                                // OVERDUE: nessuna sub iniziata, data nel passato
                                "overdue" ->
                                    !row.completed && noneStarted && isPast

                                "to_do" ->
                                    !row.completed

                                else -> false
                            }
                        }

                        if (filteredDocs.isEmpty()) {
                            showEmpty()
                        } else {
                            val activities = filteredDocs.map { doc ->
                                Activity(
                                    title = doc.getString("title") ?: "",
                                    description = doc.getString("description") ?: "",
                                    id = doc.id,
                                    imageUrl = doc.getString("imageUrl"),
                                    isCompleted = doc.getBoolean("isCompleted") ?: false,
                                    startTime =  doc.getString("startTime"),
                                    scheduledDate = doc.getString("scheduledDate"),
                                    endTime = doc.getTimestamp("endTime"),
                                    caregiverComment = doc.getString("caregiverComment"),
                                    caregiverCommentImageUrl = doc.getString("caregiverCommentImageUrl"),
                                    caregiverRating = (doc.getLong("caregiverRating") ?: 0L).toInt(),
                                    caregiverActivityComment = doc.getString("caregiverActivityComment")
                                )
                            }.sortedWith(compareByDescending<Activity> { activity ->
                                // Ordina per data
                                try {
                                    if (activity.scheduledDate != null) {
                                        LocalDate.parse(activity.scheduledDate, fmt)
                                    } else {
                                        LocalDate.MIN
                                    }
                                } catch (_: Exception) {
                                    LocalDate.MIN
                                }
                            }.thenByDescending { activity ->
                                activity.startTime ?: ""
                            })
                            tvEmptyStatus.visibility = View.GONE
                            recyclerStatus.visibility = View.VISIBLE
                            adapter.updateData(activities)
                        }
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.err_loading_user_activities), Toast.LENGTH_SHORT).show()
                showEmpty()
            }
    }

    /**
     * Mostra lo stato vuoto:
     * - nasconde la RecyclerView
     * - mostra il testo "nessuna attività"
     */
    private fun showEmpty() {
        recyclerStatus.visibility = View.GONE
        tvEmptyStatus.visibility = View.VISIBLE
    }
}