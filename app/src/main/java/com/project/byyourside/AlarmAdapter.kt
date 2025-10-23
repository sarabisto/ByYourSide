package com.project.byyourside

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView

class AlarmsAdapter(
    private var alarms: List<Alarm>,
    private val onAlarmToggle: (Alarm, Boolean) -> Unit,
    private val onAlarmEdit: (Alarm) -> Unit,
    private val onAlarmDelete: (Alarm) -> Unit
) : RecyclerView.Adapter<AlarmsAdapter.AlarmViewHolder>() {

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
        val alarm = alarms[position]

        holder.textViewTitle.text = alarm.title
        holder.textViewBody.text = alarm.body
        holder.textViewBody.visibility = if (alarm.body.isEmpty()) View.GONE else View.VISIBLE

        // Formatta data e ora
        val dateTime = "${alarm.scheduledDate} alle ${alarm.alarmTime}"
        holder.textViewDateTime.text = dateTime

        // Gestione ripetizioni
        if (alarm.repeatDays.isNotEmpty()) {
            holder.textViewRepeat.visibility = View.VISIBLE
            val daysText = formatRepeatDays(alarm.repeatDays)
            holder.textViewRepeat.text = "Ripete: $daysText"
        } else {
            holder.textViewRepeat.visibility = View.GONE
        }

        // Switch stato allarme
        holder.switchEnabled.isChecked = alarm.isEnabled

        // Rimuovi listener precedenti per evitare chiamate multiple
        holder.switchEnabled.setOnCheckedChangeListener(null)
        holder.switchEnabled.isChecked = alarm.isEnabled

        // Imposta nuovi listeners
        holder.switchEnabled.setOnCheckedChangeListener { _, isChecked ->
            onAlarmToggle(alarm, isChecked)
        }

        holder.buttonEdit.setOnClickListener {
            onAlarmEdit(alarm)
        }

        holder.buttonDelete.setOnClickListener {
            onAlarmDelete(alarm)
        }

        // Click sull'intera card per edit
        holder.cardView.setOnClickListener {
            onAlarmEdit(alarm)
        }
    }

    override fun getItemCount() = alarms.size

    fun updateAlarms(newAlarms: List<Alarm>) {
        alarms = newAlarms
        notifyDataSetChanged()
    }

    private fun formatRepeatDays(days: List<Long>): String {
        val dayNames = listOf("Lun", "Mar", "Mer", "Gio", "Ven", "Sab", "Dom")
        return days.map { it.toInt() } // Converti da Long a Int
            .sorted()
            .joinToString(", ") { day ->
                dayNames.getOrNull(day - 1) ?: day.toString()
            }
    }
}