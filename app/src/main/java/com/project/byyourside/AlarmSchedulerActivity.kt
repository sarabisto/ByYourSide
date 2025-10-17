package com.project.byyourside


import android.app.TimePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import java.util.concurrent.TimeUnit

class AlarmSchedulerActivity: AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: PendingAlarmsAdapter
    private lateinit var buttonScheduleAll: Button
    private lateinit var buttonSkip: Button

    private lateinit var buttonClose: Button

    private val db = FirebaseFirestore.getInstance()
    private val currentUser = FirebaseAuth.getInstance().currentUser
    private val pendingActivities = mutableListOf<Activity>()
    private lateinit var  alarmScheduler: ActivityAlarmScheduler

    private var isManualMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_alarm_scheduler)

        isManualMode = intent.getBooleanExtra("MANUAL_MODE", false)

        alarmScheduler = ActivityAlarmScheduler(this)

        initViews()
        loadPendingActivities()
        setupListeners()
    }



    private fun initViews() {
        recyclerView = findViewById(R.id.recyclerViewPendingAlarms)
        buttonScheduleAll = findViewById(R.id.buttonScheduleAll)
        buttonSkip = findViewById(R.id.buttonSkip)
        buttonClose = findViewById(R.id.buttonClose)

        if (isManualMode) {
            buttonSkip.visibility = View.GONE
            buttonClose.visibility = View.VISIBLE
        }

        adapter = PendingAlarmsAdapter { activity, time ->
            showTimePickerForActivity(activity, time)
        }
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
    }

    private fun loadPendingActivities() {
        currentUser?.email?.let { userEmail ->
            val query = if (isManualMode) {
                db.collection("activities")
                    .whereEqualTo("userId", userEmail)
                    .whereEqualTo("isCompleted", false)
                    .whereIn("alarmPending", listOf(true, false))
            }else{
                db.collection("activities")
                    .whereEqualTo("userId", userEmail)
                    .whereEqualTo("alarmPending", true)
                    .whereEqualTo("isCompleted", false)
            }
                query.get()
                .addOnSuccessListener { documents ->
                    pendingActivities.clear()

                    val filteredActivities = if (isManualMode) {
                        documents.filter { doc ->
                            val alarmPending = doc.getBoolean("alarmPending") ?: true
                            val alarmSkipped = doc.getBoolean("alarmSkipped") ?: false
                            // In modalità manuale mostra: attività pendenti OPPURE saltate
                            alarmPending || alarmSkipped
                        }
                    } else {
                        documents.toList()
                    }

                    filteredActivities.forEach { doc ->
                        val activity = Activity(
                            id = doc.id,
                            title = doc.getString("title") ?: "",
                            description = doc.getString("description") ?: "",
                            scheduledDate = doc.getString("scheduledDate"),
                            alarmTime = doc.getString("alarmTime") ?: "09:00",
                            isCompleted = doc.getBoolean("isCompleted") ?: false,
                            alarmPending = doc.getBoolean("alarmPending") ?: true,
                            alarmSkipped = doc.getBoolean("alarmSkipped") ?: false
                        )
                        pendingActivities.add(activity)
                    }

                    adapter.submitList(pendingActivities.toList())

                    if (pendingActivities.isEmpty() && !isManualMode) {
                        finish()
                    } else if (pendingActivities.isEmpty()) {
                        Toast.makeText(this, "Nessuna attività da gestire", Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Errore caricamento attività", Toast.LENGTH_SHORT).show()
                    Log.e("AlarmScheduler", "Errore: ${e.message}")
                }
        }
    }

    private fun setupListeners() {
        buttonScheduleAll.setOnClickListener {
            scheduleAllAlarmsWithDefaultTime()
        }

        buttonSkip.setOnClickListener {
            if (isManualMode) {
                finish()
            } else {
                markAllAsSkipped()
            }
        }

        buttonClose.setOnClickListener {
            finish()
        }
    }

    private fun showTimePickerForActivity(activity: Activity, currentTime: String) {
        val timeParts = currentTime.split(":")
        val currentHour = timeParts[0].toInt()
        val currentMinute = timeParts[1].toInt()

        val timePicker = TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                val newTime = String.format("%02d:%02d", hourOfDay, minute)
                scheduleSingleAlarm(activity, newTime)
            },
            currentHour,
            currentMinute,
            true
        )

        timePicker.setTitle("Imposta orario per: ${activity.title}")
        timePicker.show()
    }

    private fun scheduleSingleAlarm(activity: Activity, alarmTime: String) {
        val triggerTime = calculateTriggerTime(activity.scheduledDate, alarmTime)

        if (triggerTime > System.currentTimeMillis()) {
            alarmScheduler.scheduleActivityNotification(activity.id, activity.title, triggerTime)

            val updates = mapOf(
                "alarmPending" to false,
                "alarmScheduled" to true,
                "alarmTime" to alarmTime,
                "alarmSkipped" to false
            )

            db.collection("activities").document(activity.id)
                .update(updates)
                .addOnSuccessListener {
                    Toast.makeText(this, "Allarme schedulato per ${activity.title}", Toast.LENGTH_SHORT).show()
                    pendingActivities.removeAll { it.id == activity.id }
                    adapter.submitList(pendingActivities.toList())

                    if (pendingActivities.isEmpty()) {
                        finish()
                    }
                }
        } else {
            Toast.makeText(this, "L'orario selezionato è già passato", Toast.LENGTH_SHORT).show()
        }
    }

    private fun scheduleAllAlarmsWithDefaultTime() {

        if(pendingActivities.isEmpty()){
            return
        }

        pendingActivities.forEach { activity ->
            val triggerTime = calculateTriggerTime(activity.scheduledDate, activity.alarmTime)

            if (triggerTime > System.currentTimeMillis()) {
                alarmScheduler.scheduleActivityNotification(activity.id, activity.title, triggerTime)
            }
        }

        // Aggiorna tutti i documenti in batch
        val batch = db.batch()
        pendingActivities.forEach { activity ->
            val docRef = db.collection("activities").document(activity.id)
            batch.update(docRef,
                "alarmPending", false,
                "alarmScheduled", true,
                "alarmSkipped", false
            )
        }

        batch.commit()
            .addOnSuccessListener {
                Toast.makeText(this, "Tutti gli allarmi schedulati", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Errore nell'aggiornamento", Toast.LENGTH_SHORT).show()
            }
    }

    private fun markAllAsSkipped() {
        val batch = db.batch()
        pendingActivities.forEach { activity ->
            val docRef = db.collection("activities").document(activity.id)
            batch.update(docRef,
                "alarmPending", false,
                "alarmSkipped", true
            )
        }

        batch.commit()
            .addOnSuccessListener {
                Toast.makeText(this, "Schedulazione saltata", Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    private fun calculateTriggerTime(scheduledDate: String?, alarmTime: String): Long {
        return try {
            if (scheduledDate != null) {
                parseDateTimeToMillis(scheduledDate, alarmTime)
            } else {
                parseTimeToMillis(alarmTime)
            }
        } catch (e: Exception) {
            Log.e("AlarmScheduler", "Errore nel calcolo del trigger time: ${e.message}")
            System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(5) // Fallback: 5 minuti da ora
        }
    }

    private fun parseDateTimeToMillis(dateString: String, timeString: String): Long {
        return try {
            val dateParts = dateString.split("/")
            val timeParts = timeString.split(":")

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

    private fun parseTimeToMillis(timeString: String): Long {
        return try {
            val timeParts = timeString.split(":")
            val hour = timeParts[0].toInt()
            val minute = timeParts[1].toInt()

            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (calendar.timeInMillis <= System.currentTimeMillis()) {
                calendar.add(Calendar.DAY_OF_YEAR, 1)
            }

            calendar.timeInMillis
        } catch (e: Exception) {
            System.currentTimeMillis() + TimeUnit.HOURS.toMillis(1)
        }
    }

}