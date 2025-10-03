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

/**
 * Mostra le attività ASSEGNATE (non ancora completate).
 * Campi visualizzati: titolo, descrizione (se presente), inizio (data/ora).
 *
 * NOTE: questo adapter presuppone che AssignedActivityUI abbia:
 *   - title: String
 *   - description: String?
 *   - start: Date?
 */
class AssignedActivitiesAdapter :
    ListAdapter<AssignedActivityUI, AssignedActivitiesAdapter.VH>(
        object : DiffUtil.ItemCallback<AssignedActivityUI>() {
            override fun areItemsTheSame(oldItem: AssignedActivityUI, newItem: AssignedActivityUI): Boolean =
                oldItem.title == newItem.title && oldItem.start == newItem.start

            override fun areContentsTheSame(oldItem: AssignedActivityUI, newItem: AssignedActivityUI): Boolean =
                oldItem == newItem
        }
    ) {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvTitle: TextView = v.findViewById(R.id.tvCompletedTitle)
        val tvDesc: TextView = v.findViewById(R.id.tvCompletedDescription)
        val tvStart: TextView = v.findViewById(R.id.tvStartTime)
        // Riutilizziamo lo stesso layout delle “completate”.
        // Lasciamo invisibili i campi che qui non usiamo.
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

        // Titolo
        holder.tvTitle.text = item.title

        // Descrizione (solo se non vuota)
        val desc = item.description?.trim()
        if (desc.isNullOrEmpty()) {
            holder.tvDesc.visibility = View.GONE
        } else {
            holder.tvDesc.visibility = View.VISIBLE
            holder.tvDesc.text = desc
        }

        // Inizio (formattato)
        holder.tvStart.text = "Inizio: ${formatDateTime(item.start)}"

        // Nascosti perché in questa lista non servono
        holder.tvEnd.visibility = View.GONE
        holder.tvDuration.visibility = View.GONE
    }

    private fun formatDateTime(date: Date?): String {
        if (date == null) return "-"
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        return fmt.format(date)
    }
}