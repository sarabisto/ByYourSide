package com.project.byyourside.ui.home

import android.app.DatePickerDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.project.byyourside.R
import com.project.byyourside.adapter.activity.ActivityAdapter
import com.project.byyourside.model.Activity
import com.project.byyourside.model.Day
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.Int

class HomeUser : BaseHomeActivity() {

    private lateinit var activityAdapter: ActivityAdapter

    private lateinit var dayButtons: List<MaterialButton>
    private lateinit var currentWeekDays: List<Day>
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val currentUserEmail get() = auth.currentUser?.email ?: ""
    private var activityListener: ListenerRegistration? = null

    override fun getLayoutResource(): Int = R.layout.activity_home_user

    override fun setupSpecificViews() {
        setupActivitiesRecyclerView()

        // Inizializza i riferimenti ai bottoni
        initDayButtons()

        // Carica la settimana corrente
        setupWeekView(Calendar.getInstance())

        setupCalendar()
        showSetAlarmsMenuItem(true)

        // Apertura schermata "Completate"
        findViewById<View>(R.id.btnOpenCompleted).setOnClickListener {
            val intent = Intent(this, UserStatusActivitiesActivity::class.java)
            intent.putExtra("email", currentUserEmail)
            intent.putExtra("status", "completed")
            intent.putExtra("isUser", true)
            startActivity(intent)
        }

        // Apertura schermata "Arretrate"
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
        activityAdapter = ActivityAdapter(isUser = true)

        activitiesRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@HomeUser)
            adapter = activityAdapter
            setHasFixedSize(false)
            isNestedScrollingEnabled = false
        }
    }

    private fun initDayButtons() {
        // Creiamo una lista ordinata da Lunedì a Domenica
        dayButtons = listOf(
            findViewById(R.id.buttonMonday),
            findViewById(R.id.buttonTuesday),
            findViewById(R.id.buttonWednesday),
            findViewById(R.id.buttonThursday),
            findViewById(R.id.buttonFriday),
            findViewById(R.id.buttonSaturday),
            findViewById(R.id.buttonSunday)
        )
    }

    private fun setupWeekView(referenceDate: Calendar) {
        // Genera i dati della settimana
        currentWeekDays = generateCurrentWeekDays(referenceDate)

        // Ciclo su i 7 giorni
        for (i in dayButtons.indices) {
            val button = dayButtons[i]
            val dayData = currentWeekDays[i]

            // Aggiorna il testo del bottone (es. "L\n12")
            // Nota: dayData.dayLetter è "L", dayData.dayNumber è "12"
            button.text = getString(R.string.day_format,dayData.dayLetter,dayData.dayNumber )

            // Imposta il click listener
            button.setOnClickListener {
                selectDay(i)
            }
        }

        // Trova quale giorno è selezionato e aggiorna la grafica
        val selectedIndex = currentWeekDays.indexOfFirst { it.isSelected }
        if (selectedIndex != -1) {
            selectDay(selectedIndex)
        } else {
            // Fallback al primo giorno se nulla è selezionato
            selectDay(0)
        }
    }

    private fun selectDay(index: Int) {
        // 1. Aggiorna la UI dei bottoni
        for (i in dayButtons.indices) {
            val button = dayButtons[i]
            val isSelected = (i == index)

            if (isSelected) {
                // Stile SELEZIONATO (Sfondo scuro, testo bianco)
                button.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.lightBrown)) // Assicurati di avere questo colore o usa Color.BLACK
                button.setTextColor(Color.BLACK)
                button.isClickable = false
            } else {
                button.backgroundTintList = ColorStateList.valueOf(Color.WHITE)
                button.setTextColor(Color.BLACK) // O il tuo darkBrown
                button.isClickable = true
            }
        }

        // 2. Aggiorna le attività
        val selectedDate = currentWeekDays[index].fullDate
        updateActivitiesForDay(selectedDate)
    }

    private fun updateActivitiesForDay(schedulateDate: String) {
        activityListener?.remove()
        activityListener = db.collection("activities")
            .whereEqualTo("scheduledDate", schedulateDate)
            .whereEqualTo("userId", FirebaseAuth.getInstance().currentUser?.email)
            .addSnapshotListener { snapshot, error ->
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
                        endTime = doc.getTimestamp("endTime"),
                        scheduledDate = doc.getString("scheduledDate"),
                        imageUrl = doc.getString("imageUrl"),
                        isCompleted = doc.getBoolean("isCompleted") ?: false,
                        caregiverComment = doc.getString("caregiverComment"),
                        caregiverCommentImageUrl = doc.getString("caregiverCommentImageUrl"),
                        caregiverRating = doc.getLong("caregiverRating")?.toInt(),
                        caregiverActivityComment = doc.getString("caregiverActivityComment")
                    )
                }?.sortedBy { it.startTime } ?: emptyList()
                activityAdapter.updateData(activities)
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
        // Ricostruisce la vista della settimana centrata sulla data selezionata
        setupWeekView(selectedCalendar)
    }

    private fun generateCurrentWeekDays(referenceDate: Calendar = Calendar.getInstance()): List<Day> {
        val days = mutableListOf<Day>()
        val calendar = referenceDate.clone() as Calendar

        // Imposta l'inizio della settimana a Lunedì
        calendar.firstDayOfWeek = Calendar.MONDAY
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)

        // Calcola l'offset per tornare al lunedì della settimana corrente
        // Nota: Calendar.MONDAY è 2. Se oggi è Martedì (3), offset = 1.
        val offset = (dayOfWeek + 7 - Calendar.MONDAY) % 7
        calendar.add(Calendar.DAY_OF_MONTH, -offset)

        // Salviamo i dati della data di riferimento per capire quale selezionare
        val refDay = referenceDate.get(Calendar.DAY_OF_MONTH)
        val refMonth = referenceDate.get(Calendar.MONTH)
        val refYear = referenceDate.get(Calendar.YEAR)

        repeat(7) {
            // Ottieni solo il numero del giorno (es. "12")
            val dayNumber = calendar.get(Calendar.DAY_OF_MONTH).toString()

            val dayLetter = when (calendar.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> getString(R.string.monday_1)
                Calendar.TUESDAY -> getString(R.string.tuesday_2)
                Calendar.WEDNESDAY -> getString(R.string.wednesday_3)
                Calendar.THURSDAY -> getString(R.string.thursday_4)
                Calendar.FRIDAY -> getString(R.string.friday_5)
                Calendar.SATURDAY -> getString(R.string.saturday_6)
                Calendar.SUNDAY -> getString(R.string.sunday_7)
                else -> ""
            }

            val fullDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(calendar.time)

            val isSelected = calendar.get(Calendar.DAY_OF_MONTH) == refDay &&
                    calendar.get(Calendar.MONTH) == refMonth &&
                    calendar.get(Calendar.YEAR) == refYear

            days.add(Day(dayNumber, dayLetter, fullDate, isSelected))
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }

        return days
    }

    override fun onDestroy() {
        super.onDestroy()
        activityListener?.remove()
    }
}