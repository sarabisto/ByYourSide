package com.project.byyourside

import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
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

    private val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy") // es: "02/10/2025"

    private var email = ""
    private var name = ""
    private var surname = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_overview)

        email = intent.getStringExtra("email") ?: ""
        name = intent.getStringExtra("name") ?: ""
        surname = intent.getStringExtra("surname") ?: ""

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

        // header
        tvHeaderName.text = NameFormatter.fullName(name, surname)
        tvHeaderEmail.text = email
        ivProfile.setImageResource(R.drawable.person_circle)
        db.collection("users").whereEqualTo("email", email).limit(1).get()
            .addOnSuccessListener { qs ->
                val key = qs.documents.firstOrNull()?.getString("profileImageKey")
                ivProfile.setImageResource(ProfileIcons.fromKey(key))
            }

        loadRecap()

        findViewById<ImageButton>(R.id.btnBackUserOverview).setOnClickListener {
            finish()
        }
    }

    private data class Row(
        val dateStr: String,
        val completed: Boolean
    )

    private fun loadRecap() {
        loader.visibility = View.VISIBLE

        // Leggiamo tutte le attività per questo utente (userId = email)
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

                // Totali
                val assigned = rows.size
                val completed = rows.count { it.completed }
                tvAssigned.text = assigned.toString()
                tvCompleted.text = completed.toString()

                // Preparo lista ordinata per data (recente → vecchio)
                val parsed = rows.mapNotNull { r ->
                    val d = safeParse(r.dateStr)
                    if (d != null) Pair(d, r.completed) else null
                }.sortedByDescending { it.first }

                // Streak giorni COMPLETATI (tutte le attività del giorno complete) consecutivi a partire da oggi
                val dayStreak = computeDayStreak(parsed)
                tvDayStreak.text = getString(R.string.day_streak_label, dayStreak)

                // Streak attività consecutive completate (scorro attività dalla più recente finché trovo false)
                val activityStreak = computeActivityStreak(parsed)
                tvActivityStreak.text = getString(R.string.activity_streak_label, activityStreak)

                // Backlog: date < oggi con almeno una incompleta
                val backlog = computeBacklogDates(parsed)
                tvBacklogCount.text = backlog.size.toString()
                tvBacklogList.text = if (backlog.isEmpty())
                    getString(R.string.no_backlog)
                else
                    backlog.take(5).joinToString("\n") { it.format(fmt) }

                loader.visibility = View.GONE
            }
            .addOnFailureListener { e ->
                loader.visibility = View.GONE
                Toast.makeText(this, "Errore caricamento: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun safeParse(s: String): LocalDate? {
        return try { LocalDate.parse(s, fmt) } catch (_: DateTimeParseException) { null }
    }

    // parsed: List<Pair<LocalDate, completed>>
    private fun computeDayStreak(parsed: List<Pair<LocalDate, Boolean>>): Int {
        if (parsed.isEmpty()) return 0
        val today = LocalDate.now()
        // group per giorno -> sono tutte complete?
        val byDay = parsed.groupBy { it.first }
            .mapValues { (_, list) -> list.all { it.second } }

        var streak = 0
        var cursor = today
        while (true) {
            val ok = byDay[cursor] ?: false
            if (ok) {
                streak++
                cursor = cursor.minusDays(1)
            } else break
        }
        return streak
    }

    private fun computeActivityStreak(parsed: List<Pair<LocalDate, Boolean>>): Int {
        var c = 0
        for ((_, completed) in parsed) {
            if (completed) c++ else break
        }
        return c
    }

    private fun computeBacklogDates(parsed: List<Pair<LocalDate, Boolean>>): List<LocalDate> {
        val today = LocalDate.now()
        val byDay = parsed.groupBy { it.first }
        val arrears = mutableListOf<LocalDate>()
        for ((day, list) in byDay) {
            if (day.isBefore(today)) {
                val allDone = list.all { it.second }
                if (!allDone) arrears.add(day)
            }
        }
        return arrears.sortedDescending()
    }
}