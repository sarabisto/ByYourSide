package com.project.byyourside

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore


class SubtaskDialogFragment(private val activityId: String) : DialogFragment() {

    private val db = FirebaseFirestore.getInstance()

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireContext())
        val inflater = requireActivity().layoutInflater
        val view = inflater.inflate(R.layout.fragment_dialog_subtasks, null)

        val recyclerView = view.findViewById<RecyclerView>(R.id.subtaskRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())

        val adapter = SubtaskAdapter()
        recyclerView.adapter = adapter

        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { result ->
                val subtaskList = result.map { doc ->
                    SubActivity(
                        id = doc.id,
                        title = doc.getString("description") ?: "",
                        isCompleted = doc.getBoolean("isCompleted") ?: false
                    )
                }
                adapter.submitList(subtaskList)
            }

        builder.setView(view)
            .setTitle("Sotto-attività")
            .setPositiveButton("Chiudi") { dialog, _ -> dialog.dismiss() }

        return builder.create()
    }
}