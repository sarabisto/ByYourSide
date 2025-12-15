package com.project.byyourside.adapter.activity

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.model.Activity
import com.project.byyourside.ui.activities.detail.FullscreenImageActivity
import com.project.byyourside.ui.subtasks.SubtaskDialogFragment
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ActivityAdapter(private val isUser: Boolean) : RecyclerView.Adapter<ActivityAdapter.ActivityViewHolder>() {

    private var activities: List<Activity> = emptyList()

    inner class ActivityViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tvTitle)
        val description: TextView = view.findViewById(R.id.tvDescription)
        val time: TextView = view.findViewById(R.id.tvStartTime)
        val scheduledDate: TextView = view.findViewById(R.id.tvScheduledDate)
        val separator: View = view.findViewById(R.id.separator)
        val completionCheckbox: CheckBox = view.findViewById(R.id.activityCompletionCheckbox)
        val imageIcon: ImageView = view.findViewById(R.id.activityImageIcon)
        val commentBubble: ImageView = view.findViewById(R.id.commentBubbleIcon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ActivityViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_activity, parent, false)
        return ActivityViewHolder(view)
    }

    override fun onBindViewHolder(holder: ActivityViewHolder, position: Int) {
        val activity = activities[position]
        val context = holder.itemView.context

        // Titolo e descrizione
        holder.title.text = activity.title
        holder.description.text = activity.description
        holder.time.text = context.getString(R.string.activity_time_format,activity.startTime)
        if(!isUser){
            holder.scheduledDate.visibility = View.VISIBLE
            holder.scheduledDate.text = context.getString(R.string.activity_date_format,activity.scheduledDate)
        }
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

        // gestione commenti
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

        if(isUser) {
            holder.completionCheckbox.isEnabled = false
            holder.completionCheckbox.buttonTintList =
                ContextCompat.getColorStateList(holder.itemView.context, R.color.checkbox_tint)
            holder.completionCheckbox.isChecked = activity.isCompleted
        }else{
            holder.completionCheckbox.visibility = View.GONE
        }

        val canOpen = if(isUser){
            isActivityUnlockable(activity.scheduledDate, activity.startTime)
        }else {
            true
        }
        holder.itemView.alpha = if (canOpen) 1.0f else 0.5f
        holder.itemView.setOnClickListener {
            if (canOpen) {
                val dialog = SubtaskDialogFragment(activity.id, isUser) { }
                dialog.show(
                    (holder.itemView.context as AppCompatActivity).supportFragmentManager,
                    "SubtaskDialogFragment"
                )
            } else {
                Toast.makeText(context, context.getString(R.string.activity_not_available), Toast.LENGTH_SHORT).show()            }
        }
    }

    override fun getItemCount(): Int = activities.size

    fun submitList(newActivities: List<Activity>) {
        activities = newActivities
        notifyDataSetChanged()
    }

    private fun isActivityUnlockable(scheduledDate: String?, startTime: String?): Boolean {
        if (scheduledDate.isNullOrEmpty() || startTime.isNullOrEmpty()) return false

        return try {
            // Formato combinato: "20/05/2024 14:30"
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val dateString = "$scheduledDate $startTime"

            val activityTime = sdf.parse(dateString)
            val currentTime = Calendar.getInstance().time

            activityTime != null && (activityTime.before(currentTime) || activityTime == currentTime)

        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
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