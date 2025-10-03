package com.project.byyourside

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class SubtaskAdapter(
    private val context: Context,
    private val onSubtaskStatusChanged: () -> Unit,
    private val requestLocationPermission:() -> Unit,
) : RecyclerView.Adapter<SubtaskAdapter.SubtaskViewHolder>() {

    private var subtasks = listOf<SubActivity>()
    private val db = FirebaseFirestore.getInstance()
    private val fusedLocationClient: FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(context)

    fun submitList(newList: List<SubActivity>) {
        subtasks = newList
        notifyDataSetChanged()
    }

    class SubtaskViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.subtaskDescription)
        val checkbox: CheckBox = view.findViewById(R.id.subtaskCheckbox)
        val subtaskImageIcon: ImageView = view.findViewById(R.id.subtaskImageIcon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SubtaskViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_subtasks, parent, false)
        return SubtaskViewHolder(view)
    }

    override fun onBindViewHolder(holder: SubtaskViewHolder, position: Int) {
        val subtask = subtasks[position]
        holder.title.text = subtask.title

        holder.checkbox.setOnCheckedChangeListener(null)
        holder.checkbox.isChecked = subtask.isCompleted

        holder.checkbox.setOnCheckedChangeListener { _, isChecked ->
            val ref = db.collection("subtasks").document(subtask.id)
            val updates = hashMapOf<String, Any>(
                "isCompleted" to isChecked
            )
            // Se vuoi loggare un tempo “di completamento” della subtask:
            if (isChecked) {
                updates["subEndTime"] = FieldValue.serverTimestamp()
                // (opzionale) se vorrai in futuro uno “start” dedicato:
                // updates.putIfAbsent("subStartTime", FieldValue.serverTimestamp())
            } else {
                // se viene deselezionata, puoi rimuovere l'endTime (opzionale)
                // updates["subEndTime"] = FieldValue.delete()
            }

            ref.update(updates)
                .addOnSuccessListener { onSubtaskStatusChanged() }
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

    override fun getItemCount(): Int = subtasks.size
}