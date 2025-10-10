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

        // 🔒 Se già completata, blocca la checkbox (non si può uncheckare)
        if (subtask.isCompleted) {
            holder.checkbox?.isEnabled = false
        } else {
            holder.checkbox?.isEnabled = true
        }

        holder.checkbox?.setOnCheckedChangeListener { buttonView, isChecked ->
            // Se utente prova a togliere la spunta → non consentito
            if (!isChecked && subtask.isCompleted) {
                buttonView.setOnCheckedChangeListener(null)
                buttonView.isChecked = true
                buttonView.setOnCheckedChangeListener { _, _ -> }
                Toast.makeText(
                    context,
                    "Attività già completata: non puoi togliere la spunta.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnCheckedChangeListener
            }

            // Se appena spuntata
            if (isChecked) {
                if (subtask.requireLocation) {
                    if (checkLocationPermission()) {
                        getCurrentLocationAndComplete(subtask, holder)
                    } else {
                        holder.checkbox?.setOnCheckedChangeListener(null)
                        holder.checkbox?.isChecked = false
                        holder.checkbox?.setOnCheckedChangeListener { _, _ -> }
                        requestLocationPermission()
                        Toast.makeText(context, "Permesso di localizzazione richiesto", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    completeSubtask(subtask.id, true) {
                        holder.checkbox?.isEnabled = false // blocca dopo completamento
                    }
                }
            }
        }

        // Gestione immagine sotto-attività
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
            holder.checkbox?.setOnCheckedChangeListener(null)
            holder.checkbox?.isChecked = false
            holder.checkbox?.setOnCheckedChangeListener { _, _ -> }
            return
        }

        try {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location: Location? ->
                    if (location != null) {
                        showLocationConfirmDialog(subtask, location, holder)
                    } else {
                        holder.checkbox?.setOnCheckedChangeListener(null)
                        holder.checkbox?.isChecked = false
                        holder.checkbox?.setOnCheckedChangeListener { _, _ -> }
                        Toast.makeText(context, "Impossibile ottenere la posizione. Riprova.", Toast.LENGTH_LONG).show()
                    }
                }
                .addOnFailureListener { e ->
                    holder.checkbox?.setOnCheckedChangeListener(null)
                    holder.checkbox?.isChecked = false
                    holder.checkbox?.setOnCheckedChangeListener { _, _ -> }
                    Toast.makeText(context, "Errore nell'ottenere la posizione: ${e.message}", Toast.LENGTH_LONG).show()
                }
        } catch (e: SecurityException) {
            holder.checkbox?.setOnCheckedChangeListener(null)
            holder.checkbox?.isChecked = false
            holder.checkbox?.setOnCheckedChangeListener { _, _ -> }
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
        locationConfirmLauncher.launch(intent)

        // La checkbox resta non selezionata finché l'utente non conferma
        holder.checkbox?.setOnCheckedChangeListener(null)
        holder.checkbox?.isChecked = false
        holder.checkbox?.setOnCheckedChangeListener { _, _ -> }
    }

    private fun completeSubtask(subtaskId: String, isCompleted: Boolean, afterOk: (() -> Unit)? = null) {
        if (!isCompleted) return // Protezione extra: mai impostare a false

        val ref = db.collection("subtasks").document(subtaskId)
        val updates = hashMapOf<String, Any>(
            "isCompleted" to true,
            "EndTime" to com.google.firebase.Timestamp.now()
        )

        ref.update(updates)
            .addOnSuccessListener {
                onSubtaskStatusChanged()
                afterOk?.invoke()
            }
            .addOnFailureListener { e ->
                Toast.makeText(context, "Errore: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    override fun getItemCount(): Int = subtasks.size
}