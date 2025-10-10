package com.project.byyourside

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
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

        holder.tvStart.text = "Inizio: ${formatDateTime(item.start)}"

        val hasComment = !item.caregiverComment.isNullOrBlank() ||
                !item.caregiverCommentImageUrl.isNullOrBlank()
        holder.ivCommentBadge.visibility = if (hasComment) View.VISIBLE else View.GONE

        holder.itemView.setOnClickListener { onItemClick(item) }
        holder.ivCommentBadge.setOnClickListener { onItemClick(item) }
    }

    private fun formatDateTime(date: Date?): String {
        if (date == null) return "-"
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        return fmt.format(date)
    }
}