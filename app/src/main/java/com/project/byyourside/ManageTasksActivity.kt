package com.project.byyourside

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.databinding.ActivityManageTasksBinding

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
            "delete" -> "Elimina task"
            "edit"   -> "Modifica task"
            else     -> "Gestione tasks"
        }

        adapter = ManageTasksAdapter(
            onEditActivity = { act ->
                val view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_text, null)
                val et = view.findViewById<EditText>(R.id.etValue)
                et.setText(act.title)
                AlertDialog.Builder(this)
                    .setTitle("Modifica attività")
                    .setView(view)
                    .setPositiveButton("Salva") { _, _ ->
                        db.collection("activities").document(act.id)
                            .update(mapOf("title" to et.text.toString().trim()))
                            .addOnSuccessListener { loadData() }
                            .addOnFailureListener { e -> toast("Errore: ${e.message}") }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            },
            onDeleteActivity = { act ->
                AlertDialog.Builder(this)
                    .setTitle("Eliminare attività?")
                    .setMessage("Verranno eliminate anche le sotto-attività collegate.")
                    .setPositiveButton("Elimina") { _, _ -> cascadeDeleteActivity(act.id) }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            },
            onEditSubtask = { sub ->
                val view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_text, null)
                val et = view.findViewById<EditText>(R.id.etValue)
                et.setText(sub.title)
                AlertDialog.Builder(this)
                    .setTitle("Modifica sotto-attività")
                    .setView(view)
                    .setPositiveButton("Salva") { _, _ ->
                        db.collection("subtasks").document(sub.id)
                            .update(mapOf("description" to et.text.toString().trim()))
                            .addOnSuccessListener { loadData() }
                            .addOnFailureListener { e -> toast("Errore: ${e.message}") }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            },
            onDeleteSubtask = { sub ->
                AlertDialog.Builder(this)
                    .setTitle("Eliminare sotto-attività?")
                    .setPositiveButton("Elimina") { _, _ ->
                        db.collection("subtasks").document(sub.id)
                            .delete()
                            .addOnSuccessListener { loadData() }
                            .addOnFailureListener { e -> toast("Errore: ${e.message}") }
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
                        startTime = d.get("startTime") as? com.google.firebase.Timestamp,
                        endTime   = d.get("endTime")   as? com.google.firebase.Timestamp,
                        durationMs = d.getLong("durationMs"),
                        caregiverComment = d.getString("caregiverComment"),
                        caregiverCommentImageUrl = d.getString("caregiverCommentImageUrl"),
                        scheduledDate = d.getString("scheduledDate"),
                        alarmTime = d.getString("alarmTime") ?: "09:00",
                        alarmPending = d.getBoolean("alarmPending") ?: false,
                        alarmScheduled = d.getBoolean("alarmScheduled") ?: false,
                        alarmSkipped = d.getBoolean("alarmSkipped") ?: false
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
                                    startTime = d.get("startTime") as? com.google.firebase.Timestamp,
                                    endTime   = d.get("endTime")   as? com.google.firebase.Timestamp,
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
                            toast("Errore subtasks: ${e.message}")
                            b.progress.visibility = View.GONE                        }
                }
                fetchChunk(0)
            }
            .addOnFailureListener { e ->
                toast("Errore attività: ${e.message}")
                b.progress.visibility = View.GONE            }
    }

    private fun cascadeDeleteActivity(activityId: String) {
        db.collection("subtasks").whereEqualTo("activityId", activityId).get()
            .addOnSuccessListener { qs ->
                val batch = db.batch()
                qs.documents.forEach { batch.delete(it.reference) }
                batch.commit().addOnSuccessListener {
                    db.collection("activities").document(activityId)
                        .delete()
                        .addOnSuccessListener { loadData() }
                        .addOnFailureListener { e -> toast("Errore: ${e.message}") }
                }.addOnFailureListener { e -> toast("Errore: ${e.message}") }
            }
            .addOnFailureListener { e -> toast("Errore: ${e.message}") }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}

data class ActivityWithSubs(
    val activity: Activity,
    val subtasks: List<SubActivity>
)