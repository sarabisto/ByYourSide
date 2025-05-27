package com.project.byyourside

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.FirebaseFirestore

class SubtaskAdapter(private val onSubtaskStatusChanged: () -> Unit):
    RecyclerView.Adapter<SubtaskAdapter.SubtaskViewHolder>(){

    private var subtasks = listOf<SubActivity>()
    private var db = FirebaseFirestore.getInstance()

    fun submitList(newList: List<SubActivity>) {
        subtasks = newList
        notifyDataSetChanged()
    }

    class SubtaskViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title = view.findViewById<TextView>(R.id.subtaskDescription)
        val checkbox = view.findViewById<CheckBox>(R.id.subtaskCheckbox)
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
            db.collection("subtasks")
                .document(subtask.id)
                .update("isCompleted", isChecked)
                .addOnSuccessListener {
                    onSubtaskStatusChanged()  // 🔔 Notifica il cambiamento
                }
        }
    }

    override fun getItemCount(): Int = subtasks.size
}