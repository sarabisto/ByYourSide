// ActivityAdapter.kt
package com.project.byyourside

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

class ActivityAdapter: RecyclerView.Adapter<ActivityAdapter.ActivityViewHolder>() {

    private var activities: List<Activity> = emptyList()
    private var db = FirebaseFirestore.getInstance()

    inner class ActivityViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tvTitle)
        val description: TextView = view.findViewById(R.id.tvDescription)
        val separator: View = view.findViewById(R.id.separator)
        val completionCheckbox: CheckBox = view.findViewById(R.id.activityCompletionCheckbox)
        val imageIcon: android.widget.ImageView = view.findViewById(R.id.activityImageIcon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ActivityViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_activity, parent, false)
        return ActivityViewHolder(view)
    }

    override fun onBindViewHolder(holder: ActivityViewHolder, position: Int) {
        val activity = activities[position]
        if (!activity.imageUrl.isNullOrEmpty()) {
            holder.imageIcon.visibility = View.VISIBLE
            holder.imageIcon.setOnClickListener {
                val intent = android.content.Intent(holder.itemView.context, FullscreenImageActivity::class.java)
                intent.putExtra("imageUrl", activity.imageUrl)
                holder.itemView.context.startActivity(intent)
            }
        } else {
            holder.imageIcon.visibility = View.GONE
        }
        holder.title.text = activity.title
        holder.description.text = activity.description

        holder.separator.visibility = if (position == activities.size - 1) View.GONE else View.VISIBLE

        holder.itemView.setOnClickListener {
            val dialog = SubtaskDialogFragment(activity.id){
                db.collection("subtasks")
                .whereEqualTo("activityId", activity.id)
                .get()
                .addOnSuccessListener { documents ->
                    val allCompleted = documents.all { it.getBoolean("isCompleted") == true }
                    holder.completionCheckbox.isChecked = allCompleted
                }
            }
            dialog.show((holder.itemView.context as AppCompatActivity).supportFragmentManager, "SubtaskDialogFragment")
        }

        holder.completionCheckbox.isEnabled = false

        holder.completionCheckbox.buttonTintList = ContextCompat.getColorStateList(
            holder.itemView.context,
            R.color.checkbox_tint
        )

        // Mostra lo stato della macro-attività solo se tutte le sotto-attività sono completate
        db.collection("subtasks")
            .whereEqualTo("activityId", activity.id)
            .get()
            .addOnSuccessListener { documents ->
                val allCompleted = documents.all { it.getBoolean("isCompleted") == true }
                holder.completionCheckbox.isChecked = allCompleted
            }
    }

    override fun getItemCount(): Int = activities.size

    fun submitList(newActivities: List<Activity>) {
        activities = newActivities
        notifyDataSetChanged()
    }
}
