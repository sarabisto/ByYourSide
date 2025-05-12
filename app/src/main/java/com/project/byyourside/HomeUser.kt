package com.project.byyourside

import DayAdapter
import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import java.util.Calendar

class HomeUser : BaseHomeActivity() {

    // Modello dati per le attività (mantenuto qui poiché specifico di questa schermata)
    data class Activity(
        val title: String,
        val description: String,
        val time: String
    )

    private lateinit var activityAdapter: ActivityAdapter

    override fun getLayoutResource(): Int = R.layout.activity_home_user

    override fun setupSpecificViews() {
        setupDaysRecyclerView()
        setupActivitiesRecyclerView()

        val bottomNav = findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(R.id.bottom_navigation)

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_chat -> {
                    startActivity(Intent(this, ChatActivity::class.java))
                    true
                }
                R.id.nav_notifications -> {
                    Toast.makeText(this, "Notifiche (coming soon)", Toast.LENGTH_SHORT).show()
                    true
                }
                R.id.nav_rewards -> {
                    Toast.makeText(this, "Premi (coming soon)", Toast.LENGTH_SHORT).show()
                    true
                }
                else -> false
            }
        }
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
        val selectedDate = String.format("%02d/%02d/%04d", day, month, year)
        Toast.makeText(this, "Attività per il $selectedDate", Toast.LENGTH_SHORT).show()

        val index = when (day) {
            in 1..7 -> 0
            in 8..14 -> 1
            in 15..21 -> 2
            in 22..28 -> 3
            else -> 4
        }

        updateActivitiesForDay(index)
    }

    private fun setupDaysRecyclerView() {
        val daysRecyclerView = findViewById<RecyclerView>(R.id.daysRecyclerView)
        daysRecyclerView.isNestedScrollingEnabled = false
        daysRecyclerView.layoutManager = LinearLayoutManager(
            this,
            LinearLayoutManager.HORIZONTAL,
            false
        )

        // Lista dei giorni usando la classe Day da Day.kt
        val days = listOf(
            Day(dayNumber = "01", dayLetter = "L", isSelected = true),
            Day(dayNumber = "02", dayLetter = "M", isSelected = false),
            Day(dayNumber = "03", dayLetter = "M", isSelected = false),
            Day(dayNumber = "04", dayLetter = "G", isSelected = false),
            Day(dayNumber = "05", dayLetter = "V", isSelected = false),
            Day(dayNumber = "06", dayLetter = "S", isSelected = false),
            Day(dayNumber = "07", dayLetter = "D", isSelected = false)
        )

        daysRecyclerView.adapter = DayAdapter(days) { selectedDayIndex ->
            updateActivitiesForDay(selectedDayIndex)
        }
    }

    private fun setupActivitiesRecyclerView() {
        val activitiesRecyclerView = findViewById<RecyclerView>(R.id.activitiesRecyclerView)

        activityAdapter = ActivityAdapter().apply {
            // Eventuali listener possono essere aggiunti qui
        }

        activitiesRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@HomeUser)
            adapter = activityAdapter
            setHasFixedSize(true)
        }

        updateActivitiesForDay(0) // Carica le attività del primo giorno
    }


    // Lista completa di attività per tutti i 7 giorni
    private val activityListForDay = listOf(
        // Lunedi (indice 0)
        listOf(
            Activity("Team Meeting", "Discussione sui nuovi progetti", "10:00 AM"),
            Activity("Call the stylist", "Concordare look evento", "11:00 AM")
        ),
        // Martedi (indice 1)
        listOf(
            Activity("Check mail", "Controlla posta manager", "09:00 AM"),
            Activity("Prepare gym bag", "Prepara tutto per palestra", "05:00 PM")
        ),
        // Mercoledì (indice 2)
        listOf(
            Activity("Client Presentation", "Presentazione nuovo progetto", "02:00 PM")
        ),
        // Giovedì (indice 3)
        listOf(
            Activity("Dentist Appointment", "Controllo annuale", "03:30 PM")
        ),
        // Venerdì (indice 4)
        listOf(
            Activity("Weekly Review", "Revisione obiettivi settimanali", "09:30 AM"),
            Activity("Team Lunch", "Pranzo di squadra", "12:30 PM")
        ),
        // Sabato (indice 5)
        listOf(
            Activity("Gym Session", "Allenamento personale", "10:00 AM")
        ),
        // Domenica (indice 6)
        listOf(
            Activity("Family Day", "Giorno libero con la famiglia", "Tutto il giorno")
        )
    )

    private fun updateActivitiesForDay(dayIndex: Int) {
        if (dayIndex in activityListForDay.indices) {
            activityAdapter.submitList(activityListForDay[dayIndex])
        }
    }
}