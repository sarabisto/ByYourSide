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
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.FirebaseFirestore
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet

import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.formatter.ValueFormatter

private lateinit var lineChart: LineChart

class UserOverviewActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }

    private lateinit var ivProfile: ImageView
    private lateinit var tvHeaderName: TextView
    private lateinit var tvHeaderEmail: TextView

    private lateinit var tvAssigned: TextView
    private lateinit var tvCompleted: TextView
    private lateinit var tvTodaySummary: TextView
    private lateinit var tvTodayMessage: TextView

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

        loader = findViewById(R.id.progress)

        lineChart = findViewById(R.id.lineChart)
        setupChartAppearance()
        startRealtimeChart()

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

        // Preparo l’asse X: etichette gg/MM
        val days = (0..13).map { start.plusDays(it.toLong()) }
        val dayLabels = days.map { it.format(fmt) }  // "dd/MM/yyyy" (stesso formato del DB)

        // Listener in tempo reale
        db.collection("activities")
            .whereEqualTo("userId", email)
            .whereGreaterThanOrEqualTo("scheduledDate", dayLabels.first())
            .whereLessThanOrEqualTo("scheduledDate", dayLabels.last())
            .addSnapshotListener { qs, _ ->
                if (qs == null) return@addSnapshotListener

                // Conta quante COMPLETATE per ciascun giorno
                val counts = MutableList(days.size) { 0 }
                for (d in qs.documents) {
                    val dateStr = d.getString("scheduledDate") ?: continue
                    val done = d.getBoolean("isCompleted") ?: false
                    if (!done) continue
                    val idx = dayLabels.indexOf(dateStr)
                    if (idx >= 0) counts[idx] = counts[idx] + 1
                }

                // Converto in Entry per la linea
                val entries = counts.mapIndexed { i, v -> Entry(i.toFloat(), v.toFloat()) }
                val set = LineDataSet(entries, "").apply {
                    setDrawCircles(true)
                    setDrawValues(false)
                    lineWidth = 2f
                    // niente colori specifici se vuoi restare sul tema; altrimenti:
                    color = ContextCompat.getColor(this@UserOverviewActivity, R.color.lightBrown)
                    setCircleColor(color)
                    mode = LineDataSet.Mode.CUBIC_BEZIER
                }

                // Asse Y dinamico: 0..max con step 1
                // Asse Y: almeno 0..5, ma cresce se servono più valori
                val maxCount = (counts.maxOrNull() ?: 0)
                val top = maxOf(5, maxCount + 1)   // minimo 5 -> etichette 0..5

                lineChart.axisLeft.apply {
                    axisMinimum = 0f
                    axisMaximum = top.toFloat()
                    granularity = 1f
                    setLabelCount(top + 1, true)   // stampa 0..top
                    valueFormatter = object : ValueFormatter() {
                        override fun getFormattedValue(value: Float) = value.toInt().toString()
                    }
                }
                lineChart.axisRight.isEnabled = false

                lineChart.xAxis.valueFormatter = com.github.mikephil.charting.formatter.IndexAxisValueFormatter(
                    days.map { it.dayOfMonth.toString() } // etichette brevi: solo giorno del mese
                )

                lineChart.data = LineData(set)
                lineChart.invalidate()
            }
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

                // Totali (lasciato invariato)
                val toDo = rows.count { !it.completed }
                val completed = rows.count { it.completed }
                tvAssigned.text = toDo.toString()
                tvCompleted.text = completed.toString()

                // ---- NUOVO: card "Attività di oggi" ----
                val todayStr = LocalDate.now().format(fmt) // "dd/MM/yyyy"
                val todayAll = rows.filter { it.dateStr == todayStr }
                val todayCompleted = todayAll.count { it.completed }
                val todayTotal = todayAll.size
                val todayTodo = todayAll.count { !it.completed }

                tvTodaySummary.text = "$todayCompleted / $todayTotal   completate"
                tvTodayMessage.text = when {
                    todayTotal == 0 -> "Nessuna attività pianificata per oggi."
                    todayTodo == 0  -> "Tutte le attività di oggi sono completate!"
                    else            -> "Ancora $todayTodo da completare oggi."
                }

                loader.visibility = View.GONE
            }
            .addOnFailureListener {
                loader.visibility = View.GONE
                Toast.makeText(this, "Errore caricamento.", Toast.LENGTH_SHORT).show()
            }
    }

}