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
import com.project.byyourside.ui.subtasks.SubActivity
import com.project.byyourside.databinding.ActivityManageTasksBinding
import com.project.byyourside.model.Activity
import com.project.byyourside.adapter.activity.ManageTasksAdapter

class ManageTasksActivity : AppCompatActivity() {

    private lateinit var b: ActivityManageTasksBinding
    private val db by lazy { FirebaseFirestore.getInstance() }

    private lateinit var adapter: ManageTasksAdapter
    private var targetEmail = ""
    private var mode: String = "edit" // edit | delete

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityManageTasksBinding.inflate(layoutInflater)
        setContentView(b.root)

        targetEmail = intent.getStringExtra("targetEmail") ?: ""
        mode = intent.getStringExtra("mode") ?: "both"

        b.btnBack.setOnClickListener { finish() }
        b.tvTitle.text = when (mode) {
            "delete" -> getString(R.string.delete_task_title)
            "edit"   -> getString(R.string.edit_task_title)
            else     -> getString(R.string.manage_tasks)
        }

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
                                notifyUserForActivity(
                                    activityId = act.id,
                                    title = getString(R.string.notification_activity_updated_title),
                                    body  = getString(R.string.notification_activity_updated_body, newTitle),
                                    type  = "activity_updated"
                                )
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
                        db.collection("subtasks").document(sub.id)
                            .update(mapOf("description" to newDesc))
                            .addOnSuccessListener {
                                notifyUserForActivity(
                                    activityId = sub.activityIdRef ?: return@addOnSuccessListener,
                                    title = getString(R.string.notification_subtask_updated_title),
                                    body  = getString(R.string.notification_subtask_updated_body, newDesc),
                                    type  = "subtask_updated",
                                    subtaskId = sub.id
                                )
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
                        db.collection("subtasks").document(sub.id)
                            .delete()
                            .addOnSuccessListener {
                                notifyUserForActivity(
                                    activityId = sub.activityIdRef ?: return@addOnSuccessListener,
                                    title = getString(R.string.notification_subtask_deleted_title),
                                    body  = getString(R.string.notification_subtask_deleted_body, sub.title),
                                    type  = "subtask_deleted",
                                    subtaskId = sub.id
                                )
                                loadData()
                            }
                            .addOnFailureListener { e ->
                                toast(getString(R.string.err_generic, e.message ?: ""))
                            }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            },
            defaultMode = mode
        )

        b.recycler.layoutManager = LinearLayoutManager(this)
        b.recycler.adapter = adapter

        loadData()
    }

    private fun notifyUserForActivity(
        activityId: String,
        title: String,
        body: String,
        type: String,
        subtaskId: String? = null
    ) {
        FirebaseFirestore.getInstance().collection("activities").document(activityId)
            .get()
            .addOnSuccessListener { act ->
                val userId = act.getString("userId") ?: return@addOnSuccessListener
                val payload = hashMapOf(
                    "userId" to userId,
                    "title" to title,
                    "body" to body,
                    "type" to type,                      // es: "activity_updated", "activity_deleted", ...
                    "activityId" to activityId,
                    "read" to false,
                    "timestamp" to com.google.firebase.Timestamp.now()
                ).apply {
                    if (subtaskId != null) put("subtaskId", subtaskId)
                }

                FirebaseFirestore.getInstance().collection("notifications")
                    .add(payload)
            }
    }

    override fun onResume() {
        super.onResume()
        loadData()    // ricarica sempre la lista al ritorno
    }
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
                    adapter.submitData(emptyList())
                    b.recycler.visibility = View.GONE
                    b.tvEmptyManage.visibility = View.VISIBLE
                    b.progress.visibility = View.GONE
                    return@addOnSuccessListener
                }

                // prendo tutte le subtasks delle attività trovate (a blocchi da 10 id)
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
                        adapter.submitData(grouped)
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

    private fun cascadeDeleteActivity(activityId: String, activityTitle: String) {
        // 1) leggo l’attività per ricavare userId PRIMA di cancellare
        db.collection("activities").document(activityId).get()
            .addOnSuccessListener { snap ->
                val userId = snap.getString("userId") ?: run {
                    toast(getString(R.string.err_missing_userid))
                    return@addOnSuccessListener
                }
                val titleForMsg = if (activityTitle.isNotBlank()) activityTitle
                else snap.getString("title") ?: "Attività"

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
                                            "title" to "Attività eliminata",
                                            "body" to "Il caregiver ha rimosso: $titleForMsg",
                                            "type" to "activity_deleted",
                                            "activityId" to activityId,
                                            "read" to false,
                                            "timestamp" to com.google.firebase.Timestamp.now()
                                        )
                                        FirebaseFirestore.getInstance().collection("notifications")
                                            .add(payload)
                                            .addOnSuccessListener { loadData() }
                                            .addOnFailureListener { loadData() } // anche se fallisce la notifica, ricarico
                                    }
                                    .addOnFailureListener { e -> toast(getString(R.string.err_generic, e.message ?: "")) }
                            }
                            .addOnFailureListener { e -> toast(getString(R.string.err_generic, e.message ?: "")) }
                    }
                    .addOnFailureListener { e -> toast(getString(R.string.err_generic, e.message ?: "")) }
            }
            .addOnFailureListener { e -> toast(getString(R.string.err_generic, e.message ?: "")) }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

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

                    // Esegui la cancellazione batch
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
data class ActivityWithSubs(
    val activity: Activity,
    val subtasks: List<SubActivity>
)