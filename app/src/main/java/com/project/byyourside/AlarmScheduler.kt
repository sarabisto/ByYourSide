package com.project.byyourside

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Calendar
import java.util.concurrent.TimeUnit
import android.widget.TextView

class AlarmScheduler : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: AlarmsAdapter
    private lateinit var fabAdd: FloatingActionButton
    private lateinit var buttonBack : ImageButton


    private val db = FirebaseFirestore.getInstance()
    private val currentUser = FirebaseAuth.getInstance().currentUser
    private val alarms = mutableListOf<Alarm>()
    private lateinit var alarmScheduler: ActivityAlarmScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_alarm_scheduler)

        alarmScheduler = ActivityAlarmScheduler(this)
        initViews()
        loadAlarms()
    }

    private fun initViews() {
        recyclerView = findViewById(R.id.recyclerViewAlarms)
        fabAdd = findViewById(R.id.fabAdd)
        buttonBack = findViewById(R.id.buttonBack)

        adapter = AlarmsAdapter(
            alarms,
            onAlarmToggle = { alarm, isEnabled ->
                toggleAlarm(alarm, isEnabled)
            },
            onAlarmEdit = { alarm ->
                editAlarm(alarm)
            },
            onAlarmDelete = { alarm ->
                deleteAlarm(alarm)
            }
        )

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        fabAdd.setOnClickListener {
            val intent = Intent(this, AddEditAlarmActivity::class.java)
            startActivity(intent)
        }

        buttonBack.setOnClickListener {
            finish()
        }

        val debugButton = findViewById<ImageButton>(R.id.debugButton)
        debugButton.setOnClickListener {
            checkAllAlarmsStatus()
            Toast.makeText(this, "Controllo allarmi eseguito - vedi Logcat", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadAlarms() {
        currentUser?.email?.let { userEmail ->
            db.collection("alarms")
                .whereEqualTo("userId", userEmail)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.e("AlarmScheduler", "Errore caricamento allarmi: ${error.message}")
                        Toast.makeText(this, "Errore caricamento allarmi", Toast.LENGTH_SHORT).show()
                        return@addSnapshotListener
                    }

                    // Controlla se ci sono documenti
                    if (snapshots == null || snapshots.isEmpty) {
                        Log.d("AlarmScheduler", "Nessun allarme trovato")
                        alarms.clear()
                    } else {
                        Log.d("AlarmScheduler", "Trovati ${snapshots.size()} allarmi")
                        alarms.clear()
                        snapshots.documents.forEach { document ->
                            val alarm = Alarm(
                                id = document.id,
                                title = document.getString("title") ?: "",
                                body = document.getString("body") ?: "",
                                scheduledDate = document.getString("scheduledDate") ?: "",
                                alarmTime = document.getString("alarmTime") ?: "",
                                isEnabled = document.getBoolean("isEnabled") ?: true,
                                repeatDays = document.get("repeatDays") as? List<Long> ?: emptyList()
                            )
                            alarms.add(alarm)
                        }
                    }

                    adapter.updateAlarms(alarms.toList())
                    updateEmptyState()
                    checkAllAlarmsStatus()
                }
        }
    }

    private fun checkAllAlarmsStatus() {
        alarms.forEach { alarm ->
            val isScheduled = alarmScheduler.isAlarmScheduled(alarm.id)
            Log.d("ALARM_STATUS", "Alarm: ${alarm.title} | DB Enabled: ${alarm.isEnabled} | System Scheduled: $isScheduled")
        }
    }

    private fun updateEmptyState() {
        val textViewEmpty = findViewById<TextView>(R.id.textViewEmpty)
        if (alarms.isEmpty()) {
            textViewEmpty.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
        } else {
            textViewEmpty.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
        }
    }

    private fun toggleAlarm(alarm: Alarm, isEnabled: Boolean) {
        db.collection("alarms").document(alarm.id)
            .update("isEnabled", isEnabled)
            .addOnSuccessListener {
                if (isEnabled) {
                    // Riattiva l'allarme
                    val triggerTime = if (alarm.repeatDays.isNotEmpty()) {
                        calculateNextTriggerTimeForRepeatDays(alarm.alarmTime, alarm.repeatDays)
                    } else {
                        calculateTriggerTime(alarm.scheduledDate, alarm.alarmTime)
                    }
                    alarmScheduler.scheduleActivityNotification(alarm.id, alarm.title, alarm.body, triggerTime)
                } else {
                    // Disattiva l'allarme
                    alarmScheduler.cancelAlarm(alarm.id)
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore nell'aggiornamento", Toast.LENGTH_SHORT).show()
                // Ricarica per ripristinare lo stato corretto
                loadAlarms()
            }
    }

    private fun editAlarm(alarm: Alarm) {
        val intent = Intent(this, AddEditAlarmActivity::class.java)
        intent.putExtra("ALARM_ID", alarm.id)
        startActivity(intent)
    }

    private fun deleteAlarm(alarm: Alarm) {
        AlertDialog.Builder(this)
            .setTitle("Elimina Allarme")
            .setMessage("Sei sicuro di voler eliminare \"${alarm.title}\"?")
            .setPositiveButton("Elimina") { _, _ ->
                // Cancella l'allarme
                alarmScheduler.cancelAlarm(alarm.id)
                db.collection("alarms").document(alarm.id)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Allarme eliminato", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Errore nell'eliminazione", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    private fun calculateTriggerTime(scheduledDate: String, alarmTime: String): Long {
        return try {
            val dateParts = scheduledDate.split("/")
            val timeParts = alarmTime.split(":")

            val day = dateParts[0].toInt()
            val month = dateParts[1].toInt() - 1
            val year = dateParts[2].toInt()
            val hour = timeParts[0].toInt()
            val minute = timeParts[1].toInt()

            val calendar = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            calendar.timeInMillis
        } catch (e: Exception) {
            System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1)
        }
    }

    private fun calculateNextTriggerTimeForRepeatDays(alarmTime: String, repeatDays: List<Long>): Long {
        // Stessa implementazione di sopra
        return try {
            val timeParts = alarmTime.split(":")
            val hour = timeParts[0].toInt()
            val minute = timeParts[1].toInt()

            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (calendar.timeInMillis <= System.currentTimeMillis()) {
                calendar.add(Calendar.DAY_OF_MONTH, 1)
            }

            val calendarDays = repeatDays.map { day ->
                when (day) {
                    1L -> Calendar.MONDAY
                    2L -> Calendar.TUESDAY
                    3L -> Calendar.WEDNESDAY
                    4L -> Calendar.THURSDAY
                    5L -> Calendar.FRIDAY
                    6L -> Calendar.SATURDAY
                    7L -> Calendar.SUNDAY
                    else -> Calendar.MONDAY
                }
            }.sorted()

            var daysToAdd = 0
            var found = false

            for (i in 0..6) {
                val checkCalendar = calendar.clone() as Calendar
                checkCalendar.add(Calendar.DAY_OF_MONTH, i)
                val dayOfWeek = checkCalendar.get(Calendar.DAY_OF_WEEK)

                if (calendarDays.contains(dayOfWeek)) {
                    daysToAdd = i
                    found = true
                    break
                }
            }

            if (found) {
                calendar.add(Calendar.DAY_OF_MONTH, daysToAdd)
                calendar.timeInMillis
            } else {
                calendar.add(Calendar.DAY_OF_MONTH, 1)
                calendar.timeInMillis
            }
        } catch (e: Exception) {
            System.currentTimeMillis() + 24 * 60 * 60 * 1000
        }
    }
}