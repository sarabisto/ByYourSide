package com.project.byyourside.adapter.activity

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import com.project.byyourside.model.CompletedActivityUI

class CompletedActivitiesAdapter(
    private val onRateClick: (CompletedActivityUI) -> Unit
) : ListAdapter<CompletedActivityUI, CompletedActivitiesAdapter.VH>(
    object : DiffUtil.ItemCallback<CompletedActivityUI>() {
        override fun areItemsTheSame(oldItem: CompletedActivityUI, newItem: CompletedActivityUI): Boolean {
            return if (!oldItem.id.isNullOrBlank() && !newItem.id.isNullOrBlank()) {
                oldItem.id == newItem.id
            } else {
                oldItem.title == newItem.title && oldItem.start == newItem.start && oldItem.end == newItem.end
            }
        }

        override fun areContentsTheSame(oldItem: CompletedActivityUI, newItem: CompletedActivityUI) =
            oldItem == newItem
    }
) {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvTitle: TextView = v.findViewById(R.id.tvCompletedTitle)
        val tvDesc: TextView = v.findViewById(R.id.tvCompletedDescription)
        val tvStart: TextView = v.findViewById(R.id.tvStartTime)
        val tvEnd: TextView = v.findViewById(R.id.tvEndTime)
        val tvDuration: TextView = v.findViewById(R.id.tvDuration)
        val iconApproved: ImageView = v.findViewById(R.id.iconApproved)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_completed_activity, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)

        holder.tvTitle.text = item.title
        if (item.description.isNullOrBlank()) {
            holder.tvDesc.visibility = View.GONE
        } else {
            holder.tvDesc.visibility = View.VISIBLE
            holder.tvDesc.text = item.description
        }

        val ctx = holder.itemView.context

        holder.tvStart.text = ctx.getString(R.string.start_time_label) + " " + formatDateTime(item.start)

        holder.tvEnd.text = ctx.getString(R.string.end_time_label) + " " + formatDateTime(item.end)

        holder.tvDuration.text = ctx.getString(R.string.duration_label) + " " + formatDuration(item.durationMillis)

        // Mostra l’icona solo se rating e commento sono presenti
        val hasFeedback = !item.caregiverComment.isNullOrBlank() &&
                (item.caregiverRating != null && item.caregiverRating > 0.0)
        holder.iconApproved.visibility = if (hasFeedback) View.VISIBLE else View.GONE

        // Tap sulla card → dialog valutazione/commento
        holder.itemView.setOnClickListener { onRateClick(item) }
    }

    private fun formatDateTime(date: Date?): String {
        if (date == null) return "-"
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        return fmt.format(date)
    }

    private fun formatDuration(ms: Long?): String {
        if (ms == null || ms < 0) return "-"
        val mins = TimeUnit.MILLISECONDS.toMinutes(ms)
        val hours = mins / 60
        val remMin = mins % 60
        return if (hours > 0) "${hours}h ${remMin}m" else "${remMin}m"
    }
}