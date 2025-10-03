package com.project.byyourside

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class SubtaskDialogFragment(
    private val activityId: String,
    private val onSubtasksUpdated: () -> Unit
) : DialogFragment() {

    private val db = FirebaseFirestore.getInstance()

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireContext())
        val view = requireActivity().layoutInflater.inflate(R.layout.fragment_dialog_subtasks, null)

        val progressBar = view.findViewById<ProgressBar>(R.id.progressBar)
        progressBar.visibility = View.VISIBLE

        val recyclerView = view.findViewById<RecyclerView>(R.id.subtaskRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())

        val adapter = SubtaskAdapter(requireContext()) {
            onSubtasksUpdated()
            checkAndCompleteActivityIfNeeded()
        }

        recyclerView.adapter = adapter
        recyclerView.itemAnimator = null

        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { result ->
                val subtaskList = result.map { doc ->
                    SubActivity(
                        id = doc.id,
                        title = doc.getString("description") ?: "",
                        isCompleted = doc.getBoolean("isCompleted") ?: false,
                        imageUrl = doc.getString("imageUrl"),
                        requireLocation = doc.getBoolean("requireLocation") ?:false
                    )
                }
                adapter.submitList(subtaskList)
                progressBar.visibility = View.GONE
            }
            .addOnFailureListener { e ->
                progressBar.visibility = View.GONE
                Toast.makeText(requireContext(), "Errore: ${e.message}", Toast.LENGTH_SHORT).show()
            }

        builder.setView(view)
            .setTitle("Sotto-attività")
            .setPositiveButton("Chiudi") { dialog, _ -> dialog.dismiss() }

        return builder.create()
    }

    /**
     * Se tutte le subtask dell'attività sono complete:
     *  - setta isCompleted=true
     *  - se endTime NON è un Timestamp (o è assente), lo imposta a serverTimestamp()
     */
    private fun checkAndCompleteActivityIfNeeded() {
        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { result ->
                val allCompleted = result.all { it.getBoolean("isCompleted") == true }
                if (!allCompleted) return@addOnSuccessListener

                val activitiesRef = db.collection("activities").document(activityId)
                activitiesRef.get()
                    .addOnSuccessListener { doc ->
                        if (!doc.exists()) return@addOnSuccessListener

                        val endAny = doc.get("endTime")
                        val endIsTimestamp = endAny is Timestamp

                        val updates = hashMapOf<String, Any>(
                            "isCompleted" to true
                        )
                        if (!endIsTimestamp) {
                            updates["endTime"] = FieldValue.serverTimestamp()
                        }

                        activitiesRef.update(updates)
                            .addOnSuccessListener {
                                // Puoi aggiornare anche SharedPreferences come facevi già altrove,
                                // se serve incrementare i “completedActivities”.
                                Toast.makeText(requireContext(), "Attività completata!", Toast.LENGTH_SHORT).show()
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(requireContext(), "Errore update: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
            }
    }
}