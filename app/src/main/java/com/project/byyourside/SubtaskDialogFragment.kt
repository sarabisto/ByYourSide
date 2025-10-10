package com.project.byyourside

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ProgressBar
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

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

    private val locationConfirmLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // Ricarica le sottoattività per aggiornare lo stato
            loadSubtasks()
            onSubtasksUpdated()
            checkAndCompleteActivityIfNeeded()
        }
        else{
            adapter.notifyDataSetChanged()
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
            },
            locationConfirmLauncher = locationConfirmLauncher
        )

        recyclerView.adapter = adapter
        recyclerView.itemAnimator = null

        loadSubtasks()
        progressBar.visibility = View.GONE

        builder.setView(view)
            .setTitle("Sotto-attività")
            .setPositiveButton("Chiudi") { dialog, _ -> dialog.dismiss() }

        return builder.create()
    }

    private fun loadSubtasks() {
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
                        requireLocation = doc.getBoolean("requireLocation") ?: false,
                        groupId = doc.getString("groupId"),
                        groupOrder = (doc.getLong("groupOrder") ?: 0L).toInt(),
                        groupSize = (doc.getLong("groupSize") ?: 1L).toInt(),
                        caregiverComment = doc.getString("caregiverComment"),
                        caregiverCommentImageUrl = doc.getString("caregiverCommentImageUrl")
                    )
                }

                val sortedSubtasks = subtaskList.sortedWith(compareBy(
                    { it.groupOrder ?: 0 },
                    { it.groupId ?: "" }
                ))

                adapter.submitList(sortedSubtasks)
            }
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

    private fun checkAndCompleteActivityIfNeeded() {
        db.collection("subtasks")
            .whereEqualTo("activityId", activityId)
            .get()
            .addOnSuccessListener { result ->
                val subtasks = result.map { doc ->
                    mapOf(
                        "isCompleted" to (doc.getBoolean("isCompleted") ?: false),
                        "groupId" to (doc.getString("groupId") ?: ""),
                        "groupOrder" to (doc.getLong("groupOrder") ?: 0L).toInt()
                    )
                }

                // Raggruppa per groupId
                val groups = subtasks.groupBy { it["groupId"] as String }

                // Controlla se ogni gruppo è completato (cioè tutte le subtasks del gruppo sono completate)
                val completedGroups = groups.filterValues { group ->
                    group.all { it["isCompleted"] == true }
                }

                val allGroupsCompleted = completedGroups.size == groups.size

                if (allGroupsCompleted) {
                    db.collection("activities").document(activityId)
                        .update("isCompleted", true)
                        .addOnSuccessListener {
                            // Aggiorna SharedPreferences
                            val sharedPreferences = requireContext().getSharedPreferences("UserProgress", android.content.Context.MODE_PRIVATE)
                            val completed = sharedPreferences.getInt("completedActivities", 0)
                            sharedPreferences.edit().putInt("completedActivities", completed + 1).apply()
                        }
                }
            }
    }

}