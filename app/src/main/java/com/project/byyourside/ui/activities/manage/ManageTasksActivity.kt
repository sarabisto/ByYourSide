package com.project.byyourside.ui.activities.manage

import android.app.AlertDialog
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.alarm.ActivityAlarmScheduler
import com.project.byyourside.R
import com.project.byyourside.model.SubActivity
import com.project.byyourside.databinding.ActivityManageTasksBinding
import com.project.byyourside.model.Activity
import com.project.byyourside.adapter.activity.ManageTasksAdapter

/**
 * Activity di gestione task (solo Caregiver) per un utente specifico.
 *
 * Obiettivo:
 * - Visualizzare tutte le attività NON completate dell’utente selezionato.
 * - Mostrare per ogni attività le relative sotto-attività.
 * - Consentire al caregiver di:
 *   - Modificare il titolo di un’attività.
 *   - Eliminare un’attività (con cancellazione a cascata delle subtasks + allarmi collegati).
 *   - Modificare la descrizione di una subtask.
 *   - Eliminare una subtask (con eventuale auto-cancellazione dell’attività se non restano subtasks).
 *
 * Firestore (collections usate):
 * - `activities`: attività assegnate all’utente (filtrate per `userId` e `isCompleted=false`)
 * - `subtasks`: sotto-attività associate alle attività (campo `activityId`)
 * - `notifications`: notifiche inviate all’utente quando il caregiver modifica/elimina
 * - `alarms`: eventuali allarmi associati a un’attività (cancellati quando l’attività viene rimossa)
 *
 * Extra Intent:
 * - "targetEmail": email dell’utente di cui gestire le attività
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class ManageTasksActivity : AppCompatActivity() {

    private lateinit var b: ActivityManageTasksBinding
    private val db by lazy { FirebaseFirestore.getInstance() }

    private lateinit var adapter: ManageTasksAdapter
    private var targetEmail = ""

    /**
     * Inizializza:
     * - viewBinding
     * - extra `targetEmail`
     * - adapter con callback (edit/delete activity, edit/delete subtask)
     * - RecyclerView
     * - primo caricamento dati
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityManageTasksBinding.inflate(layoutInflater)
        setContentView(b.root)

        targetEmail = intent.getStringExtra("targetEmail") ?: ""

        b.btnBack.setOnClickListener { finish() }
        b.tvTitle.text = getString(R.string.manage_tasks)


        adapter = ManageTasksAdapter(
            onEditActivity = { act ->
                val view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_text, null)
                val et = view.findViewById<EditText>(R.id.etValue)
                et.setText(act.title)
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.edit_activity_dialog_title))
                    .setView(view)
                    .setPositiveButton(R.string.save) { _, _ ->
                        val newTitle = et.text.toString().trim()
                        db.collection("activities").document(act.id)
                            .update(mapOf("title" to newTitle))
                            .addOnSuccessListener {
                                val payload: HashMap<String, Any> = hashMapOf(
                                    "type" to "activity_updated",
                                    "activityId" to act.id,
                                    "new" to newTitle,
                                    "read" to false,
                                    "timestamp" to Timestamp.now()
                                )
                                notifyUserForActivity(payload, act.id)
                                loadData()
                            }
                            .addOnFailureListener { e ->
                                toast(getString(R.string.err_generic, e.message ?: ""))
                            }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            },
            onDeleteActivity = { act ->
                AlertDialog.Builder(this)
                    .setTitle(R.string.delete_activity_title)
                    .setMessage(R.string.delete_activity_message)
                    .setPositiveButton(R.string.delete) { _, _ ->
                        cascadeDeleteActivity(act.id, act.title)
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            },
            onEditSubtask = { sub ->
                val view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_text, null)
                val et = view.findViewById<EditText>(R.id.etValue)
                et.setText(sub.title)
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.edit_subtask_dialog_title))
                    .setView(view)
                    .setPositiveButton(R.string.save) { _, _ ->
                        val newDesc = et.text.toString().trim()
                        val actId = sub.activityIdRef ?: return@setPositiveButton
                        db.collection("subtasks").document(sub.id)
                            .update(mapOf("description" to newDesc))
                            .addOnSuccessListener {
                                val payload: HashMap<String, Any> = hashMapOf(
                                    "type" to "subtask_updated",
                                    "activityId" to actId,
                                    "new" to newDesc,
                                    "read" to false,
                                    "timestamp" to Timestamp.now()
                                )
                                notifyUserForActivity(payload,actId)
                                loadData()
                            }
                            .addOnFailureListener { e ->
                                toast(getString(R.string.err_generic, e.message ?: ""))
                            }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            },
            onDeleteSubtask = { sub ->
                AlertDialog.Builder(this)
                    .setTitle(R.string.delete_subtask_title)
                    .setPositiveButton(R.string.delete) { _, _ ->
                        val actId = sub.activityIdRef ?: return@setPositiveButton
                        db.collection("subtasks").document(sub.id)
                            .delete()
                            .addOnSuccessListener {
                                val payload: HashMap<String, Any> = hashMapOf(
                                    "type" to "subtask_deleted",
                                    "activityId" to actId,
                                    "subtaskId" to sub.id,
                                    "subtask_titolo" to sub.title,
                                    "read" to false,
                                    "timestamp" to Timestamp.now()
                                )
                                notifyUserForActivity(payload, actId)

                                // se era l'ultima subtask, cancella automaticamente anche l'attività
                                autoDeleteActivityIfNoSubtasks(actId)
                            }
                            .addOnFailureListener { e ->
                                toast(getString(R.string.err_generic, e.message ?: ""))
                            }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            },
        )

        b.recycler.layoutManager = LinearLayoutManager(this)
        b.recycler.adapter = adapter

        loadData()
    }

    /**
     * Aggiunge una notifica su Firestore (collection `notifications`) per l’utente associato all’attività.
     *
     * Legge prima l’attività per ricavare `userId`, poi inserisce `userId` nel payload e salva.
     *
     * @param payload mappa base con dati notifica (type, activityId, ecc.)
     * @param activityId id attività da cui ricavare il destinatario
     */
    private fun notifyUserForActivity(payload: HashMap<String,Any>, activityId: String) {
        FirebaseFirestore.getInstance().collection("activities").document(activityId)
            .get()
            .addOnSuccessListener { act ->
                val userId = act.getString("userId") ?: return@addOnSuccessListener
                payload.put("userId",userId)
                FirebaseFirestore.getInstance().collection("notifications")
                    .add(payload)
            }
    }

    /**
     * Ricarica sempre la lista quando si torna sulla schermata.
     */
    override fun onResume() {
        super.onResume()
        loadData()
    }

    /**
     * Carica le attività non completate dell’utente target e le relative subtasks.
     *
     * 1) Query `activities`:
     *    - userId == targetEmail
     *    - isCompleted == false
     * 2) Recupero subtasks con `whereIn(activityId, ids)` in blocchi da 10.
     * 3) Costruisce una lista di [ActivityWithSubs] e la passa all’adapter.
     */
    private fun loadData() {
        b.progress.visibility = View.VISIBLE
        b.tvEmptyManage.visibility = View.GONE
        b.recycler.visibility = View.VISIBLE
        db.collection("activities")
            .whereEqualTo("userId", targetEmail)
            .whereEqualTo("isCompleted", false)
            .get()
            .addOnSuccessListener { acts ->
                val activities = acts.documents.map { d ->
                    Activity(
                        id = d.id,
                        title = d.getString("title") ?: "",
                        description = d.getString("description") ?: "",
                        imageUrl = d.getString("imageUrl"),
                        isCompleted = d.getBoolean("isCompleted") ?: false,
                        startTime = (d.get("startTime") ?: "") as String?,
                        endTime   = d.get("endTime")   as? Timestamp,
                        durationMs = d.getLong("durationMs"),
                        caregiverComment = d.getString("caregiverComment"),
                        caregiverCommentImageUrl = d.getString("caregiverCommentImageUrl"),
                        scheduledDate = d.getString("scheduledDate")
                    )
                }

                if (activities.isEmpty()) {
                    adapter.submitList(emptyList())
                    b.recycler.visibility = View.GONE
                    b.tvEmptyManage.visibility = View.VISIBLE
                    b.progress.visibility = View.GONE
                    return@addOnSuccessListener
                }

                // prende tutte le subtasks delle attività trovate (a blocchi da 10 id)
                val ids = activities.map { it.id }
                val chunks = ids.chunked(10)
                val allSubtasks = mutableListOf<SubActivity>()

                fun fetchChunk(i: Int) {
                    if (i >= chunks.size) {
                        val grouped = activities.map { act ->
                            ActivityWithSubs(
                                activity = act,
                                subtasks = allSubtasks.filter { it.activityIdRef == act.id }
                            )
                        }
                        adapter.submitList(grouped)
                        b.tvEmptyManage.visibility = View.GONE
                        b.recycler.visibility = View.VISIBLE
                        b.progress.visibility = View.GONE
                        return
                    }
                    db.collection("subtasks").whereIn("activityId", chunks[i]).get()
                        .addOnSuccessListener { st ->
                            st.documents.forEach { d ->
                                allSubtasks += SubActivity(
                                    id = d.id,
                                    title = d.getString("description") ?: "",
                                    isCompleted = d.getBoolean("isCompleted") ?: false,
                                    imageUrl = d.getString("imageUrl"),
                                    requireLocation = d.getBoolean("requireLocation") ?: false,
                                    startTime = d.get("startTime") as? Timestamp,
                                    endTime   = d.get("endTime")   as? Timestamp,
                                    durationMs = d.getLong("durationMs"),
                                    groupId = d.getString("groupId"),
                                    groupOrder = (d.getLong("groupOrder") ?: 0L).toInt(),
                                    groupSize = (d.getLong("groupSize") ?: 1L).toInt(),
                                    caregiverComment = d.getString("caregiverComment"),
                                    caregiverCommentImageUrl = d.getString("caregiverCommentImageUrl"),
                                    activityIdRef = d.getString("activityId")
                                )
                            }
                            fetchChunk(i + 1)
                        }
                        .addOnFailureListener { e ->
                            toast(getString(R.string.err_subtasks, e.message ?: ""))
                            b.progress.visibility = View.GONE
                        }
                }
                fetchChunk(0)
            }
            .addOnFailureListener { e ->
                toast(getString(R.string.err_activities, e.message ?: ""))
                b.progress.visibility = View.GONE
            }
    }

    /**
     * Se dopo l’eliminazione di una subtask non restano più subtasks per l’attività,
     * elimina automaticamente l’attività e gli eventuali allarmi associati.
     *
     * Inoltre, (opzionale) invia una notifica di tipo `activity_deleted_no_subtasks`.
     *
     * @param activityId id dell’attività da verificare/eliminare
     */
    private fun autoDeleteActivityIfNoSubtasks(activityId: String) {
        // controlla se esiste almeno 1 subtask rimasta
        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .limit(1)
            .get()
            .addOnSuccessListener { qs ->
                // se non ci sono più subtask -> cancella l'attività
                if (qs.isEmpty) {
                    db.collection("activities").document(activityId).get()
                        .addOnSuccessListener { actSnap ->
                            val userId = actSnap.getString("userId") ?: run {
                                loadData()
                                return@addOnSuccessListener
                            }
                            val titleForMsg = actSnap.getString("title") ?: "Attività"

                            db.collection("activities").document(activityId)
                                .delete()
                                .addOnSuccessListener {
                                    //cancella eventuali allarmi collegati
                                    deleteAlarmsForActivity(activityId, userId)

                                    // notifica
                                    val payload = hashMapOf(
                                        "userId" to userId,
                                        "activityName" to titleForMsg,
                                        "type" to "activity_deleted_no_subtasks",
                                        "activityId" to activityId,
                                        "read" to false,
                                        "timestamp" to Timestamp.now()
                                    )
                                    db.collection("notifications")
                                        .add(payload)
                                        .addOnCompleteListener { loadData() }
                                }
                                .addOnFailureListener {
                                    loadData()
                                }
                        }
                        .addOnFailureListener {
                            loadData()
                        }
                } else {
                    // c'è ancora almeno 1 subtask -> non cancellare l'attività
                    loadData()
                }
            }
            .addOnFailureListener {
                loadData()
            }
    }

    /**
     * Elimina un’attività “a cascata”:
     * 1) legge l’attività per ricavare `userId`
     * 2) cancella tutte le subtasks con activityId
     * 3) cancella il documento attività
     * 4) cancella allarmi associati (`alarms`) e cancella eventuali AlarmManager locali
     * 5) invia notifica `activity_deleted` all’utente
     *
     * @param activityId id attività
     * @param activityTitle titolo attività (per messaggio notifica)
     */
    private fun cascadeDeleteActivity(activityId: String, activityTitle: String) {
        // 1) leggo l’attività per ricavare userId prima di cancellare
        db.collection("activities").document(activityId).get()
            .addOnSuccessListener { snap ->
                val userId = snap.getString("userId") ?: run {
                    toast(getString(R.string.err_missing_userid))
                    return@addOnSuccessListener
                }
                val titleForMsg = activityTitle.ifBlank { snap.getString("title") ?: "Attività" }

                // 2) cancello tutte le sotto-attività
                db.collection("subtasks").whereEqualTo("activityId", activityId).get()
                    .addOnSuccessListener { qs ->
                        val batch = db.batch()
                        qs.documents.forEach { batch.delete(it.reference) }
                        batch.commit()
                            .addOnSuccessListener {
                                // 3) cancello l’attività
                                db.collection("activities").document(activityId)
                                    .delete()
                                    .addOnSuccessListener {
                                        deleteAlarmsForActivity(activityId, userId)

                                        val payload = hashMapOf(
                                            "userId" to userId,
                                            "activityName" to titleForMsg,
                                            "type" to "activity_deleted",
                                            "activityId" to activityId,
                                            "read" to false,
                                            "timestamp" to Timestamp.now()
                                        )
                                        FirebaseFirestore.getInstance().collection("notifications")
                                            .add(payload)
                                            .addOnSuccessListener { loadData() }
                                            .addOnFailureListener { loadData() }
                                    }
                                    .addOnFailureListener { e -> toast(getString(R.string.err_generic, e.message ?: "")) }
                            }
                            .addOnFailureListener { e -> toast(getString(R.string.err_generic, e.message ?: "")) }
                    }
                    .addOnFailureListener { e -> toast(getString(R.string.err_generic, e.message ?: "")) }
            }
            .addOnFailureListener { e -> toast(getString(R.string.err_generic, e.message ?: "")) }
    }

    /**
     * Helper per mostrare un Toast breve.
     *
     * @param msg testo da mostrare
     */
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    /**
     * Elimina tutti gli allarmi in Firestore associati a una specifica attività e utente,
     * e annulla gli AlarmManager locali tramite [ActivityAlarmScheduler].
     *
     * Query Firestore:
     * - `alarms` dove activityId == activityId e userId == userId
     *
     * Per ogni documento:
     * - cancelAlarm(alarmId)
     * - delete del documento in batch
     *
     * @param activityId id dell’attività eliminata
     * @param userId email utente destinatario dell’allarme
     */
    private fun deleteAlarmsForActivity(activityId: String, userId: String) {
        db.collection("alarms")
            .whereEqualTo("activityId", activityId)
            .whereEqualTo("userId", userId)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!querySnapshot.isEmpty) {
                    val batch = db.batch()
                    val alarmScheduler = ActivityAlarmScheduler(this)

                    querySnapshot.documents.forEach { document ->
                        val alarmId = document.id
                        alarmScheduler.cancelAlarm(alarmId)
                        batch.delete(document.reference)

                        Log.d("ALARM_DELETE", "Cancellato allarme: $alarmId per attività: $activityId")
                    }

                    // Esegue la cancellazione batch
                    batch.commit()
                        .addOnSuccessListener {
                            Log.d("ALARM_DELETE", "${querySnapshot.size()} allarmi cancellati dal database")
                        }
                        .addOnFailureListener { e ->
                            Log.e("ALARM_DELETE", "Errore cancellazione allarmi: ${e.message}")
                        }
                } else {
                    Log.d("ALARM_DELETE", "ℹNessun allarme trovato per l'attività: $activityId")
                }
            }
            .addOnFailureListener { e ->
                Log.e("ALARM_DELETE", "Errore ricerca allarmi: ${e.message}")
            }
    }
}

/**
 * Modello UI per l’adapter: unisce un’attività con la lista delle sue subtasks.
 *
 * @param activity attività principale
 * @param subtasks lista delle sotto-attività associate (activityIdRef == activity.id)

 */
data class ActivityWithSubs(
    val activity: Activity,
    val subtasks: List<SubActivity>
)