package com.project.byyourside

import DayAdapter
import android.app.DatePickerDialog
import android.widget.ImageButton
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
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
        setupActivitiesRecyclerView()
        setupDaysRecyclerView()
        setupCalendar()
    }

    private lateinit var days: List<Day>
    private lateinit var dayAdapter: DayAdapter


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

    private fun setupDaysRecyclerView() {
        val daysRecyclerView = findViewById<RecyclerView>(R.id.daysRecyclerView)
        daysRecyclerView.isNestedScrollingEnabled = false
        daysRecyclerView.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)

        val today = Calendar.getInstance()
        days = generateCurrentWeekDays(today)

        val selectedIndex = days.indexOfFirst { it.isSelected } // oggi sarà selezionato

        dayAdapter = DayAdapter(days) { selectedDayIndex ->
            updateActivitiesForDay(selectedDayIndex)
        }

        daysRecyclerView.adapter = dayAdapter

        // Mostra direttamente le attività di oggi
        if (selectedIndex != -1) {
            updateActivitiesForDay(selectedIndex)
        }
    }

    private fun updateActivitiesForDay(dayIndex: Int) {
        if (dayIndex in activityListForDay.indices) {
            activityAdapter.submitList(activityListForDay[dayIndex])
        } else {
            activityAdapter.submitList(emptyList())
            Toast.makeText(this, "Nessuna attività per la data selezionata", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupCalendar(){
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

        // Genera la nuova settimana
        days = generateCurrentWeekDays(selectedCalendar)

        val daysRecyclerView = findViewById<RecyclerView>(R.id.daysRecyclerView)
        dayAdapter = DayAdapter(days) { selectedDayIndex ->
            updateActivitiesForDay(selectedDayIndex)
        }
        daysRecyclerView.adapter = dayAdapter

        // Cerca l’indice esatto del giorno selezionato
        val selectedDateStr = String.format("%02d/%02d/%04d", day, month, year)
        val selectedIndex = days.indexOfFirst { it.fullDate == selectedDateStr }

        // Se lo trova, lo evidenzia, altrimenti mostra il primo
        if (selectedIndex != -1) {
            dayAdapter.selectDay(selectedIndex)
            updateActivitiesForDay(selectedIndex)
        } else {
            // Fallback sicuro
            dayAdapter.selectDay(0)
            updateActivitiesForDay(0)
        }
    }

    private fun generateCurrentWeekDays(referenceDate: Calendar = Calendar.getInstance()): List<Day> {
        val days = mutableListOf<Day>()

        // Vai al lunedì della settimana
        val calendar = referenceDate.clone() as Calendar
        calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)

        val selectedDay = referenceDate.get(Calendar.DAY_OF_MONTH)
        val selectedMonth = referenceDate.get(Calendar.MONTH)
        val selectedYear = referenceDate.get(Calendar.YEAR)

        for (i in 0 until 7) {
            val dayNumber = String.format("%02d", calendar.get(Calendar.DAY_OF_MONTH))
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

            val fullDate = String.format(
                "%02d/%02d/%04d",
                calendar.get(Calendar.DAY_OF_MONTH),
                calendar.get(Calendar.MONTH) + 1,
                calendar.get(Calendar.YEAR)
            )

            val isSelected = calendar.get(Calendar.DAY_OF_MONTH) == selectedDay &&
                    calendar.get(Calendar.MONTH) == selectedMonth &&
                    calendar.get(Calendar.YEAR) == selectedYear

            days.add(Day(dayNumber, dayLetter, fullDate, isSelected = isSelected))
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }

        return days
    }
}
