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

class UserStatusActivitiesActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    private lateinit var email: String
    private lateinit var status: String

    private lateinit var tvTitleStatus: TextView
    private lateinit var tvEmptyStatus: TextView
    private lateinit var recyclerStatus: RecyclerView
    private lateinit var adapter: ActivityAdapter

    private lateinit var sharedPreferences: SharedPreferences
    private val prefsName = "UserProgress"
    private val isUser = "isUser"

    data class Row(
        val id: String,
        val dateStr: String,
        val completed: Boolean
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_status_activities)
        sharedPreferences = getSharedPreferences(prefsName, MODE_PRIVATE)

        // ----- extras -----
        email = intent.getStringExtra("email") ?: ""
        status = intent.getStringExtra("status") ?: "ongoing"

        // ----- view refs -----
        tvTitleStatus = findViewById(R.id.tvTitleStatus)
        tvEmptyStatus = findViewById(R.id.tvEmptyStatus)
        recyclerStatus = findViewById(R.id.recyclerStatus)

        val isUserView = sharedPreferences.getBoolean(isUser, false)
        adapter = ActivityAdapter(isUser = isUserView)
        recyclerStatus.layoutManager = LinearLayoutManager(this)
        recyclerStatus.adapter = adapter

        // back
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

                        // costruisco la lista di Activity in base allo status richiesto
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
                                // Ordina per DATA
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
                            adapter.updateData(activities,status)
                        }
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.err_loading_user_activities), Toast.LENGTH_SHORT).show()
                showEmpty()
            }
    }

    private fun showEmpty() {
        recyclerStatus.visibility = View.GONE
        tvEmptyStatus.visibility = View.VISIBLE
    }
}