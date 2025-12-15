package com.project.byyourside.adapter.activity

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.CaregiverSubtasksCommentsActivity
import com.project.byyourside.R
import com.project.byyourside.model.AssignedActivityUI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


class AssignedActivitiesAdapter(
    private val onItemClick: (AssignedActivityUI) -> Unit
) : ListAdapter<AssignedActivityUI, AssignedActivitiesAdapter.VH>(
    object : DiffUtil.ItemCallback<AssignedActivityUI>() {
        override fun areItemsTheSame(oldItem: AssignedActivityUI, newItem: AssignedActivityUI) =
            when {
                !oldItem.id.isNullOrBlank() && !newItem.id.isNullOrBlank() -> oldItem.id == newItem.id
                else -> oldItem.title == newItem.title && oldItem.start == newItem.start
            }
        override fun areContentsTheSame(oldItem: AssignedActivityUI, newItem: AssignedActivityUI) =
            oldItem == newItem
    }
) {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvTitle: TextView = v.findViewById(R.id.tvAssignedTitle)
        val tvDesc: TextView = v.findViewById(R.id.tvAssignedDescription)
        val tvStart: TextView = v.findViewById(R.id.tvAssignedStart)
        val ivCommentBadge: ImageView = v.findViewById(R.id.ivCommentBadge)
        // link “Vai a sotto-attività” nel layout item_assigned_activity.xml
        val tvOpenSubtasks: TextView? = v.findViewById(R.id.tvOpenSubtasks)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_assigned_activity, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)

        holder.tvTitle.text = item.title

        val desc = item.description?.trim()
        if (desc.isNullOrEmpty()) {
            holder.tvDesc.visibility = View.GONE
        } else {
            holder.tvDesc.visibility = View.VISIBLE
            holder.tvDesc.text = desc
        }

        holder.tvStart.text = holder.itemView.context.getString(R.string.label_start) + " " + formatDateTime(item.start)

        val hasComment = !item.caregiverComment.isNullOrBlank() ||
                !item.caregiverCommentImageUrl.isNullOrBlank()
        holder.ivCommentBadge.visibility = if (hasComment) View.VISIBLE else View.GONE

        // apre il dialog/commento quando tocchi il badge
        holder.ivCommentBadge.setOnClickListener { onItemClick(item) }

        // >>> MODIFICA QUI: apri la pagina con le sotto-attività (con commento/foto)
        holder.tvOpenSubtasks?.setOnClickListener { v ->
            v.context.startActivity(
                Intent(v.context, CaregiverSubtasksCommentsActivity::class.java).apply {
                    putExtra("activityId", item.id)
                    putExtra("activityTitle", item.title)
                }
            )
        }

        // resto invariato
        holder.itemView.setOnClickListener { onItemClick(item) }
    }

    private fun formatDateTime(date: Date?): String {
        if (date == null) return "-"
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        return fmt.format(date)
    }
}