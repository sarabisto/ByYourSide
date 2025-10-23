package com.project.byyourside

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import com.google.firebase.firestore.FirebaseFirestore
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

class UserOverviewActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }

    private lateinit var ivProfile: ImageView
    private lateinit var tvHeaderName: TextView
    private lateinit var tvHeaderEmail: TextView

    private lateinit var tvAssigned: TextView
    private lateinit var tvCompleted: TextView

    private lateinit var tvDayStreak: TextView
    private lateinit var tvActivityStreak: TextView

    private lateinit var tvBacklogCount: TextView
    private lateinit var tvBacklogList: TextView

    private lateinit var loader: ProgressBar

    private val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    private var email = ""
    private var name = ""
    private var surname = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_overview)

        // ------- extras dal caregiver list -------
        email = intent.getStringExtra("email") ?: ""
        name = intent.getStringExtra("name") ?: ""
        surname = intent.getStringExtra("surname") ?: ""

        // ------- view refs -------
        ivProfile = findViewById(R.id.ivProfile)
        tvHeaderName = findViewById(R.id.tvHeaderName)
        tvHeaderEmail = findViewById(R.id.tvHeaderEmail)

        tvAssigned = findViewById(R.id.tvAssigned)
        tvCompleted = findViewById(R.id.tvCompleted)

        tvDayStreak = findViewById(R.id.tvDayStreak)
        tvActivityStreak = findViewById(R.id.tvActivityStreak)

        tvBacklogCount = findViewById(R.id.tvBacklogCount)
        tvBacklogList = findViewById(R.id.tvBacklogList)

        loader = findViewById(R.id.progress)

        // ------- header -------
        tvHeaderName.text = NameFormatter.fullName(name, surname)
        tvHeaderEmail.text = email
        ivProfile.setImageResource(R.drawable.person_circle)
        db.collection("users").whereEqualTo("email", email).limit(1).get()
            .addOnSuccessListener { qs ->
                val key = qs.documents.firstOrNull()?.getString("profileImageKey")
                ivProfile.setImageResource(ProfileIcons.fromKey(key))
            }

        // back
        findViewById<ImageButton>(R.id.btnBackUserOverview).setOnClickListener { finish() }

        // ------- click: Completate -------
        findViewById<View>(R.id.containerCompleted).setOnClickListener {
            startActivity(
                Intent(this, CompletedActivitiesActivity::class.java)
                    .putExtra("targetEmail", email)
            )
        }

        // ------- click: In corso -------
        findViewById<View>(R.id.containerAssigned).setOnClickListener {
            startActivity(
                Intent(this, AssignedActivitiesActivity::class.java)
                    .putExtra("targetEmail", email)
            )
        }

        // ------- click: Giornate arretrate -------
        findViewById<androidx.cardview.widget.CardView>(R.id.cardBacklog).setOnClickListener {
            val i = Intent(this, OverdueActivitiesActivity::class.java).apply {
                putExtra("targetEmail", email)   // <— usa SEMPRE targetEmail
                putExtra("name", name)
                putExtra("surname", surname)
            }
            startActivity(i)
        }

        // Unico pulsante: "Gestione tasks"
        findViewById<View>(R.id.btnManageTasks).setOnClickListener {
            startActivity(
                Intent(this, ManageTasksActivity::class.java)
                    .putExtra("targetEmail", email)
                    .putExtra("mode", "both")   // <— MOSTRA MODIFICA + ELIMINA
            )
        }

        // recap counters/streak/backlog
        loadRecap()
    }

    private data class Row(val dateStr: String, val completed: Boolean)

    private fun loadRecap() {
        loader.visibility = View.VISIBLE

        db.collection("activities")
            .whereEqualTo("userId", email)
            .get()
            .addOnSuccessListener { qs ->
                val rows = qs.documents.map {
                    Row(
                        dateStr = it.getString("scheduledDate") ?: "",
                        completed = it.getBoolean("isCompleted") ?: false
                    )
                }

                val toDo = rows.count { !it.completed }
                val completed = rows.count { it.completed }

                tvAssigned.text = toDo.toString()
                tvCompleted.text = completed.toString()

                val parsed = rows.mapNotNull { r ->
                    val d = safeParse(r.dateStr)
                    if (d != null) Pair(d, r.completed) else null
                }.sortedByDescending { it.first }

                val dayStreak = computeDayStreak(parsed)
                tvDayStreak.text = getString(R.string.day_streak_label, dayStreak)

                val activityStreak = computeActivityStreak(parsed)
                tvActivityStreak.text = getString(R.string.activity_streak_label, activityStreak)

                val backlog = computeBacklogDates(parsed)
                tvBacklogCount.text = backlog.size.toString()
                tvBacklogList.text = if (backlog.isEmpty())
                    getString(R.string.no_backlog)
                else backlog.take(5).joinToString("\n") { it.format(fmt) }

                loader.visibility = View.GONE
            }
            .addOnFailureListener {
                loader.visibility = View.GONE
                Toast.makeText(this, "Errore caricamento.", Toast.LENGTH_SHORT).show()
            }
    }

    private fun safeParse(s: String) =
        try { LocalDate.parse(s, fmt) } catch (_: DateTimeParseException) { null }

    private fun computeDayStreak(parsed: List<Pair<LocalDate, Boolean>>): Int {
        if (parsed.isEmpty()) return 0
        val today = LocalDate.now()
        val byDay = parsed.groupBy { it.first }.mapValues { it.value.all { p -> p.second } }
        var streak = 0
        var cursor = today
        while (true) {
            val ok = byDay[cursor] ?: false
            if (ok) { streak++; cursor = cursor.minusDays(1) } else break
        }
        return streak
    }

    private fun computeActivityStreak(parsed: List<Pair<LocalDate, Boolean>>): Int {
        var c = 0
        for ((_, completed) in parsed) { if (completed) c++ else break }
        return c
    }

    private fun computeBacklogDates(parsed: List<Pair<LocalDate, Boolean>>): List<LocalDate> {
        val today = LocalDate.now()
        val byDay = parsed.groupBy { it.first }
        val out = mutableListOf<LocalDate>()
        for ((d, list) in byDay) {
            if (d.isBefore(today) && !list.all { it.second }) out += d
        }
        return out.sortedDescending()
    }
}