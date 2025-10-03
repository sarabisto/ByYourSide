package com.project.byyourside

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.firebase.firestore.FirebaseFirestore

class SubtaskAdapter(
    private val context: Context,
    private val onSubtaskStatusChanged: () -> Unit,
    private val requestLocationPermission: () -> Unit,
    private val locationConfirmLauncher: androidx.activity.result.ActivityResultLauncher<Intent>
) : RecyclerView.Adapter<SubtaskAdapter.SubtaskViewHolder>() {

    private var subtasks = listOf<SubActivity>()
    private val db = FirebaseFirestore.getInstance()
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    fun submitList(newList: List<SubActivity>) {
        subtasks = newList
        notifyDataSetChanged()
    }

    class SubtaskViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView? = view.findViewById(R.id.subtaskDescription)
        val checkbox: CheckBox? = view.findViewById(R.id.subtaskCheckbox)
        val subtaskImageIcon: ImageView = view.findViewById(R.id.subtaskImageIcon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SubtaskViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_subtasks, parent, false)
        return SubtaskViewHolder(view)
    }

    override fun onBindViewHolder(holder: SubtaskViewHolder, position: Int) {
        val subtask = subtasks[position]
        holder.title?.text = subtask.title
        holder.checkbox?.setOnCheckedChangeListener(null)
        holder.checkbox?.isChecked = subtask.isCompleted

        holder.checkbox?.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked && subtask.requireLocation) {
                // Se richiede la posizione, controlla i permessi
                if (checkLocationPermission()) {
                    getCurrentLocationAndComplete(subtask, holder)
                } else {
                    // Ripristina lo stato della checkbox
                    holder.checkbox?.isChecked = false
                    requestLocationPermission()
                    Toast.makeText(context, "Permesso di localizzazione richiesto", Toast.LENGTH_SHORT).show()
                }
            } else if (isChecked && !subtask.requireLocation) {
                // Completa direttamente se non richiede la posizione
                completeSubtask(subtask.id, true)
            } else {
                // Deseleziona la checkbox
                completeSubtask(subtask.id, false)
            }
        }

        if (!subtask.imageUrl.isNullOrEmpty()) {
            holder.subtaskImageIcon.visibility = View.VISIBLE

            holder.subtaskImageIcon.setOnClickListener {
                val intent = Intent(context, FullscreenImageActivity::class.java)
                intent.putExtra("imageUrl", subtask.imageUrl)
                context.startActivity(intent)
            }
        } else {
            holder.subtaskImageIcon.visibility = View.GONE
        }
    }

    private fun checkLocationPermission(): Boolean {
        return ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
    }

    private fun getCurrentLocationAndComplete(subtask: SubActivity, holder: SubtaskViewHolder) {
        if (!checkLocationPermission()) {
            holder.checkbox?.isChecked = false
            return
        }

        try {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location: Location? ->
                    if (location != null) {
                        // Posizione ottenuta con successo
                        showLocationConfirmDialog(subtask, location, holder)
                    } else {
                        // Impossibile ottenere la posizione
                        holder.checkbox?.isChecked = false
                        Toast.makeText(
                            context,
                            "Impossibile ottenere la posizione. Riprova.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                .addOnFailureListener { e ->
                    holder.checkbox?.isChecked = false
                    Toast.makeText(
                        context,
                        "Errore nell'ottenere la posizione: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
        } catch (e: SecurityException) {
            holder.checkbox?.isChecked = false
            Toast.makeText(context, "Permesso di localizzazione negato", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showLocationConfirmDialog(subtask: SubActivity, location: Location, holder: SubtaskViewHolder) {
        val intent = Intent(context, LocationConfirmActivity::class.java).apply {
            putExtra("latitude", location.latitude)
            putExtra("longitude", location.longitude)
            putExtra("subtaskId", subtask.id)
            putExtra("subtaskTitle", subtask.title)
        }

        if (context is android.app.Activity) {
            context.startActivityForResult(intent, LOCATION_CONFIRM_REQUEST)
        }

        // Temporaneamente ripristina la checkbox, verrà aggiornata al ritorno
        holder.checkbox?.isChecked = false
    }

    companion object {
        const val LOCATION_CONFIRM_REQUEST = 1001
    }

    private fun saveLocationAndComplete(subtaskId: String, location: Location) {
        val updates = hashMapOf<String, Any>(
            "isCompleted" to true,
            "completedLatitude" to location.latitude,
            "completedLongitude" to location.longitude,
            "completedTimestamp" to System.currentTimeMillis(),
            "subEndTime" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )

        db.collection("subtasks")
            .document(subtaskId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(context, "Sottoattività completata con posizione", Toast.LENGTH_SHORT).show()
                onSubtaskStatusChanged()
            }
            .addOnFailureListener { e ->
                Toast.makeText(context, "Errore nel completamento: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun completeSubtask(subtaskId: String, isCompleted: Boolean) {
        val ref = db.collection("subtasks").document(subtaskId)
        val updates = hashMapOf<String, Any>(
            "isCompleted" to isCompleted
        )

        // Se vuoi loggare un tempo "di completamento" della subtask:
        if (isCompleted) {
            updates["subEndTime"] = com.google.firebase.firestore.FieldValue.serverTimestamp()
        } else {
            updates["subEndTime"] = com.google.firebase.firestore.FieldValue.delete()
        }

        ref.update(updates)
            .addOnSuccessListener {
                onSubtaskStatusChanged()
            }
            .addOnFailureListener { e ->
                Toast.makeText(context, "Errore: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    override fun getItemCount(): Int = subtasks.size
}