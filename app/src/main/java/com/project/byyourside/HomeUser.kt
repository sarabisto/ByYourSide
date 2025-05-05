package com.project.byyourside

import DayAdapter
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth

class HomeUser : AppCompatActivity() {

    // Modello dati per le attività (mantenuto qui poiché specifico di questa schermata)
    data class Activity(
        val title: String,
        val description: String,
        val time: String
    )

    private lateinit var activityAdapter: ActivityAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home_user)

        val greetingText = findViewById<TextView>(R.id.greetingText)
        val user = FirebaseAuth.getInstance().currentUser
        val email = user?.email

        if (email != null) {
            val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
            db.collection("users")
                .whereEqualTo("email", email)
                .get()
                .addOnSuccessListener { result ->
                    if (!result.isEmpty) {
                        val document = result.documents[0]
                        val name = document.getString("name")?.replaceFirstChar { it.uppercaseChar() } ?: "Utente"
                        greetingText.text = "Ciao, $name!"
                    } else {
                        greetingText.text = "Ciao, Utente!"
                    }
                }
                .addOnFailureListener {
                    greetingText.text = "Ciao, Utente!"
                }
        }

        setupDaysRecyclerView()
        setupActivitiesRecyclerView()
    }

    private fun setupDaysRecyclerView() {
        val daysRecyclerView = findViewById<RecyclerView>(R.id.daysRecyclerView)

        daysRecyclerView.layoutManager = LinearLayoutManager(
            this,
            LinearLayoutManager.HORIZONTAL,
            false
        ).apply {
            // Configurazione aggiuntiva se necessaria
        }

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

        val dayAdapter = DayAdapter(days) { selectedDayIndex ->
            updateActivitiesForDay(selectedDayIndex)
        }
        daysRecyclerView.adapter = dayAdapter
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