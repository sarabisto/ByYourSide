package com.project.byyourside

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class CompletedActivitiesAdapter(
    private val onRateClick: (CompletedActivityUI) -> Unit // <— AGGIUNTA
) : ListAdapter<CompletedActivityUI, CompletedActivitiesAdapter.VH>(
    object : DiffUtil.ItemCallback<CompletedActivityUI>() {
        override fun areItemsTheSame(oldItem: CompletedActivityUI, newItem: CompletedActivityUI) =
            // se c’è l’id usiamo quello, altrimenti fallback al confronto precedente
            when {
                !oldItem.id.isNullOrBlank() && !newItem.id.isNullOrBlank() ->
                    oldItem.id == newItem.id
                else ->
                    oldItem.title == newItem.title && oldItem.start == newItem.start && oldItem.end == newItem.end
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

        holder.tvStart.text = "Inizio: ${formatDateTime(item.start)}"
        holder.tvEnd.text   = "Fine: ${formatDateTime(item.end)}"
        holder.tvDuration.text = "Durata: ${formatDuration(item.durationMillis)}"

        // **NUOVO**: click sulla card → chiamo il callback per aprire il dialog di rating/commento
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