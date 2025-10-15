package com.project.byyourside

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class PendingAlarmsAdapter(
    private val onTimeClick: (Activity, String) -> Unit
) : ListAdapter<Activity, PendingAlarmsAdapter.ViewHolder>(ActivityDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_pending_alarm, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val activity = getItem(position)
        holder.bind(activity, onTimeClick)
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val textTitle: TextView = itemView.findViewById(R.id.textActivityTitle)
        private val textDate: TextView = itemView.findViewById(R.id.textActivityDate)
        private val textTime: TextView = itemView.findViewById(R.id.textAlarmTime)

        fun bind(activity: Activity, onTimeClick: (Activity, String) -> Unit) {
            textTitle.text = activity.title
            textDate.text = activity.scheduledDate ?: "Data non specificata"
            textTime.text = activity.alarmTime

            textTime.setOnClickListener {
                onTimeClick(activity, activity.alarmTime)
            }
        }
    }
}

class ActivityDiffCallback : DiffUtil.ItemCallback<Activity>() {
    override fun areItemsTheSame(oldItem: Activity, newItem: Activity): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: Activity, newItem: Activity): Boolean {
        return oldItem == newItem
    }
}