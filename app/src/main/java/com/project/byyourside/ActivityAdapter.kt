package com.project.byyourside

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

class ActivityAdapter : RecyclerView.Adapter<ActivityAdapter.ActivityViewHolder>() {

    private var activities: List<Activity> = emptyList()
    private var db = FirebaseFirestore.getInstance()

    inner class ActivityViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tvTitle)
        val description: TextView = view.findViewById(R.id.tvDescription)
        val separator: View = view.findViewById(R.id.separator)
        val completionCheckbox: CheckBox = view.findViewById(R.id.activityCompletionCheckbox)
        val imageIcon: ImageView = view.findViewById(R.id.activityImageIcon)
        val commentBubble: ImageView = view.findViewById(R.id.commentBubbleIcon) // <-- usa quella del layout
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ActivityViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_activity, parent, false)
        return ActivityViewHolder(view)
    }

    override fun onBindViewHolder(holder: ActivityViewHolder, position: Int) {
        val activity = activities[position]

        // Titolo e descrizione
        holder.title.text = activity.title
        holder.description.text = activity.description
        holder.separator.visibility = if (position == activities.size - 1) View.GONE else View.VISIBLE

        // Icona immagine attività (se presente)
        if (!activity.imageUrl.isNullOrEmpty()) {
            holder.imageIcon.visibility = View.VISIBLE
            holder.imageIcon.setOnClickListener {
                val intent = Intent(holder.itemView.context, FullscreenImageActivity::class.java)
                intent.putExtra("imageUrl", activity.imageUrl)
                holder.itemView.context.startActivity(intent)
            }
        } else {
            holder.imageIcon.visibility = View.GONE
        }

        // Bubble commento: visibile solo se esiste commento o immagine di commento
        val hasComment = !activity.caregiverComment.isNullOrBlank() ||
                !activity.caregiverCommentImageUrl.isNullOrBlank()
        holder.commentBubble.visibility = if (hasComment) View.VISIBLE else View.GONE
        holder.commentBubble.setOnClickListener {
            showCommentDialog(
                hostActivity = holder.itemView.context as AppCompatActivity,
                title = activity.title,
                comment = activity.caregiverComment,
                imageUrl = activity.caregiverCommentImageUrl
            )
        }

        // Click sulla card → apre le sotto-attività (come prima)
        holder.itemView.setOnClickListener {
            val dialog = SubtaskDialogFragment(activity.id) {
                db.collection("subtasks")
                    .whereEqualTo("activityId", activity.id)
                    .get()
                    .addOnSuccessListener { documents ->
                        val allCompleted = documents.all { it.getBoolean("isCompleted") == true }
                        holder.completionCheckbox.isChecked = allCompleted
                    }
            }
            dialog.show(
                (holder.itemView.context as AppCompatActivity).supportFragmentManager,
                "SubtaskDialogFragment"
            )
        }

        // Checkbox: sola lettura + tinta personalizzata (verde)
        holder.completionCheckbox.isEnabled = false
        holder.completionCheckbox.buttonTintList = ContextCompat.getColorStateList(
            holder.itemView.context,
            R.color.checkbox_tint
        )

        // Stato macro-attività = tutte le sub completate
        db.collection("subtasks")
            .whereEqualTo("activityId", activity.id)
            .get()
            .addOnSuccessListener { documents ->

                val allCompleted = documents.all { it.getBoolean("isCompleted") == true }
                val wasCompleted = holder.completionCheckbox.isChecked

                holder.completionCheckbox.isChecked = allCompleted

                // Se tutte le sotto-attività sono completate e prima non lo era
                if (allCompleted && !wasCompleted) {
                    val updates = hashMapOf<String, Any>(
                        "isCompleted" to true,
                        "endTime" to com.google.firebase.Timestamp.now()
                    )

                    db.collection("activities")
                        .document(activity.id)
                        .update(updates)
                        .addOnSuccessListener {
                            // Log per debug
                            println("Attività $activity.id segnata come completata")
                        }
                        .addOnFailureListener { e ->
                            println("Errore nell'aggiornare l'attività: ${e.message}")
                        }
                }
            }
    }

    override fun getItemCount(): Int = activities.size

    fun submitList(newActivities: List<Activity>) {
        activities = newActivities
        notifyDataSetChanged()
    }

    private fun showCommentDialog(
        hostActivity: AppCompatActivity,
        title: String,
        comment: String?,
        imageUrl: String?
    ) {
        val v = LayoutInflater.from(hostActivity).inflate(R.layout.dialog_view_comment, null)

        val tvTitle = v.findViewById<TextView>(R.id.tvDialogTitle)
        val tvComment = v.findViewById<TextView>(R.id.tvDialogComment)
        val btnOpenImage = v.findViewById<android.widget.Button>(R.id.btnOpenImage)

        tvTitle.text = hostActivity.getString(R.string.caregiver_comment_title)
        tvComment.text = if (!comment.isNullOrBlank())
            comment
        else
            hostActivity.getString(R.string.no_comment_available)

        if (!imageUrl.isNullOrBlank()) {
            btnOpenImage.visibility = View.VISIBLE
            btnOpenImage.setOnClickListener {
                val i = Intent(hostActivity, FullscreenImageActivity::class.java)
                i.putExtra("imageUrl", imageUrl)
                hostActivity.startActivity(i)
            }
        } else {
            btnOpenImage.visibility = View.GONE
        }

        AlertDialog.Builder(hostActivity)
            .setView(v)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }
}