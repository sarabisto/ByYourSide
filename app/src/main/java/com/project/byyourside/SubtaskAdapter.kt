package com.project.byyourside

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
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

    private var readOnly: Boolean = false

    fun setReadOnly(value: Boolean) {
        readOnly = value
        notifyDataSetChanged()
    }

    fun submitList(newList: List<SubActivity>) {
        subtasks = newList
        notifyDataSetChanged()
    }

    class SubtaskViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView? = view.findViewById(R.id.subtaskDescription)
        val checkbox: CheckBox? = view.findViewById(R.id.subtaskCheckbox)
        val subtaskImageIcon: ImageView = view.findViewById(R.id.subtaskImageIcon)
        val locationIcon: ImageView = view.findViewById(R.id.subtaskLocationIcon)
        val subtaskCommentIcon: ImageView = view.findViewById(R.id.subtaskCommentIcon)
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

        val isEnabled = isSubtaskEnabled(subtask)

        if (readOnly) {
            //caregiver: solo lettura, NON può spuntare
            holder.checkbox?.isEnabled = false
            holder.itemView.alpha = if (subtask.isCompleted) 0.7f else 1.0f
        } else {
            // Utente: logica di prima
            if (subtask.isCompleted) {
                holder.checkbox?.isEnabled = false
                holder.itemView.alpha = 0.7f
            } else {
                holder.checkbox?.isEnabled = isEnabled
                holder.itemView.alpha = if (isEnabled) 1.0f else 0.5f
            }

            holder.checkbox?.setOnCheckedChangeListener { _, isChecked ->
                if (subtask.isCompleted) {
                    holder.checkbox?.isChecked = true
                    return@setOnCheckedChangeListener
                }
                if (!isChecked && !subtask.requireLocation) {
                    holder.checkbox?.isChecked = true
                    return@setOnCheckedChangeListener
                }
                if (!isEnabled) {
                    holder.checkbox?.isChecked = false
                    Toast.makeText(
                        context,
                        "Completa prima tutte le attività del gruppo precedente",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnCheckedChangeListener
                }
                if (isChecked && subtask.requireLocation) {
                    if (checkLocationPermission()) {
                        getCurrentLocationAndComplete(subtask, holder)
                    } else {
                        holder.checkbox?.isChecked = false
                        requestLocationPermission()
                        Toast.makeText(
                            context,
                            "Permesso di localizzazione richiesto",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else if (isChecked) {
                    completeSubtask(subtask.id)
                } else {
                    holder.checkbox?.isChecked = true
                }
            }
        }

        // icona immagine subtask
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

        // icona posizione
        holder.locationIcon.visibility = if (subtask.requireLocation) View.VISIBLE else View.GONE

        // icona commento caregiver (solo lettura, ma cliccabile per chiunque)
        val hasCaregiverComment =
            !subtask.caregiverComment.isNullOrBlank() ||
                    !subtask.caregiverCommentImageUrl.isNullOrBlank()

        holder.subtaskCommentIcon.visibility = if (hasCaregiverComment) View.VISIBLE else View.GONE
        holder.subtaskCommentIcon.setOnClickListener {
            showCaregiverCommentDialog(
                anchor = holder.itemView,
                title = subtask.title,
                comment = subtask.caregiverComment,
                imageUrl = subtask.caregiverCommentImageUrl
            )
        }
    }

    // ---------- Dialog SOLO LETTURA per commento caregiver ----------
    private fun showCaregiverCommentDialog(
        anchor: View,
        title: String,
        comment: String?,
        imageUrl: String?
    ) {
        val ctx = anchor.context
        val v = LayoutInflater.from(ctx).inflate(R.layout.dialog_view_comment, null)

        val tvTitle = v.findViewById<TextView>(R.id.tvDialogTitle)
        val tvComment = v.findViewById<TextView>(R.id.tvDialogComment)
        val btnOpenImage = v.findViewById<Button>(R.id.btnOpenImage)

        tvTitle.text = ctx.getString(R.string.caregiver_comment_title)
        tvComment.text = if (!comment.isNullOrBlank())
            comment
        else
            ctx.getString(R.string.no_comment_available)

        if (!imageUrl.isNullOrBlank()) {
            btnOpenImage.visibility = View.VISIBLE
            btnOpenImage.setOnClickListener {
                val i = Intent(ctx, FullscreenImageActivity::class.java)
                i.putExtra("imageUrl", imageUrl)
                ctx.startActivity(i)
            }
        } else {
            btnOpenImage.visibility = View.GONE
        }

        AlertDialog.Builder(ctx)
            .setView(v)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    // ---------- Utility esistenti ----------
    private fun isSubtaskEnabled(subtask: SubActivity): Boolean {
        val currentGroupOrder = subtask.groupOrder ?: 0
        if (currentGroupOrder == 0) return true

        val allGroupOrders = subtasks.map { it.groupOrder ?: 0 }.distinct().sorted()
        for (groupOrder in allGroupOrders) {
            if (groupOrder >= currentGroupOrder) break
            val prev = subtasks.filter { it.groupOrder == groupOrder }
            if (!prev.all { it.isCompleted }) return false
        }
        return true
    }

    private fun checkLocationPermission(): Boolean {
        return ActivityCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_COARSE_LOCATION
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
                        showLocationConfirmDialog(subtask, location)
                    } else {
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
            Toast.makeText(
                context,
                "Permesso di localizzazione negato: $e",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun showLocationConfirmDialog(subtask: SubActivity, location: Location) {
        val intent = Intent(context, LocationConfirmActivity::class.java).apply {
            putExtra("latitude", location.latitude)
            putExtra("longitude", location.longitude)
            putExtra("subtaskId", subtask.id)
            putExtra("subtaskTitle", subtask.title)
        }
        locationConfirmLauncher.launch(intent)
    }

    private fun completeSubtask(subtaskId: String) {
        val ref = db.collection("subtasks").document(subtaskId)
        val updates = hashMapOf<String, Any>(
            "isCompleted" to true,
            "endTime" to com.google.firebase.Timestamp.now()
        )
        ref.update(updates)
            .addOnSuccessListener {
                val updated =
                    subtasks.map { if (it.id == subtaskId) it.copy(isCompleted = true) else it }
                submitList(updated)
                onSubtaskStatusChanged()
            }
            .addOnFailureListener { e ->
                Toast.makeText(context, "Errore: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    override fun getItemCount(): Int = subtasks.size
}