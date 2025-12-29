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

/**
 * Activity per la creazione e la modifica degli allarmi .
 *
 * Questa classe gestisce l'intero ciclo di vita di un allarme:
 * 1. **Selezione Attività:** Recupera le attività non completate da Firestore per associarle a un promemoria.
 * 2. **Configurazione UI:** Gestisce DatePicker, TimePicker e la selezione dei giorni di ripetizione.
 * 3. **Persistenza:** Salva i dati dell'allarme su Firestore (`alarms` collection).
 * 4. **Scheduling:** Interagisce con [ActivityAlarmScheduler] per impostare l'effettivo allarme di sistema (AlarmManager).
 *
 * Supporta due modalità:
 * - **Creazione:** Se avviata senza extra, crea un nuovo documento.
 * - **Modifica:** Se avviata con `ALARM_ID`, carica i dati esistenti e aggiorna il documento.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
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
    private val selectedDays = mutableSetOf<Long>()

    private lateinit var buttonSave: Button
    private lateinit var buttonDelete: Button

    private val db = FirebaseFirestore.getInstance()
    private val currentUser = FirebaseAuth.getInstance().currentUser
    private var existingAlarm: Alarm? = null
    private lateinit var alarmScheduler: ActivityAlarmScheduler
    private val activitiesList = mutableListOf<Activity>()
    private var selectedActivity: Activity? = null

    /**
     * Inizializza lo scheduler, le viste, i listener e avvia il caricamento dei dati.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_alarm)

        alarmScheduler = ActivityAlarmScheduler(this)
        initViews()
        setupListeners()
        loadActivities()
        loadExistingAlarm()
    }

    /**
     * Inizializza tutte le view collegandole agli ID del layout XML.
     * Imposta inoltre lo stato iniziale della UI (es. data odierna) e la visibilità
     * del pannello dei giorni in base allo switch "Ripeti".
     */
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

            // La data resta sempre visibile e utilizzabile
            textViewDate.alpha = 1.0f

            // Se disattivo "Ripeti", azzero i giorni selezionati
            if (!isChecked) {
                selectedDays.clear()
                clearDayButtonsSelection()
            }
        }
        layoutDays.visibility = View.GONE
    }

    /**
     * Configura i listener per gli eventi di interazione utente.
     */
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

    /**
     * Scarica da Firestore la lista delle attività assegnate all'utente corrente
     * che non sono ancora state completate.
     */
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

    /**
     * Configura l'adapter per lo Spinner delle attività, aggiungendo un elemento placeholder in testa.
     */
    private fun setupActivitiesSpinner() {
        val activityTitles = mutableListOf(getString(R.string.select_activity))
        activityTitles.addAll(activitiesList.map { it.title })

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, activityTitles)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerActivities.adapter = adapter
    }

    /**
     * Aggiorna automaticamente i campi Titolo e Corpo quando viene selezionata un'attività dallo Spinner.
     */
    private fun updateTitleAndBody() {
        selectedActivity?.let { activity ->
            editTextTitle.setText(activity.title)
            textViewBody.text = getString(R.string.alarm_body_start, activity.title)
        }
    }

    /**
     * Controlla se l'activity è stata aperta in modalità "Modifica" (presenza di `ALARM_ID`).
     * In tal caso, scarica i dettagli dell'allarme e popola la UI.
     */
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

    /**
     * Helper per convertire in sicurezza l'array `repeatDays` da Firestore a `List<Long>`.
     * Gestisce i diversi tipi numerici che Firestore potrebbe ritornare (Int/Long).
     *
     * @param document Il documento Firestore dell'allarme.
     * @return Una lista di Long rappresentanti i giorni, o una lista vuota in caso di errore.
     */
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
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Riempie i campi della UI con i dati dell'allarme esistente caricato dal database.
     * Gestisce anche la selezione automatica dello Spinner e lo stato dei giorni di ripetizione.
     */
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
            } else {
                switchRepeat.isChecked = false
                layoutDays.visibility = View.GONE
            }
            textViewDate.text = alarm.scheduledDate
        }
    }

    /**
     * Inizializza i listener sui bottoni dei giorni della settimana (Lun-Dom).
     * Gestisce l'aggiunta/rimozione del giorno dall'insieme `selectedDays`.
     */
    private fun setupDayButtons() {
        dayButtons.forEachIndexed { index, button ->
            button.setOnClickListener {
                val dayNumber = (index + 1).toLong() // 1=Lunedì, 7=Domenica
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

    /**
     * Aggiorna lo stile visivo (colore sfondo e testo) di un bottone giorno in base al suo stato.
     *
     * @param button Il MaterialButton da aggiornare.
     * @param isSelected `true` per stile selezionato (colore accent), `false` per stile default (bianco).
     */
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

    /**
     * Resetta visivamente tutti i bottoni dei giorni.
     */
    private fun clearDayButtonsSelection() {
        dayButtons.forEach { button ->
            updateDayButtonAppearance(button, false)
        }
    }

    /**
     * Imposta la selezione dei bottoni in base a una lista di giorni salvati.
     *
     * @param days Lista di giorni (1=Lun ... 7=Dom).
     */
    private fun setDayButtonsSelection(days: List<Long>) {
        clearDayButtonsSelection()
        selectedDays.clear()
        selectedDays.addAll(days)

        days.forEach { day ->
            val index = day - 1
            if (index in 0..6) {
                updateDayButtonAppearance(dayButtons[index.toInt()], true)
            }
        }
    }

    /**
     * Mostra il dialog per la selezione della data.
     */
    private fun showDatePicker() {
        val calendar = Calendar.getInstance()
        val datePicker = DatePickerDialog(
            this,
            { _, year, month, day ->
                val selectedDate = getString(R.string.date_format,day, month + 1, year)
                textViewDate.text = selectedDate
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
        datePicker.show()
    }

    /**
     * Mostra il dialog nativo per la selezione dell'orario.
     */
    private fun showTimePicker() {
        val calendar = Calendar.getInstance()
        val timePicker = TimePickerDialog(
            this,
            { _, hour, minute ->
                val selectedTime = getString(R.string.time_format,hour, minute)
                textViewTime.text = selectedTime
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            true
        )
        timePicker.show()
    }

    /**
     * Logica principale per il salvataggio dell'allarme.
     *
     * 1. Valida i dati di input (titolo, attività, data).
     * 2. Prepara l'oggetto mappa per Firestore.
     * 3. Distingue tra Creazione (nuovo doc) e Modifica (update doc).
     * 4. Una volta salvato su DB, calcola il timestamp corretto tramite
     * [calculateNextTriggerTimeForRepeatDays] o [calculateTriggerTime].
     * 5. Invoca [alarmScheduler] per impostare l'allarme di sistema.
     */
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

        val dateText = textViewDate.text?.toString()?.trim().orEmpty()
        if (dateText.isEmpty() || dateText == getString(R.string.date_not_used)) {
            Toast.makeText(this, getString(R.string.err_select_date_required), Toast.LENGTH_SHORT).show()
            return
        }

        val body = getString(R.string.alarm_body_start, title)
        val scheduledDate = textViewDate.text.toString()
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
                .update(alarmData as Map<String, Any?>)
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

    /**
     * Calcola il timestamp della prossima occorrenza per un allarme ripetitivo.
     *
     * Algoritmo:
     * 1. Imposta l'orario richiesto su un oggetto Calendar.
     * 2. Se l'orario è già passato per oggi, sposta il cursore a domani.
     * 3. Controlla i prossimi 7 giorni per trovare il primo giorno che coincide con
     * uno di quelli selezionati dall'utente (`repeatDays`).
     *
     * @param alarmTime Stringa orario "HH:mm".
     * @param repeatDays Lista di giorni (1=Lun ... 7=Dom).
     * @return Il timestamp in millisecondi della prossima notifica.
     */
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

    /**
     * Elimina l'allarme sia dal database Firestore che dallo scheduler di sistema.
     * Chiede conferma all'utente tramite un Alert Dialog prima di procedere.
     */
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

    /**
     * Calcola il timestamp per un allarme singolo (non ripetitivo).
     * Combina la data e l'ora specificate nelle TextView.
     *
     * @param scheduledDate Data nel formato "dd/MM/yyyy".
     * @param alarmTime Ora nel formato "HH:mm".
     * @return Timestamp in millisecondi.
     */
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
        } catch (_: Exception) {
            System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1)
        }
    }
}