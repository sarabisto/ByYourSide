package com.project.byyourside.adapter.alarm

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.model.Alarm

class AlarmsAdapter(
    private val onAlarmToggle: (Alarm, Boolean) -> Unit,
    private val onAlarmEdit: (Alarm) -> Unit,
    private val onAlarmDelete: (Alarm) -> Unit
) : ListAdapter<Alarm, AlarmsAdapter.AlarmViewHolder>(DIFF_CALLBACK) {

    class AlarmViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val textViewTitle: TextView = view.findViewById(R.id.textViewTitle)
        val textViewBody: TextView = view.findViewById(R.id.textViewBody)
        val textViewDateTime: TextView = view.findViewById(R.id.textViewDateTime)
        val textViewRepeat: TextView = view.findViewById(R.id.textViewRepeat)
        val switchEnabled: SwitchCompat = view.findViewById(R.id.switchEnabled)
        val buttonEdit: ImageButton = view.findViewById(R.id.buttonEdit)
        val buttonDelete: ImageButton = view.findViewById(R.id.buttonDelete)
        val cardView: CardView = view.findViewById(R.id.cardViewAlarm)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlarmViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_alarm, parent, false)
        return AlarmViewHolder(view)
    }

    override fun onBindViewHolder(holder: AlarmViewHolder, position: Int) {
        val alarm = getItem(position)
        val context = holder.itemView.context

        holder.textViewTitle.text = alarm.title
        holder.textViewBody.text = alarm.body
        holder.textViewBody.visibility = if (alarm.body.isEmpty()) View.GONE else View.VISIBLE

        // Formatta data e ora
        val dateTime = "${alarm.scheduledDate} , ${alarm.alarmTime}"
        holder.textViewDateTime.text = dateTime

        // Gestione ripetizioni
        if (alarm.repeatDays.isNotEmpty()) {
            holder.textViewRepeat.visibility = View.VISIBLE
            val daysText = formatRepeatDays(context, alarm.repeatDays)
            holder.textViewRepeat.text = context.getString(R.string.alarm_repeats_format, daysText)
        } else {
            holder.textViewRepeat.visibility = View.GONE
        }

        // Gestione Switch
        holder.switchEnabled.setOnCheckedChangeListener(null)
        holder.switchEnabled.isChecked = alarm.isEnabled

        holder.switchEnabled.setOnCheckedChangeListener { _, isChecked ->
            onAlarmToggle(alarm, isChecked)
        }

        // --- Click Listeners ---
        holder.buttonEdit.setOnClickListener { onAlarmEdit(alarm) }
        holder.buttonDelete.setOnClickListener { onAlarmDelete(alarm) }
        holder.cardView.setOnClickListener { onAlarmEdit(alarm) }
    }

    private fun formatRepeatDays(context: Context, days: List<Long>): String {
        // array preso da resources, così è traducibile
        val dayNames = context.resources
            .getStringArray(R.array.alarm_repeat_days_short)

        return days.map { it.toInt() }
            .sorted()
            .joinToString(", ") { day ->
                dayNames.getOrNull(day - 1) ?: day.toString()
            }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Alarm>() {
            override fun areItemsTheSame(oldItem: Alarm, newItem: Alarm): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: Alarm, newItem: Alarm): Boolean {
                return oldItem == newItem
            }

        }
    }
}