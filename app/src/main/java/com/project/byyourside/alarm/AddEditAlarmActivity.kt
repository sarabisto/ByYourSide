package com.project.byyourside.alarm

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.R
import com.project.byyourside.model.Activity
import com.project.byyourside.model.Alarm
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class AddEditAlarmActivity : AppCompatActivity() {

    private lateinit var spinnerActivities: Spinner
    private lateinit var editTextTitle: EditText
    private lateinit var textViewBody: TextView
    private lateinit var textViewDate: TextView
    private lateinit var textViewTime: TextView
    private lateinit var buttonBack: ImageButton
    private lateinit var switchRepeat: SwitchCompat

    // GIORNI DELLA SETTIMANA
    private lateinit var layoutDays: LinearLayout
    private lateinit var buttonMonday: MaterialButton
    private lateinit var buttonTuesday: MaterialButton
    private lateinit var buttonWednesday: MaterialButton
    private lateinit var buttonThursday: MaterialButton
    private lateinit var buttonFriday: MaterialButton
    private lateinit var buttonSaturday: MaterialButton
    private lateinit var buttonSunday: MaterialButton

    private val dayButtons = mutableListOf<MaterialButton>()
    private val selectedDays = mutableSetOf<Long>() // Usa Long

    private lateinit var buttonSave: Button
    private lateinit var buttonDelete: Button

    private val db = FirebaseFirestore.getInstance()
    private val currentUser = FirebaseAuth.getInstance().currentUser
    private var existingAlarm: Alarm? = null
    private lateinit var alarmScheduler: ActivityAlarmScheduler
    private val activitiesList = mutableListOf<Activity>()
    private var selectedActivity: Activity? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_alarm)

        alarmScheduler = ActivityAlarmScheduler(this)
        initViews()
        setupListeners()
        loadActivities()
        loadExistingAlarm()
    }

    private fun initViews() {
        spinnerActivities = findViewById(R.id.spinnerActivities)
        editTextTitle = findViewById(R.id.editTextTitle)
        textViewBody = findViewById(R.id.textViewBody)
        textViewDate = findViewById(R.id.textViewDate)
        textViewTime = findViewById(R.id.textViewTime)
        switchRepeat = findViewById(R.id.switchRepeat)
        buttonSave = findViewById(R.id.buttonSave)
        buttonDelete = findViewById(R.id.buttonDelete)

        layoutDays = findViewById(R.id.layoutDays)
        buttonMonday = findViewById(R.id.buttonMonday)
        buttonTuesday = findViewById(R.id.buttonTuesday)
        buttonWednesday = findViewById(R.id.buttonWednesday)
        buttonThursday = findViewById(R.id.buttonThursday)
        buttonFriday = findViewById(R.id.buttonFriday)
        buttonSaturday = findViewById(R.id.buttonSaturday)
        buttonSunday = findViewById(R.id.buttonSunday)

        buttonBack = findViewById(R.id.buttonBack)

        dayButtons.addAll(listOf(
            buttonMonday, buttonTuesday, buttonWednesday, buttonThursday,
            buttonFriday, buttonSaturday, buttonSunday
        ))

        buttonBack.setOnClickListener {
            finish()
        }

        setupDayButtons()

        // Imposta data e ora di default
        val calendar = Calendar.getInstance()
        textViewDate.text = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(calendar.time)
        textViewTime.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(calendar.time)

        switchRepeat.setOnCheckedChangeListener { _, isChecked ->
            layoutDays.visibility = if (isChecked) View.VISIBLE else View.GONE
            if (isChecked) {
                textViewDate.alpha = 0.5f
                textViewDate.setText(R.string.date_not_used)
            } else {
                textViewDate.alpha = 1.0f
                val calendar = Calendar.getInstance()
                textViewDate.text = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(calendar.time)
            }
            if (!isChecked) {
                selectedDays.clear()
                clearDayButtonsSelection()
            }
        }
        layoutDays.visibility = View.GONE
    }

    private fun setupListeners() {
        spinnerActivities.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position > 0) { // Skip first item (hint)
                    selectedActivity = activitiesList[position - 1]
                    updateTitleAndBody()
                } else {
                    selectedActivity = null
                    editTextTitle.text.clear()
                    textViewBody.text = ""
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                selectedActivity = null
            }
        }

        textViewDate.setOnClickListener {
            showDatePicker()
        }

        textViewTime.setOnClickListener {
            showTimePicker()
        }

        buttonSave.setOnClickListener {
            saveAlarm()
        }

        buttonDelete.setOnClickListener {
            deleteAlarm()
        }
    }

    private fun loadActivities() {
        currentUser?.email?.let { userEmail ->
            db.collection("activities")
                .whereEqualTo("userId", userEmail)
                .whereEqualTo("isCompleted", false)
                .get()
                .addOnSuccessListener { documents ->
                    activitiesList.clear()
                    documents.forEach { document ->
                        val activity = Activity(
                            id = document.id,
                            title = document.getString("title") ?: "",
                            description = document.getString("description") ?: "",
                            scheduledDate = document.getString("scheduledDate"),
                            isCompleted = document.getBoolean("isCompleted") ?: false,
                        )
                        activitiesList.add(activity)
                    }

                    setupActivitiesSpinner()
                }
                .addOnFailureListener {
                    Toast.makeText(this, getString(R.string.err_load_activities), Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun setupActivitiesSpinner() {
        val activityTitles = mutableListOf(getString(R.string.select_activity))
        activityTitles.addAll(activitiesList.map { it.title })

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, activityTitles)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerActivities.adapter = adapter
    }

    private fun updateTitleAndBody() {
        selectedActivity?.let { activity ->
            editTextTitle.setText(activity.title)
            textViewBody.text = getString(R.string.alarm_body_start, activity.title)
        }
    }

    private fun loadExistingAlarm() {
        val alarmId = intent.getStringExtra("ALARM_ID")
        if (alarmId != null) {
            currentUser?.email?.let { userEmail ->
                db.collection("alarms")
                    .document(alarmId)
                    .get()
                    .addOnSuccessListener { document ->
                        if (document.exists()) {
                            existingAlarm = Alarm(
                                id = document.id,
                                userId = document.getString("userId") ?: "",
                                activityId = document.getString("activityId") ?: "",
                                title = document.getString("title") ?: "",
                                body = document.getString("body") ?: "",
                                scheduledDate = document.getString("scheduledDate") ?: "",
                                alarmTime = document.getString("alarmTime") ?: "",
                                isEnabled = document.getBoolean("isEnabled") ?: true,
                                repeatDays = getRepeatDaysFromDocument(document),
                            )

                            populateFields()
                        }
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, getString(R.string.err_load_alarm), Toast.LENGTH_SHORT).show()
                        finish()
                    }
            }
        } else {
            buttonDelete.visibility = View.GONE
        }
    }

    private fun getRepeatDaysFromDocument(document: com.google.firebase.firestore.DocumentSnapshot): List<Long> {
        return try {
            (document.get("repeatDays") as? List<*>)?.mapNotNull { value ->
                when (value) {
                    is Long -> value
                    is Int -> value.toLong()
                    is Number -> value.toLong()
                    else -> null
                }
            } ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun populateFields() {
        existingAlarm?.let { alarm ->
            // Trova l'attività corrispondente
            val activityIndex = activitiesList.indexOfFirst { it.id == alarm.activityId }
            if (activityIndex != -1) {
                spinnerActivities.setSelection(activityIndex + 1)
                selectedActivity = activitiesList[activityIndex]
            }

            editTextTitle.setText(alarm.title)
            textViewBody.text = alarm.body


            if (alarm.repeatDays.isNotEmpty()) {
                switchRepeat.isChecked = true
                setDayButtonsSelection(alarm.repeatDays)
                layoutDays.visibility = View.VISIBLE
                // Non mostrare la data per gli allarmi ripetitivi
                textViewDate.setText(R.string.date_not_used)
            } else {
                // Allarme one-time: mostra la data
                textViewDate.text = alarm.scheduledDate
            }

            textViewTime.text = alarm.alarmTime

        }
    }

    private fun setupDayButtons() {
        dayButtons.forEachIndexed { index, button ->
            button.setOnClickListener {
                val dayNumber = (index + 1).toLong() // 1=Lunedì, 7=Domenica (usa Long)
                if (selectedDays.contains(dayNumber)) {
                    selectedDays.remove(dayNumber)
                    updateDayButtonAppearance(button, false)
                } else {
                    selectedDays.add(dayNumber)
                    updateDayButtonAppearance(button, true)
                }
            }
        }
    }

    private fun updateDayButtonAppearance(button: MaterialButton, isSelected: Boolean) {
        if (isSelected) {
            button.setBackgroundColor(ContextCompat.getColor(this, R.color.lightBrown))
            button.setTextColor(Color.BLACK)
            button.strokeColor = ColorStateList.valueOf(ContextCompat.getColor(this,
                R.color.lightBrown
            ))
        } else {
            button.setBackgroundColor(Color.WHITE)
            button.setTextColor(ContextCompat.getColor(this, R.color.black))
            button.strokeColor = ColorStateList.valueOf(ContextCompat.getColor(this,
                R.color.lightBrown
            ))
        }
    }

    private fun clearDayButtonsSelection() {
        dayButtons.forEach { button ->
            updateDayButtonAppearance(button, false)
        }
    }

    private fun setDayButtonsSelection(days: List<Long>) {
        clearDayButtonsSelection()
        selectedDays.clear()
        selectedDays.addAll(days)

        days.forEach { day ->
            val index = day.toInt() - 1 // Converti Long in Int per l'index
            if (index in 0..6) {
                updateDayButtonAppearance(dayButtons[index], true)
            }
        }
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()
        val datePicker = DatePickerDialog(
            this,
            { _, year, month, day ->
                val selectedDate = String.format("%02d/%02d/%04d", day, month + 1, year)
                textViewDate.text = selectedDate
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
        datePicker.show()
    }

    private fun showTimePicker() {
        val calendar = Calendar.getInstance()
        val timePicker = TimePickerDialog(
            this,
            { _, hour, minute ->
                val selectedTime = String.format("%02d:%02d", hour, minute)
                textViewTime.text = selectedTime
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            true
        )
        timePicker.show()
    }

    private fun saveAlarm() {
        val title = editTextTitle.text.toString().trim()
        if (title.isEmpty()) {
            Toast.makeText(this, getString(R.string.err_enter_title), Toast.LENGTH_SHORT).show()
            return
        }

        if (selectedActivity == null) {
            Toast.makeText(this, getString(R.string.err_select_activity), Toast.LENGTH_SHORT).show()
            return
        }

        val body = getString(R.string.alarm_body_start, title)
        val useSingleDate = selectedDays.isEmpty()
        val scheduledDate = if (useSingleDate) textViewDate.text.toString() else ""

        val alarmData = hashMapOf(
            "userId" to currentUser?.email,
            "activityId" to selectedActivity?.id,
            "title" to title,
            "body" to body,
            "scheduledDate" to scheduledDate,
            "alarmTime" to textViewTime.text.toString(),
            "isEnabled" to true,
            "repeatDays" to selectedDays.toList(),
            "createdAt" to Timestamp.now()
        )

        if (existingAlarm != null) {
            // Aggiorna allarme esistente
            db.collection("alarms").document(existingAlarm!!.id)
                .update(alarmData as Map<String, Any>)
                .addOnSuccessListener {
                    alarmScheduler.cancelAlarm(existingAlarm!!.id)

                    if (selectedDays.isNotEmpty()) {
                        // ALLARME RIPETITIVO - calcola prossima occorrenza
                        val nextTriggerTime = calculateNextTriggerTimeForRepeatDays(
                            textViewTime.text.toString(),
                            selectedDays.toList()
                        )
                        alarmScheduler.scheduleActivityNotification(
                            existingAlarm!!.id,
                            alarmData["title"] as String,
                            alarmData["body"] as String,
                            nextTriggerTime
                        )
                        Log.d("ALARM_DEBUG", "🔁 Allarme ripetitivo schedulato per: ${Date(nextTriggerTime)}")
                    } else {
                        // ALLARME SINGOLO
                        val triggerTime = calculateTriggerTime(
                            alarmData["scheduledDate"] as String,
                            alarmData["alarmTime"] as String
                        )
                        alarmScheduler.scheduleActivityNotification(
                            existingAlarm!!.id,
                            alarmData["title"] as String,
                            alarmData["body"] as String,
                            triggerTime
                        )
                    }
                    Toast.makeText(this, getString(R.string.alarm_updated), Toast.LENGTH_SHORT).show()
                    setResult(RESULT_OK)
                    finish()
                }
                .addOnFailureListener {
                    Toast.makeText(this, getString(R.string.err_update_alarm), Toast.LENGTH_SHORT).show()
                }
        } else {
            // Crea nuovo allarme
            db.collection("alarms")
                .add(alarmData)
                .addOnSuccessListener { documentReference ->
                    if (selectedDays.isNotEmpty()) {
                        // ALLARME RIPETITIVO - calcola prossima occorrenza
                        val nextTriggerTime = calculateNextTriggerTimeForRepeatDays(
                            textViewTime.text.toString(),
                            selectedDays.toList()
                        )
                        alarmScheduler.scheduleActivityNotification(
                            documentReference.id,
                            alarmData["title"] as String,
                            alarmData["body"] as String,
                            nextTriggerTime
                        )
                        Log.d("ALARM_DEBUG", "Nuovo allarme ripetitivo schedulato per: ${Date(nextTriggerTime)}")
                    } else {
                        // ALLARME SINGOLO
                        val triggerTime = calculateTriggerTime(
                            alarmData["scheduledDate"] as String,
                            alarmData["alarmTime"] as String
                        )
                        alarmScheduler.scheduleActivityNotification(
                            documentReference.id,
                            alarmData["title"] as String,
                            alarmData["body"] as String,
                            triggerTime
                        )
                    }
                    Toast.makeText(this, getString(R.string.alarm_created), Toast.LENGTH_SHORT).show()
                    setResult(RESULT_OK)
                    finish()                }

                .addOnFailureListener {
                    Toast.makeText(this, getString(R.string.err_create_alarm), Toast.LENGTH_SHORT).show()                }
        }
    }

    private fun calculateNextTriggerTimeForRepeatDays(alarmTime: String, repeatDays: List<Long>): Long {
        return try {
            val timeParts = alarmTime.split(":")
            val hour = timeParts[0].toInt()
            val minute = timeParts[1].toInt()

            val calendar = Calendar.getInstance().apply {
                // Imposta l'orario scelto dall'utente
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            // Se l'orario di oggi è già passato, vai a domani
            if (calendar.timeInMillis <= System.currentTimeMillis()) {
                calendar.add(Calendar.DAY_OF_MONTH, 1)
            }

            // Converti i giorni della settimana (1=Lun, 7=Dom) a Calendar (1=Dom, 7=Sab)
            val calendarDays = repeatDays.map { day ->
                when (day) {
                    1L -> Calendar.MONDAY    // Lun
                    2L -> Calendar.TUESDAY   // Mar
                    3L -> Calendar.WEDNESDAY // Mer
                    4L -> Calendar.THURSDAY  // Gio
                    5L -> Calendar.FRIDAY    // Ven
                    6L -> Calendar.SATURDAY  // Sab
                    7L -> Calendar.SUNDAY    // Dom
                    else -> Calendar.MONDAY
                }
            }.sorted()

            // Trova il prossimo giorno valido
            var daysToAdd = 0
            var found = false

            for (i in 0..6) { // Cerca nei prossimi 7 giorni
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
                Log.d("ALARM_DEBUG", "⏰ Prossimo trigger: ${Date(calendar.timeInMillis)}")
                calendar.timeInMillis
            } else {
                // Fallback: domani stesso orario
                calendar.add(Calendar.DAY_OF_MONTH, 1)
                calendar.timeInMillis
            }
        } catch (e: Exception) {
            Log.e("ALARM_DEBUG", "Errore nel calcolo trigger ripetitivo: ${e.message}")
            System.currentTimeMillis() + 24 * 60 * 60 * 1000 // Domani
        }
    }

    private fun deleteAlarm() {
        existingAlarm?.let { alarm ->
            AlertDialog.Builder(this)
                .setTitle(R.string.delete_alarm_title)
                .setMessage(getString(R.string.delete_alarm_message, alarm.title))
                .setPositiveButton(R.string.delete) { _, _ ->
                    // Cancella l'allarme dal sistema di notifiche
                    alarmScheduler.cancelAlarm(alarm.id)

                    // Cancella dal database
                    db.collection("alarms").document(alarm.id)
                        .delete()
                        .addOnSuccessListener {
                            Toast.makeText(this, getString(R.string.alarm_deleted), Toast.LENGTH_SHORT).show()
                            finish()
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, getString(R.string.err_delete_alarm), Toast.LENGTH_SHORT).show()
                        }
                }
                .setNegativeButton(R.string.annulla, null)
                .show()
        }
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
}