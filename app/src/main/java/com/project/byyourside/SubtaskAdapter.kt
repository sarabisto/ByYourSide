package com.project.byyourside

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.core.content.ContextCompat

class SubtaskAdapter(
    private val subtasks: List<Map<String, Any>>,
    private val onImageClick: (String) -> Unit
) : RecyclerView.Adapter<SubtaskAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val description: TextView = view.findViewById(R.id.subtaskDescription)
        val checkbox: CheckBox = view.findViewById(R.id.subtaskCheckbox)
        val imageIcon: ImageView = view.findViewById(R.id.subtaskImageIcon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_subtasks, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount() = subtasks.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val subtask = subtasks[position]
        holder.description.text = subtask["description"] as? String ?: ""
        val imageUrl = subtask["imageUrl"] as? String
        holder.imageIcon.visibility = if (!imageUrl.isNullOrEmpty()) View.VISIBLE else View.GONE

        holder.imageIcon.setOnClickListener {
            imageUrl?.let { onImageClick(it) }
        }

        holder.checkbox.isChecked = (subtask["isCompleted"] as? Boolean ?: false)

        //  Applica lo stesso colore custom come in AddActivity
        holder.checkbox.buttonTintList =
            ContextCompat.getColorStateList(holder.itemView.context, R.color.checkbox_tint)
    }
}