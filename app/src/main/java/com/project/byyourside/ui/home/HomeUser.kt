package com.project.byyourside.ui.home

import android.app.DatePickerDialog
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.edit
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.google.firebase.firestore.ListenerRegistration
import com.project.byyourside.model.Activity
import com.project.byyourside.adapter.activity.ActivityAdapter
import com.project.byyourside.model.Day
import com.project.byyourside.adapter.home.DayAdapter
import com.project.byyourside.R

class HomeUser : BaseHomeActivity() {

    private lateinit var activityAdapter: ActivityAdapter
    private lateinit var days: List<Day>
    private lateinit var dayAdapter: DayAdapter
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val PREFS_NAME = "UserProgress"

    private val currentUserEmail get() = auth.currentUser?.email ?: ""

    override fun getLayoutResource(): Int = R.layout.activity_home_user
    private var activityListener: ListenerRegistration? = null


    override fun setupSpecificViews() {
        setupActivitiesRecyclerView()
        setupDaysRecyclerView()
        setupCalendar()
        showSetAlarmsMenuItem(true)
        syncUserDataToPreferences()

        // Apertura schermata "Completate"
        findViewById<View>(R.id.btnOpenCompleted).setOnClickListener {
            val intent = Intent(this, UserStatusActivitiesActivity::class.java)
            intent.putExtra("email", currentUserEmail)
            intent.putExtra("status", "completed")
            intent.putExtra("isUser", true)
            startActivity(intent)
        }

        // Apertura schermata "Arretrate" con il punto esclamativo (TextView tvOverdue)
        findViewById<TextView>(R.id.tvOverdue).setOnClickListener {
            val intent = Intent(this, UserStatusActivitiesActivity::class.java)
            intent.putExtra("email", currentUserEmail)
            intent.putExtra("status", "overdue")
            intent.putExtra("isUser", true)
            startActivity(intent)
        }
    }

    private fun setupActivitiesRecyclerView() {
        val activitiesRecyclerView = findViewById<RecyclerView>(R.id.activitiesRecyclerView)
        activityAdapter = ActivityAdapter(isUser=true)

        activitiesRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@HomeUser)
            adapter = activityAdapter
            setHasFixedSize(true)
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

        activityListener?.remove()

        activityListener = db.collection("activities")
            .whereEqualTo("scheduledDate", schedulateDate)
            .whereEqualTo("userId", FirebaseAuth.getInstance().currentUser?.email)
            .addSnapshotListener  { snapshot, error ->
                if (error != null) {
                    Toast.makeText(this, getString(R.string.err_load_activities), Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }
                val activities = snapshot?.map { doc ->
                    Activity(
                        title = doc.getString("title") ?: "",
                        description = doc.getString("description") ?: "",
                        id = doc.id,
                        startTime = doc.getString("startTime"),
                        scheduledDate = doc.getString("scheduledDate"),
                        imageUrl = doc.getString("imageUrl"),
                        isCompleted = doc.getBoolean("isCompleted") ?: false,
                        caregiverComment = doc.getString("caregiverComment"),
                        caregiverCommentImageUrl = doc.getString("caregiverCommentImageUrl")
                    )
                }?.sortedBy { it.startTime } ?: emptyList()

                activityAdapter.submitList(activities)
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

    override fun onDestroy() {
        super.onDestroy()
        activityListener?.remove()
    }

    private fun syncUserDataToPreferences() {
        val currentEmail = auth.currentUser?.email ?: return

        db.collection("users")
            .whereEqualTo("email", currentEmail)
            .limit(1)
            .get()
            .addOnSuccessListener { qs ->
                val doc = qs.documents.firstOrNull()
                if (doc != null) {
                    val completedActivities = doc.getLong("completedActivities")?.toInt() ?: 0
                    val dayCount = doc.getLong("day_count")?.toInt() ?: 0
                    val name = doc.getString("name") ?: ""
                    val surname = doc.getString("surname") ?: ""
                    val completeName = getString(R.string.full_name_format,name,surname)

                    getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit {
                        putInt("completedActivities", completedActivities)
                        putInt("day_count", dayCount)
                        putString("completeName",completeName)
                        putBoolean("isUser",true)
                    }

                    Log.d("HomeUser", "Dati gamification aggiornati: Attività=$completedActivities, Giorni=$dayCount")
                }
            }
            .addOnFailureListener {
                Log.e("HomeUser", "Errore sync gamification", it)
            }
    }
}