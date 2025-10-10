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
        val groupInfo: TextView = view.findViewById(R.id.subtaskGroupInfo)
        val locationIcon: ImageView = view.findViewById(R.id.subtaskLocationIcon)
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

        // Mostra informazioni sul gruppo
        if (subtask.groupSize != null && subtask.groupSize > 1) {
            holder.groupInfo.visibility = View.VISIBLE
            holder.groupInfo.text = "Gruppo ${(subtask.groupOrder ?: 0) + 1} – ${subtask.groupSize} attività in parallelo"
        } else {
            holder.groupInfo.visibility = View.GONE
        }

        // Controlla se la sottoattività è abilitata per la selezione
        val isEnabled = isSubtaskEnabled(subtask)
        holder.checkbox?.isEnabled = isEnabled
        holder.itemView.alpha = if (isEnabled) 1.0f else 0.5f

        holder.checkbox?.setOnCheckedChangeListener { buttonView, isChecked ->
            if (!isEnabled && isChecked) {
                // Impedisce la selezione se non abilitata
                holder.checkbox?.isChecked = false
                Toast.makeText(context, "Completa prima tutte le attività del gruppo precedente", Toast.LENGTH_SHORT).show()
                return@setOnCheckedChangeListener
            }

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

        // Gestione icona immagine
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

        // Gestione icona posizione
        if (subtask.requireLocation) {
            holder.locationIcon.visibility = View.VISIBLE
        } else {
            holder.locationIcon.visibility = View.GONE
        }
    }

    /**
     * Determina se una sottoattività può essere selezionata
     * - Gruppo 1: sempre abilitato
     * - Gruppi successivi: solo se TUTTI i gruppi precedenti sono COMPLETAMENTE completati
     */
    private fun isSubtaskEnabled(subtask: SubActivity): Boolean {
        val currentGroupOrder = subtask.groupOrder ?: 1

        // Se è il primo gruppo, sempre abilitato
        if (currentGroupOrder == 0) return true

        // Trova tutti i gruppi ordinati
        val allGroupOrders = subtasks.map { it.groupOrder ?: 1 }.distinct().sorted()

        // Controlla tutti i gruppi precedenti al corrente
        for (groupOrder in allGroupOrders) {
            if (groupOrder >= currentGroupOrder) break // Fermati quando raggiungi il gruppo corrente

            // Trova tutte le sottoattività di questo gruppo precedente
            val previousGroupSubtasks = subtasks.filter { it.groupOrder == groupOrder }

            // Se anche una sola sottoattività del gruppo precedente non è completata, ritorna false
            val isPreviousGroupCompleted = previousGroupSubtasks.all { it.isCompleted }

            if (!isPreviousGroupCompleted) {
                return false
            }
        }

        return true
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
        locationConfirmLauncher.launch(intent)
        // Temporaneamente ripristina la checkbox, verrà aggiornata al ritorno
        holder.checkbox?.isChecked = false
    }

    private fun completeSubtask(subtaskId: String, isCompleted: Boolean) {
        val ref = db.collection("subtasks").document(subtaskId)
        val updates = hashMapOf<String, Any>(
            "isCompleted" to isCompleted
        )

        if (isCompleted) {
            updates["endTime"] = com.google.firebase.Timestamp.now()
        } else {
            updates["endTime"] = com.google.firebase.firestore.FieldValue.delete()
        }

        ref.update(updates)
            .addOnSuccessListener {
                // Aggiorna la lista locale per riflettere il cambiamento
                val updatedSubtasks = subtasks.map { subtask ->
                    if (subtask.id == subtaskId) {
                        subtask.copy(isCompleted = isCompleted)
                    } else {
                        subtask
                    }
                }

                // Aggiorna l'adapter con la nuova lista
                submitList(updatedSubtasks)

                // Notifica il fragment padre
                onSubtaskStatusChanged()
            }
            .addOnFailureListener { e ->
                Toast.makeText(context, "Errore: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    override fun getItemCount(): Int = subtasks.size
}