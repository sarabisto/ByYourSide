package com.project.byyourside.adapter.activity

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.project.byyourside.R
import com.project.byyourside.model.Activity
import com.project.byyourside.ui.activities.detail.FullscreenImageActivity
import com.project.byyourside.ui.subtasks.SubtaskDialogFragment
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ActivityAdapter(private val isUser: Boolean) : RecyclerView.Adapter<ActivityAdapter.ActivityViewHolder>() {

    private var activities: List<Activity> = emptyList()
    private var status: String = " "

    inner class ActivityViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tvTitle)
        val description: TextView = view.findViewById(R.id.tvDescription)
        val time: TextView = view.findViewById(R.id.tvStartTime)
        val scheduledDate: TextView = view.findViewById(R.id.tvScheduledDate)
        val separator: View = view.findViewById(R.id.separator)
        val completionCheckbox: CheckBox = view.findViewById(R.id.activityCompletionCheckbox)
        val imageIcon: ImageView = view.findViewById(R.id.activityImageIcon)
        val commentBubble: ImageView = view.findViewById(R.id.commentBubbleIcon)
        val caregiverActions: LinearLayout = view.findViewById(R.id.layoutCaregiverActions)
        val btnRateAct: MaterialButton = view.findViewById(R.id.btnRateAct)
        val layoutRatingDisplay: LinearLayout = view.findViewById(R.id.layoutRatingDisplay)
        val ratingBarDisplay: android.widget.RatingBar = view.findViewById(R.id.ratingBarDisplay)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ActivityViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_activity, parent, false)
        return ActivityViewHolder(view)
    }

    override fun onBindViewHolder(holder: ActivityViewHolder, position: Int) {
        val activity = activities[position]
        val context = holder.itemView.context

        holder.title.text = activity.title
        holder.description.text = activity.description
        holder.time.text = context.getString(R.string.activity_time_format,activity.startTime)
        holder.scheduledDate.visibility = View.VISIBLE
        holder.scheduledDate.text = context.getString(R.string.activity_date_format,activity.scheduledDate)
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

        val rating = activity.caregiverRating ?: 0

        if(isUser && status != "completed") {
            holder.completionCheckbox.isEnabled = false
            holder.completionCheckbox.buttonTintList =
                ContextCompat.getColorStateList(holder.itemView.context, R.color.checkbox_tint)
            holder.completionCheckbox.isChecked = activity.isCompleted
        }else{
            holder.completionCheckbox.visibility = View.GONE
            if(rating>0){
                holder.layoutRatingDisplay.visibility = View.VISIBLE
                holder.ratingBarDisplay.rating = rating.toFloat()
                holder.layoutRatingDisplay.setOnClickListener {
                    showCommentDialog(
                        hostActivity = holder.itemView.context as AppCompatActivity,
                        title = activity.title,
                        comment = activity.caregiverActivityComment,
                        imageUrl = null
                    )
                }
            }
        }
        val alreadyRated = (activity.caregiverRating ?: 0) > 0

        if (!isUser && activity.isCompleted && !alreadyRated) {
            holder.caregiverActions.visibility = View.VISIBLE

            holder.btnRateAct.setOnClickListener {
                showRateActivityDialog(
                    holder.itemView.context as AppCompatActivity, activity, position
                )
            }
        } else {
            holder.caregiverActions.visibility = View.GONE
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

    fun submitList(newActivities: List<Activity>, status: String) {
        activities = newActivities
        this.status = status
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

    private fun showRateActivityDialog(
        host: AppCompatActivity,
        activity: Activity,
        position: Int

    ) {
        val v = LayoutInflater.from(host)
            .inflate(R.layout.dialog_rate_activity, null)

        val ratingBar = v.findViewById<android.widget.RatingBar>(R.id.ratingBar)
        val etComment = v.findViewById<android.widget.EditText>(R.id.etComment)

        ratingBar.rating = (activity.caregiverRating ?: 0).toFloat()
        etComment.setText(activity.caregiverActivityComment ?: "")

        val dialog = AlertDialog.Builder(host)
            .setView(v)
            .create()

        v.findViewById<android.widget.Button>(R.id.btnSubmit).setOnClickListener {
            val rating = ratingBar.rating.toInt()
            val comment = etComment.text.toString().trim()

            if (rating == 0) {
                Toast.makeText(host, host.getString(R.string.insert_rating), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("activities")
                .document(activity.id)
                .update(
                    mapOf(
                        "caregiverRating" to rating,
                        "caregiverActivityComment" to comment
                    )
                )
                .addOnSuccessListener {
                    Toast.makeText(host, host.getString(R.string.rating_saved), Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("activities").document(activity.id).get()
                        .addOnSuccessListener { docSnapshot ->
                            val targetUserId = docSnapshot.getString("userId")

                            if (targetUserId != null) {
                                val payload = hashMapOf<String, Any>(
                                    "type" to "caregiver_activity_rating",
                                    "userId" to targetUserId,
                                    "activityId" to activity.id,
                                    "activity_titolo" to activity.title,
                                    "caregiver_rating" to rating,
                                    "caregiver_comment" to comment,
                                    "read" to false,
                                    "timestamp" to com.google.firebase.Timestamp.now()
                                )

                                db.collection("notifications").add(payload)
                            }
                        }
                    val updatedList = activities.toMutableList()
                    updatedList[position] = updatedList[position].copy(
                        caregiverRating = rating,
                        caregiverActivityComment = comment
                    )
                    activities = updatedList
                    notifyItemChanged(position)
                }
                .addOnFailureListener {
                    Toast.makeText(host, host.getString(R.string.error_saving), Toast.LENGTH_SHORT).show()
                }
        }

        dialog.show()
    }
}