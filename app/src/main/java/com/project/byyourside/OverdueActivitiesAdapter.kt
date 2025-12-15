package com.project.byyourside

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.ui.activities.status.OverdueUI
import java.text.SimpleDateFormat
import java.util.*

class OverdueActivitiesAdapter :
    ListAdapter<OverdueUI, OverdueActivitiesAdapter.VH>(
        object : DiffUtil.ItemCallback<OverdueUI>() {
            override fun areItemsTheSame(o: OverdueUI, n: OverdueUI) =
                o.title == n.title && o.scheduledDay == n.scheduledDay
            override fun areContentsTheSame(o: OverdueUI, n: OverdueUI) = o == n
        }
    ) {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvTitle: TextView = v.findViewById(R.id.tvCompletedTitle)
        val tvDesc: TextView = v.findViewById(R.id.tvCompletedDescription)
        val tvStart: TextView = v.findViewById(R.id.tvStartTime)
        val tvEnd: TextView = v.findViewById(R.id.tvEndTime)
        val tvDuration: TextView = v.findViewById(R.id.tvDuration)
    }

    private val dayFmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_completed_activity, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, pos: Int) {
        val it = getItem(pos)
        h.tvTitle.text = it.title

        if (it.description.isNullOrBlank()) {
            h.tvDesc.visibility = View.GONE
        } else {
            h.tvDesc.visibility = View.VISIBLE
            h.tvDesc.text = it.description
        }

        h.tvStart.text = "${h.itemView.context.getString(R.string.overdue_date_label)} ${it.scheduledDay?.let(dayFmt::format) ?: "-"}"
        h.tvEnd.visibility = View.GONE
        h.tvDuration.visibility = View.GONE
    }
}