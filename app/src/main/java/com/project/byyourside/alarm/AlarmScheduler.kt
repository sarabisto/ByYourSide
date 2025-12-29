package com.project.byyourside.alarm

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
import com.project.byyourside.adapter.alarm.AlarmsAdapter
import com.project.byyourside.R
import com.project.byyourside.model.Alarm

/**
 * Activity principale per la gestione della lista degli allarmi.
 *
 * Questa schermata visualizza tutti gli allarmi configurati dall'utente, permettendo di:
 * - Aggiungere nuovi allarmi.
 * - Modificare o eliminare allarmi esistenti.
 * - Attivare/Disattivare rapidamente un allarme tramite Switch.
 *
 * Mantiene la lista sincronizzata in tempo reale con Firestore.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class AlarmScheduler : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: AlarmsAdapter
    private lateinit var fabAdd: FloatingActionButton
    private lateinit var buttonBack : ImageButton


    private val db = FirebaseFirestore.getInstance()
    private val currentUser = FirebaseAuth.getInstance().currentUser
    private val alarms = mutableListOf<Alarm>()
    private lateinit var alarmScheduler: ActivityAlarmScheduler

    /**
     * Inizializza il gestore degli allarmi di sistema e avvia il caricamento dei dati.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_alarm_scheduler)

        alarmScheduler = ActivityAlarmScheduler(this)
        initViews()
        loadAlarms()
    }

    /**
     * Inizializza la UI, configurando il RecyclerView e l'Adapter.
     *
     * Definisce le tre callback principali passate all'Adapter:
     * 1. `onAlarmToggle`: Gestisce il cambio stato dello switch.
     * 2. `onAlarmEdit`: Apre l'activity di modifica.
     * 3. `onAlarmDelete`: Avvia la procedura di cancellazione.
     */
    private fun initViews() {
        recyclerView = findViewById(R.id.recyclerViewAlarms)
        fabAdd = findViewById(R.id.fabAdd)
        buttonBack = findViewById(R.id.buttonBack)

        adapter = AlarmsAdapter(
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

    }

    /**
     * Attiva un listener in tempo reale su Firestore per scaricare gli allarmi dell'utente.
     *
     * La lista viene ordinata per data di creazione decrescente.
     * Ogni volta che il DB cambia, la lista locale viene aggiornata e passata all'adapter via `submitList`.
     * Gestisce anche la visibilità dello stato "Lista Vuota" tramite [updateEmptyState].
     */
    private fun loadAlarms() {
        currentUser?.email?.let { userEmail ->
            db.collection("alarms")
                .whereEqualTo("userId", userEmail)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.e("AlarmScheduler", "Errore caricamento allarmi: ${error.message}")
                        Toast.makeText(this, getString(R.string.err_load_alarms), Toast.LENGTH_SHORT).show()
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
                                repeatDays = (document["repeatDays"] as? List<*>)?.filterIsInstance<Long>() ?: emptyList()                            )
                            alarms.add(alarm)
                        }
                    }

                    adapter.submitList(alarms.toList())
                    updateEmptyState()
                    checkAllAlarmsStatus()
                }
        }
    }

    /**
     * Funzione di utility per il Debug.
     * Itera su tutti gli allarmi caricati e stampa nel Logcat se sono abilitati nel DB
     * e se risultano effettivamente schedulati nell'AlarmManager di Android.
     */
    private fun checkAllAlarmsStatus() {
        alarms.forEach { alarm ->
            val isScheduled = alarmScheduler.isAlarmScheduled(alarm.id)
            Log.d("ALARM_STATUS", "Alarm: ${alarm.title} | DB Enabled: ${alarm.isEnabled} | System Scheduled: $isScheduled")
        }
    }

    /**
     * Gestisce la visibilità del messaggio "Nessun allarme presente".
     * Mostra/nasconde il RecyclerView in base al contenuto della lista.
     */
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

    /**
     * Logica per l'attivazione/disattivazione rapida di un allarme (Switch).
     *
     * 1. Aggiorna lo stato su Firestore (`isEnabled`).
     * 2. In caso di successo DB:
     * - Se `true`: Calcola il prossimo orario di trigger (ricorrente o singolo) e riprogramma l'allarme di sistema.
     * - Se `false`: Disattiva l'allarme dal sistema tramite.
     * 3. In caso di errore DB: Notifica l'utente e ricarica la lista per ripristinare lo switch alla posizione corretta.
     *
     * @param alarm L'oggetto allarme da modificare.
     * @param isEnabled Il nuovo stato desiderato.
     */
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
                Toast.makeText(this, getString(R.string.err_update_alarm), Toast.LENGTH_SHORT).show()
                // Ricarica per ripristinare lo stato corretto
                loadAlarms()
            }
    }

    /**
     * Apre l'activity [AddEditAlarmActivity] passando l'ID dell'allarme per la modifica.
     */
    private fun editAlarm(alarm: Alarm) {
        val intent = Intent(this, AddEditAlarmActivity::class.java)
        intent.putExtra("ALARM_ID", alarm.id)
        startActivity(intent)
    }

    /**
     * Gestisce l'eliminazione di un allarme con richiesta di conferma.
     *
     * Se l'utente conferma:
     * 1. Rimuove immediatamente l'allarme pianificato dal sistema.
     * 2. Cancella il documento da Firestore.
     */
    private fun deleteAlarm(alarm: Alarm) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.delete_alarm_title))
            .setMessage(getString(R.string.delete_alarm_message, alarm.title))
            .setPositiveButton(getString(R.string.delete)) { _, _ ->
                // Cancella l'allarme
                alarmScheduler.cancelAlarm(alarm.id)
                db.collection("alarms").document(alarm.id)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, getString(R.string.alarm_deleted), Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, getString(R.string.err_delete_alarm), Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton(getString(R.string.annulla), null)
            .show()
    }

    /**
     * Calcola il timestamp per un allarme singolo quando viene riattivato dallo switch.
     * Necessario perché `toggleAlarm` non ha accesso diretto ai CalendarPicker ma solo alle stringhe salvate.
     *
     * @return Timestamp in millisecondi o il giorno successivo se il parsing fallisce.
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

    /**
     * Ricalcola la prossima occorrenza per un allarme ripetitivo quando viene riattivato.
     * Cerca il primo giorno valido tra quelli selezionati a partire da oggi.
     *
     * @return Timestamp in millisecondi della prossima occorrenza.
     */
    private fun calculateNextTriggerTimeForRepeatDays(alarmTime: String, repeatDays: List<Any?>): Long {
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
        } catch (_: Exception) {
            System.currentTimeMillis() + 24 * 60 * 60 * 1000
        }
    }
}