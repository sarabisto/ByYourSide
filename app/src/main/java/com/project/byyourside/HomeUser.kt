
package com.project.byyourside

import android.os.Bundle
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import tuo.pacchetto.ActivityAdapter
import tuo.pacchetto.DayAdapter
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.*

class HomeUser : AppCompatActivity() {

    private lateinit var rvDays: RecyclerView
    private lateinit var rvActivities: RecyclerView
    private lateinit var dayAdapter: DayAdapter
    private lateinit var activityAdapter: ActivityAdapter

    private val activitiesByDate: MutableMap<LocalDate, List<String>> = mutableMapOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home_user)

        rvDays = findViewById(R.id.rvDays)
        rvActivities = findViewById(R.id.rvActivities)

        val tvGreeting: TextView = findViewById(R.id.tvGreeting)
        val userName = "Marco"
        val greeting = when (LocalTime.now().hour) {
            in 5..11 -> "Buongiorno"
            in 12..17 -> "Buon pomeriggio"
            else -> "Buonasera"
        }
        tvGreeting.text = "$greeting, $userName 👋"

        setupDays()
        setupBottomBar()
    }

    private fun setupDays() {
        val days = List(7) { LocalDate.now().plusDays(it.toLong()) }
        days.forEach {
            activitiesByDate[it] = listOf(
                "Team Meeting", "Call the stylist", "Check mail"
            )
        }

        rvDays.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        dayAdapter = DayAdapter(days, 0) { selectedDate ->
            updateActivitiesForDay(selectedDate)
        }
        rvDays.adapter = dayAdapter

        updateActivitiesForDay(LocalDate.now())
    }

    private fun updateActivitiesForDay(date: LocalDate) {
        val activities = activitiesByDate[date] ?: listOf("Nessuna attività prevista")
        rvActivities.layoutManager = LinearLayoutManager(this)
        activityAdapter = ActivityAdapter(activities)
        rvActivities.adapter = activityAdapter
    }

    private fun setupBottomBar() {
        findViewById<ImageButton>(R.id.btnChat).setOnClickListener {
            Toast.makeText(this, "Apri chat", Toast.LENGTH_SHORT).show()
        }
        findViewById<ImageButton>(R.id.btnNotifications).setOnClickListener {
            Toast.makeText(this, "Apri notifiche", Toast.LENGTH_SHORT).show()
        }
        findViewById<ImageButton>(R.id.btnRewards).setOnClickListener {
            Toast.makeText(this, "Apri premi", Toast.LENGTH_SHORT).show()
        }
    }
}
