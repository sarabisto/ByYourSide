package com.project.byyourside

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore


class SubtaskDialogFragment(private val activityId: String, private val onSubtasksUpdated: () -> Unit) : DialogFragment() {

    private val db = FirebaseFirestore.getInstance()

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireContext())
        val inflater = requireActivity().layoutInflater
        val view = inflater.inflate(R.layout.fragment_dialog_subtasks, null)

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

        builder.setView(view)
            .setTitle("Sotto-attività")
            .setPositiveButton("Chiudi") { dialog, _ -> dialog.dismiss() }

        return builder.create()
    }
    private fun checkAndCompleteActivityIfNeeded() {
        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { result ->
                val allCompleted = result.all { it.getBoolean("isCompleted") == true }
                if (allCompleted) {
                    // Aggiorna Firestore
                    db.collection("activities").document(activityId)
                        .update("isCompleted", true)

                    // Aggiorna SharedPreferences
                    val sharedPreferences = requireContext().getSharedPreferences("UserProgress", android.content.Context.MODE_PRIVATE)
                    val completed = sharedPreferences.getInt("completedActivities", 0)
                    sharedPreferences.edit().putInt("completedActivities", completed + 1).apply()
                }
            }
    }
}