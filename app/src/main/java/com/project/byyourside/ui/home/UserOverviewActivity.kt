package com.project.byyourside.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.FirebaseFirestore
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import kotlin.math.roundToInt
import java.time.LocalTime
import java.time.ZoneId

import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.formatter.ValueFormatter
import com.project.byyourside.R
import com.project.byyourside.ui.activities.manage.ManageTasksActivity
import com.project.byyourside.util.NameFormatter
import com.project.byyourside.util.ProfileIcons

private lateinit var lineChart: LineChart

class UserOverviewActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }

    private lateinit var ivProfile: ImageView
    private lateinit var tvHeaderName: TextView
    private lateinit var tvHeaderEmail: TextView

    private lateinit var tvAssigned: TextView
    private lateinit var tvCompleted: TextView
    private lateinit var tvToStart: TextView
    private lateinit var tvLate: TextView
    private lateinit var tvTodaySummary: TextView
    private lateinit var tvTodayMessage: TextView
    private lateinit var tvAvgTime: TextView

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
        tvTodaySummary = findViewById(R.id.tvTodaySummary)
        tvTodayMessage = findViewById(R.id.tvTodayMessage)

        tvAssigned = findViewById(R.id.tvAssigned)
        tvCompleted = findViewById(R.id.tvCompleted)
        tvToStart = findViewById(R.id.tvToStart)
        tvLate = findViewById(R.id.tvLate)

        loader = findViewById(R.id.progress)

        lineChart = findViewById(R.id.lineChart)
        setupChartAppearance()
        startRealtimeChart()

        tvTodaySummary = findViewById(R.id.tvTodaySummary)
        tvTodayMessage = findViewById(R.id.tvTodayMessage)
        tvAvgTime = findViewById(R.id.tvAvgTime)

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

        // Ongoing
        findViewById<View>(R.id.containerAssigned).setOnClickListener {
            openStatusPage("ongoing")
        }

        // Completed
        findViewById<View>(R.id.containerCompleted).setOnClickListener {
            openStatusPage("completed")
        }

        // To start
        findViewById<View>(R.id.containerToStart).setOnClickListener {
            openStatusPage("to_start")
        }

        // Overdue
        findViewById<View>(R.id.containerLate).setOnClickListener {
            openStatusPage("overdue")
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
    private fun setupChartAppearance() {
        lineChart.description.isEnabled = false
        lineChart.legend.isEnabled = false
        lineChart.axisRight.isEnabled = false
        lineChart.axisLeft.axisMinimum = 0f
        lineChart.xAxis.position = XAxis.XAxisPosition.BOTTOM
        lineChart.xAxis.granularity = 1f
    }

    /**
     * Ascolta Firestore e aggiorna il grafico ogni volta che cambiano le attività
     * (solo le attività dell'utente negli ultimi 14 giorni).
     */
    private fun startRealtimeChart() {
        val today = LocalDate.now()
        val start = today.minusDays(13) // 14 giorni inclusi

        // 14 giorni da start a today
        val days = (0..13).map { start.plusDays(it.toLong()) }
        // mappa LocalDate -> indice nell’array
        val dayIndex = days.withIndex().associate { it.value to it.index }

        db.collection("activities")
            .whereEqualTo("userId", email)
            .addSnapshotListener { qs, _ ->
                if (qs == null) return@addSnapshotListener

                // Conta quante COMPLETATE per ciascun giorno
                val counts = MutableList(days.size) { 0 }

                for (d in qs.documents) {
                    val dateStr = d.getString("scheduledDate") ?: continue
                    val done = d.getBoolean("isCompleted") ?: false
                    if (!done) continue

                    val date = try {
                        LocalDate.parse(dateStr, fmt)   // fmt = "dd/MM/yyyy"
                    } catch (_: Exception) {
                        null
                    } ?: continue

                    // Considera solo le date nell’intervallo [start, today]
                    if (date.isBefore(start) || date.isAfter(today)) continue

                    val idx = dayIndex[date] ?: continue
                    counts[idx] = counts[idx] + 1
                }

                // Converto in Entry per la linea
                val entries = counts.mapIndexed { i, v -> Entry(i.toFloat(), v.toFloat()) }
                val set = LineDataSet(entries, "").apply {
                    setDrawCircles(true)
                    setDrawValues(false)
                    lineWidth = 2f
                    color = ContextCompat.getColor(this@UserOverviewActivity, R.color.lightBrown)
                    setCircleColor(color)
                    mode = LineDataSet.Mode.CUBIC_BEZIER
                }

                // Asse Y: almeno 0..5, ma cresce se servono più valori
                val maxCount = counts.maxOrNull() ?: 0
                val top = maxOf(5, maxCount + 1)

                lineChart.axisLeft.apply {
                    axisMinimum = 0f
                    axisMaximum = top.toFloat()
                    granularity = 1f
                    setLabelCount(top + 1, true)
                    valueFormatter = object : ValueFormatter() {
                        override fun getFormattedValue(value: Float) = value.toInt().toString()
                    }
                }
                lineChart.axisRight.isEnabled = false

                // etichette X: solo giorno del mese (27, 28, 29, 30, 1, 2, …)
                lineChart.xAxis.valueFormatter =
                    com.github.mikephil.charting.formatter.IndexAxisValueFormatter(
                        days.map { it.dayOfMonth.toString() }
                    )

                lineChart.data = LineData(set)
                lineChart.invalidate()
            }
    }

    private data class Row(
        val id: String,
        val dateStr: String,
        val completed: Boolean
    )

    private fun openStatusPage(status: String) {
        val intent = Intent(this, UserStatusActivitiesActivity::class.java)
        intent.putExtra("email", email)   // l’utente che stai guardando
        intent.putExtra("status", status) // "ongoing", "completed", "to_start", "overdue"
        startActivity(intent)
    }

    private fun loadRecap() {
        loader.visibility = View.VISIBLE

        db.collection("activities")
            .whereEqualTo("userId", email)
            .get()
            .addOnSuccessListener { qs ->
                val rows = qs.documents.map {
                    Row(
                        id = it.id,
                        dateStr = it.getString("scheduledDate") ?: "",
                        completed = it.getBoolean("isCompleted") ?: false
                    )
                }

                // -------- TEMPO MEDIO COMPLETAMENTO ATTIVITÀ --------
                val completedDocs = qs.documents.filter { it.getBoolean("isCompleted") == true }

                val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

                val durationsMinutes = completedDocs.mapNotNull { doc ->
                    val startStr = doc.getString("startTime") ?: return@mapNotNull null
                    val schedStr = doc.getString("scheduledDate") ?: return@mapNotNull null
                    val endTs = doc.getTimestamp("endTime") ?: return@mapNotNull null

                    // orario di start (solo HH:mm)
                    val startLocalTime = try {
                        LocalTime.parse(startStr, timeFmt)
                    } catch (_: Exception) {
                        return@mapNotNull null
                    }

                    // data di riferimento: scheduledDate (10/12/2025 ecc.)
                    val schedDate = try {
                        LocalDate.parse(schedStr, fmt)   // fmt = "dd/MM/yyyy"
                    } catch (_: Exception) {
                        return@mapNotNull null
                    }

                    // start = scheduledDate + startTime
                    val zone = ZoneId.systemDefault()
                    val startDateTime = schedDate.atTime(startLocalTime)
                    val startMillis = startDateTime.atZone(zone).toInstant().toEpochMilli()

                    // end = endTime (timestamp reale)
                    val endInstant = endTs.toDate().toInstant()
                    val endMillis = endInstant.toEpochMilli()

                    val diffMillis = endMillis - startMillis
                    if (diffMillis <= 0L) return@mapNotNull null  // scarta casi strani

                    diffMillis / 60000.0   // minuti (Double)
                }

                if (durationsMinutes.isEmpty()) {
                    tvAvgTime.text = getString(R.string.avg_completion_placeholder)
                } else {
                    val avgMinutes = durationsMinutes.average()
                    val hours = (avgMinutes / 60).toInt()
                    val minutes = avgMinutes.roundToInt() % 60

                    tvAvgTime.text = when {
                        hours > 0 ->
                            getString(R.string.avg_completion_format_hm, hours, minutes)
                        else ->
                            getString(R.string.avg_completion_format_m, minutes)
                    }
                }

                val today = LocalDate.now()
                val todayStr = today.format(fmt)

                // -------- COMPLETED (attività segnate complete) --------
                val completedCount = rows.count { it.completed }
                tvCompleted.text = completedCount.toString()

                // -------- CARD "ATTIVITÀ DI OGGI" --------
                val todayAll = rows.filter { it.dateStr == todayStr }
                val todayCompleted = todayAll.count { it.completed }
                val todayTotal = todayAll.size
                val todayTodo = todayAll.count { !it.completed }

                tvTodaySummary.text = getString(
                    R.string.today_summary_format,
                    todayCompleted,
                    todayTotal
                )
                tvTodayMessage.text = when {
                    todayTotal == 0 -> getString(R.string.today_no_tasks)
                    todayTodo == 0  -> getString(R.string.today_all_completed)
                    else            -> getString(R.string.today_still_to_do, todayTodo)
                }

                // Se non ci sono attività, azzero gli altri contatori e finisco
                if (rows.isEmpty()) {
                    tvAssigned.text = "0"   // ongoing
                    tvToStart.text = "0"
                    tvLate.text = "0"
                    loader.visibility = View.GONE
                    return@addOnSuccessListener
                }

                // -------- TO START / ONGOING / LATE via SOTTO-ATTIVITÀ --------
                val activityIds = rows.map { it.id }

                db.collection("subtasks")
                    .whereIn("activityId", activityIds)
                    .get()
                    .addOnSuccessListener { subSnap ->
                        val totalByActivity = mutableMapOf<String, Int>()
                        val completedByActivity = mutableMapOf<String, Int>()

                        for (doc in subSnap.documents) {
                            val actId = doc.getString("activityId") ?: continue
                            val subCompleted = doc.getBoolean("isCompleted") ?: false

                            totalByActivity[actId] = (totalByActivity[actId] ?: 0) + 1
                            if (subCompleted) {
                                completedByActivity[actId] = (completedByActivity[actId] ?: 0) + 1
                            }
                        }

                        var toStart = 0
                        var ongoing = 0
                        var late = 0

                        for (r in rows) {
                            // le attività già complete le contiamo solo in "Completed"
                            if (r.completed) continue

                            val totalSubs = totalByActivity[r.id] ?: 0
                            val doneSubs = completedByActivity[r.id] ?: 0

                            val date = try {
                                LocalDate.parse(r.dateStr, fmt)
                            } catch (_: Exception) {
                                null
                            }

                            val noneStarted = (totalSubs == 0 || doneSubs == 0)
                            val someButNotAll = (doneSubs in 1 until totalSubs)

                            when {
                                // almeno una sotto-attività fatta ma non tutte → ONGOING
                                someButNotAll -> ongoing++

                                // nessuna sub completata → TO START / LATE in base alla data
                                noneStarted && date != null -> {
                                    when {
                                        date.isBefore(today) -> late++
                                        date.isEqual(today) || date.isAfter(today) -> toStart++
                                    }
                                }

                                // se non ho data valida, le considero "to start" neutre
                                noneStarted && date == null -> toStart++
                            }
                        }

                        tvAssigned.text = ongoing.toString()   // ongoing
                        tvToStart.text = toStart.toString()
                        tvLate.text = late.toString()

                        loader.visibility = View.GONE
                    }
                    .addOnFailureListener {
                        loader.visibility = View.GONE
                        Toast.makeText(this, getString(R.string.err_loading_subtasks), Toast.LENGTH_SHORT).show()                    }
            }
            .addOnFailureListener {
                loader.visibility = View.GONE
                Toast.makeText(this, getString(R.string.err_loading_generic), Toast.LENGTH_SHORT).show()            }
    }
}