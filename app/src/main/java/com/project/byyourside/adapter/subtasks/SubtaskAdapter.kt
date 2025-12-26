package com.project.byyourside.adapter.subtasks

import android.Manifest
import android.annotation.SuppressLint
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
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.ui.subtasks.LocationConfirmActivity
import com.project.byyourside.R
import com.project.byyourside.ui.activities.detail.FullscreenImageActivity
import com.project.byyourside.model.SubActivity

class SubtaskAdapter(
    private val context: Context,
    private val isUser: Boolean,
    private val onSubtaskStatusChanged: (SubActivity) -> Unit,
    private val requestLocationPermission: () -> Unit,
    private val onCommentClick: (String, String?) -> Unit,
    private val locationConfirmLauncher: androidx.activity.result.ActivityResultLauncher<Intent>
) : ListAdapter<SubActivity, SubtaskAdapter.SubtaskViewHolder>(DIFF_CALLBACK) {

    private val db = FirebaseFirestore.getInstance()
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private var readOnly: Boolean = false

    @SuppressLint("NotifyDataSetChanged")
    fun setReadOnly(value: Boolean) {
        readOnly = value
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
        val subtask = getItem(position)

        holder.title?.text = subtask.title
        holder.checkbox?.setOnCheckedChangeListener(null)
        holder.checkbox?.isChecked = subtask.isCompleted

        val isEnabled = isSubtaskEnabled(subtask)

        if (readOnly) {
            //caregiver: solo lettura, NON può spuntare
            holder.checkbox?.isEnabled = false
            holder.itemView.alpha = if (subtask.isCompleted) 0.7f else 1.0f
        } else {
            // Utente
            if (subtask.isCompleted) {
                holder.checkbox?.isEnabled = false
                holder.itemView.alpha = 0.7f
            } else {
                holder.checkbox?.isEnabled = isEnabled
                holder.itemView.alpha = if (isEnabled) 1.0f else 0.5f
            }

            holder.checkbox?.setOnCheckedChangeListener { _, isChecked ->
                if (subtask.isCompleted) {
                    holder.checkbox.isChecked = true
                    return@setOnCheckedChangeListener
                }
                if (!isChecked && !subtask.requireLocation) {
                    holder.checkbox.isChecked = true
                    return@setOnCheckedChangeListener
                }
                if (!isEnabled) {
                    holder.checkbox.isChecked = false
                    Toast.makeText(context, context.getString(R.string.err_complete_previous_group), Toast.LENGTH_SHORT).show()
                    return@setOnCheckedChangeListener
                }
                if (isChecked && subtask.requireLocation) {
                    if (checkLocationPermission()) {
                        getCurrentLocationAndComplete(subtask, holder)
                    } else {
                        holder.checkbox.isChecked = false
                        requestLocationPermission()
                        Toast.makeText(context, context.getString(R.string.err_location_permission_required), Toast.LENGTH_SHORT).show()
                    }
                } else if (isChecked) {
                    completeSubtask(subtask)
                } else {
                    holder.checkbox.isChecked = true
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
        if (subtask.requireLocation){
            holder.locationIcon.visibility = View.VISIBLE
            if (readOnly) {
                holder.locationIcon.setOnClickListener {
                    val lat = subtask.completedLatitude
                    val lon = subtask.completedLongitude
                    val hasValidLocation = subtask.isCompleted &&
                            lat != null && lon != null
                    if (hasValidLocation) {
                        val intent = Intent(context, LocationConfirmActivity::class.java).apply {
                            putExtra("latitude", lat)
                            putExtra("longitude", lon)
                            putExtra("subtaskTitle", subtask.title)
                            putExtra("subtaskId", subtask.id)
                            putExtra("viewOnly", true)
                        }
                        context.startActivity(intent)
                    } else {
                        Toast.makeText(context, context.getString(R.string.positionNotEnter), Toast.LENGTH_SHORT).show()
                    }
                }
                val isLocationPresent = subtask.isCompleted && subtask.completedLatitude != null
                holder.locationIcon.alpha = if (isLocationPresent) 1.0f else 0.5f
            } else {
                holder.locationIcon.setOnClickListener(null)
                holder.locationIcon.alpha = 1.0f
            }
        } else {
            View.GONE
        }
        val commentText: String?
        val commentImage: String?
        if(isUser) {
            commentText = subtask.caregiverComment
            commentImage = subtask.caregiverCommentImageUrl
        }else {
            commentText = subtask.userComment
            commentImage = subtask.userCommentImageUrl
        }

        if (!commentText.isNullOrBlank() || !commentImage.isNullOrBlank()) {
            holder.subtaskCommentIcon.visibility = View.VISIBLE
            holder.subtaskCommentIcon.setOnClickListener {
                onCommentClick(commentText ?: "", commentImage)
            }
        } else {
            holder.subtaskCommentIcon.visibility = View.GONE
        }
    }

    // ---------- Dialog SOLO LETTURA per commento caregiver ----------


    // ---------- Utility esistenti ----------
    private fun isSubtaskEnabled(subtask: SubActivity): Boolean {
        return subtask.startTime != null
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
                        Toast.makeText(context, context.getString(R.string.err_location_unavailable), Toast.LENGTH_LONG).show()
                    }
                }
                .addOnFailureListener { e ->
                    holder.checkbox?.isChecked = false
                    Toast.makeText(context, context.getString(R.string.err_location_getting, e.message ?: ""), Toast.LENGTH_LONG).show()
                }
        } catch (e: SecurityException) {
            holder.checkbox?.isChecked = false
            Toast.makeText(context, context.getString(R.string.err_location_permission_denied, e.message ?: ""), Toast.LENGTH_SHORT).show()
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

    private fun completeSubtask(subtask: SubActivity) {
        val ref = db.collection("subtasks").document(subtask.id)
        val updates = hashMapOf<String, Any>(
            "isCompleted" to true,
            "endTime" to com.google.firebase.Timestamp.now()
        )

        ref.update(updates)
            .addOnSuccessListener {
                val updatedTask = subtask.copy(isCompleted = true)
                onSubtaskStatusChanged(updatedTask)
            }
            .addOnFailureListener { error ->
                Toast.makeText(
                    context,
                    context.getString(R.string.err_generic_with_message, error.message ?: ""),
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<SubActivity>() {
            override fun areItemsTheSame(oldItem: SubActivity, newItem: SubActivity): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: SubActivity, newItem: SubActivity): Boolean {
                // Controlla se il contenuto è cambiato (fondamentale per ricalcolare isEnabled)
                return oldItem == newItem
            }
        }
    }
}