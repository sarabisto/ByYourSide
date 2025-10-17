package com.project.byyourside

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import androidx.core.content.edit

class HomeUser : BaseHomeActivity() {

    private lateinit var activityAdapter: ActivityAdapter
    private lateinit var days: List<Day>
    private lateinit var dayAdapter: DayAdapter
    private val db = FirebaseFirestore.getInstance()

    override fun getLayoutResource(): Int = R.layout.activity_home_user

    override fun setupSpecificViews() {
        setupActivitiesRecyclerView()
        setupUndatedActivitiesRecyclerView()
        setupDaysRecyclerView()
        setupCalendar()
        checkPendingAlarms()
        showSetAlarmsMenuItem(true)


        // Apertura schermata "Completate"
        findViewById<View>(R.id.btnOpenCompleted).setOnClickListener {
            startActivity(Intent(this, CompletedActivitiesActivity::class.java))
        }

        // Apertura schermata "Arretrate" con il punto esclamativo (TextView tvOverdue)
        findViewById<TextView>(R.id.tvOverdue).setOnClickListener {
            startActivity(Intent(this, OverdueActivitiesActivity::class.java))
        }
    }

    private fun setupActivitiesRecyclerView() {
        val activitiesRecyclerView = findViewById<RecyclerView>(R.id.activitiesRecyclerView)
        activityAdapter = ActivityAdapter()

        activitiesRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@HomeUser)
            adapter = activityAdapter
            setHasFixedSize(true)
        }
    }

    private fun setupUndatedActivitiesRecyclerView() {
        val recyclerViewUndated = findViewById<RecyclerView>(R.id.recyclerViewUndated)
        val undatedAdapter = ActivityAdapter()

        recyclerViewUndated.layoutManager = LinearLayoutManager(this)
        recyclerViewUndated.adapter = undatedAdapter

        db.collection("activities")
            .whereEqualTo("userId", FirebaseAuth.getInstance().currentUser?.email)
            .whereEqualTo("isCompleted", false)
            .whereEqualTo("scheduledDate", null)
            .get()
            .addOnSuccessListener { result ->
                val activities = result.map { doc ->
                    Activity(
                        title = doc.getString("title") ?: "",
                        description = doc.getString("description") ?: "",
                        id = doc.id,
                        imageUrl = doc.getString("imageUrl"),
                        caregiverComment = doc.getString("caregiverComment"),
                        caregiverCommentImageUrl = doc.getString("caregiverCommentImageUrl")
                    )
                }
                undatedAdapter.submitList(activities)
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore nel caricamento delle attività senza data", Toast.LENGTH_SHORT).show()
            }
    }

    private fun setupDaysRecyclerView() {
        val daysRecyclerView = findViewById<RecyclerView>(R.id.daysRecyclerView)
        daysRecyclerView.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)

        val today = Calendar.getInstance()
        days = generateCurrentWeekDays(today)

        val selectedIndex = days.indexOfFirst { it.isSelected }

        dayAdapter = DayAdapter(days) { selectedDayIndex ->
            val selectedDate = days[selectedDayIndex].fullDate
            updateActivitiesForDay(selectedDate)
        }

        daysRecyclerView.adapter = dayAdapter

        if (selectedIndex != -1) {
            val selectedDate = days[selectedIndex].fullDate
            updateActivitiesForDay(selectedDate)
        }
    }

    private fun updateActivitiesForDay(schedulateDate: String) {
        db.collection("activities")
            .whereEqualTo("scheduledDate", schedulateDate)
            .whereEqualTo("userId", FirebaseAuth.getInstance().currentUser?.email)
            .get()
            .addOnSuccessListener { result ->
                val activities = result.map { doc ->
                    Activity(
                        title = doc.getString("title") ?: "",
                        description = doc.getString("description") ?: "",
                        id = doc.id,
                        imageUrl = doc.getString("imageUrl"),
                        isCompleted = doc.getBoolean("isCompleted") ?: false,
                        caregiverComment = doc.getString("caregiverComment"),
                        caregiverCommentImageUrl = doc.getString("caregiverCommentImageUrl")
                    )
                }

                // Aggiorna streak giorni consecutivi in SharedPreferences
                val allCompleted = activities.all { it.isCompleted }
                val sharedPreferences = getSharedPreferences("UserProgress", MODE_PRIVATE)
                val lastCheckDate = sharedPreferences.getString("lastCheckDate", "")
                val today = schedulateDate

                if (lastCheckDate != today) {
                    sharedPreferences.edit { putString("lastCheckDate", today) }
                    val currentDays = sharedPreferences.getInt("consecutiveDays", 0)
                    if (allCompleted && activities.isNotEmpty()) {
                        sharedPreferences.edit {
                            putInt("consecutiveDays", currentDays + 1)
                        }
                    } else {
                        sharedPreferences.edit { putInt("consecutiveDays", 0) }
                    }
                }

                activityAdapter.submitList(activities)
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore durante il recupero delle attività", Toast.LENGTH_SHORT).show()
            }
    }

    private fun setupCalendar() {
        val calendarButton = findViewById<ImageButton>(R.id.buttonOpenCalendar)
        calendarButton.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
                onDateSelected(selectedDay, selectedMonth + 1, selectedYear)
            }, year, month, day).show()
        }
    }

    private fun onDateSelected(day: Int, month: Int, year: Int) {
        val selectedCalendar = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }

        days = generateCurrentWeekDays(selectedCalendar)

        val selectedDateStr =
            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(selectedCalendar.time)
        val selectedIndex = days.indexOfFirst { it.fullDate == selectedDateStr }

        dayAdapter.updateDays(days)

        if (selectedIndex != -1) {
            dayAdapter.selectDay(selectedIndex)
            updateActivitiesForDay(days[selectedIndex].fullDate)
        } else {
            dayAdapter.selectDay(0)
            updateActivitiesForDay(days[0].fullDate)
        }
    }

    private fun generateCurrentWeekDays(referenceDate: Calendar = Calendar.getInstance()): List<Day> {
        val days = mutableListOf<Day>()
        val calendar = referenceDate.clone() as Calendar

        calendar.firstDayOfWeek = Calendar.MONDAY
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val offset = (dayOfWeek + 7 - Calendar.MONDAY) % 7
        calendar.add(Calendar.DAY_OF_MONTH, -offset)

        val selectedDay = referenceDate.get(Calendar.DAY_OF_MONTH)
        val selectedMonth = referenceDate.get(Calendar.MONTH)
        val selectedYear = referenceDate.get(Calendar.YEAR)

        for (i in 0 until 7) {
            val dayNumber = getString(R.string.day_string, calendar.get(Calendar.DAY_OF_MONTH))
            val dayLetter = when (calendar.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "L"
                Calendar.TUESDAY -> "M"
                Calendar.WEDNESDAY -> "M"
                Calendar.THURSDAY -> "G"
                Calendar.FRIDAY -> "V"
                Calendar.SATURDAY -> "S"
                Calendar.SUNDAY -> "D"
                else -> ""
            }

            val fullDate =
                SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(calendar.time)
            val isSelected = calendar.get(Calendar.DAY_OF_MONTH) == selectedDay &&
                    calendar.get(Calendar.MONTH) == selectedMonth &&
                    calendar.get(Calendar.YEAR) == selectedYear

            days.add(Day(dayNumber, dayLetter, fullDate, isSelected))
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }

        return days
    }

    private fun checkPendingAlarms() {
        val currentUser = FirebaseAuth.getInstance().currentUser
        currentUser?.email?.let { userEmail ->
            val db = FirebaseFirestore.getInstance()

            db.collection("activities")
                .whereEqualTo("userId", userEmail)
                .whereEqualTo("alarmPending", true)
                .whereEqualTo("isCompleted", false)
                .get()
                .addOnSuccessListener { documents ->
                    if (!documents.isEmpty) {
                        showAlarmSchedulerDialog()
                    }
                }
        }
    }

    private fun showAlarmSchedulerDialog() {
        AlertDialog.Builder(this)
            .setTitle("Nuove Attività")
            .setMessage("Hai nuove attività assegnate. Vuoi schedulare gli allarmi?")
            .setPositiveButton("Sì") { _, _ ->
                startActivity(Intent(this, AlarmSchedulerActivity::class.java))
            }
            .setNegativeButton("Più tardi") { _, _ ->
                // L'utente può schedulare più tardi
            }
            .setCancelable(false)
            .show()
    }
}