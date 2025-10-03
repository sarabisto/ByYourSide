package com.project.byyourside

import android.app.AlertDialog
import android.app.Dialog
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import android.Manifest
import androidx.activity.result.contract.ActivityResultContracts

class SubtaskDialogFragment(
    private val activityId: String,
    private val onSubtasksUpdated: () -> Unit
) : DialogFragment() {

    private val db = FirebaseFirestore.getInstance()
    private lateinit var adapter: SubtaskAdapter

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false

        if (!fineLocationGranted && !coarseLocationGranted) {
            AlertDialog.Builder(requireContext())
                .setTitle("Permesso richiesto")
                .setMessage("Il permesso di localizzazione è necessario per completare questa sottoattività.")
                .setPositiveButton("OK", null)
                .show()
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireContext())
        val inflater = requireActivity().layoutInflater
        val view = inflater.inflate(R.layout.fragment_dialog_subtasks, null)

        val progressBar = view.findViewById<ProgressBar>(R.id.progressBar)
        progressBar.visibility = View.VISIBLE

        val recyclerView = view.findViewById<RecyclerView>(R.id.subtaskRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())

        adapter = SubtaskAdapter(
            requireContext(),
            onSubtaskStatusChanged = {
                onSubtasksUpdated()
                checkAndCompleteActivityIfNeeded()
            },
            requestLocationPermission = {
                requestLocationPermissions()
            }
        )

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
                        requireLocation = doc.getBoolean("requireLocation") ?: false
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

    private fun requestLocationPermissions() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED -> {
                // Permesso già concesso
            }
            shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) -> {
                // Mostra una spiegazione del perché serve il permesso
                AlertDialog.Builder(requireContext())
                    .setTitle("Permesso di localizzazione")
                    .setMessage("Questa sottoattività richiede la tua posizione per essere completata.")
                    .setPositiveButton("Concedi") { _, _ ->
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                    .setNegativeButton("Annulla", null)
                    .show()
            }
            else -> {
                // Richiedi il permesso
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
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
                                Toast.makeText(requireContext(), "Attività completata!", Toast.LENGTH_SHORT).show()
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(requireContext(), "Errore update: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
            }
    }
}