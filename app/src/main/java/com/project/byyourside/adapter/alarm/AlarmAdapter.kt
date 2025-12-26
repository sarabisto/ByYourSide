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


/**
 * Adapter per la visualizzazione e gestione della lista degli allarmi/promemoria.
 *
 * Gestisce l'interfaccia utente per ogni singolo allarme, permettendo di:
 * - Attivare/disattivare l'allarme tramite uno switch.
 * - Modificare o eliminare un allarme esistente.
 * - Visualizzare i dettagli di ripetizione settimanale.
 *
 * @property onAlarmToggle Callback invocata quando l'utente cambia lo stato dello switch (attivo/disattivo).
 * Restituisce l'oggetto [Alarm] e il nuovo stato booleano.
 * @property onAlarmEdit Callback invocata quando l'utente clicca per modificare l'allarme.
 * @property onAlarmDelete Callback invocata quando l'utente clicca per eliminare l'allarme.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */

class AlarmsAdapter(
    private val onAlarmToggle: (Alarm, Boolean) -> Unit,
    private val onAlarmEdit: (Alarm) -> Unit,
    private val onAlarmDelete: (Alarm) -> Unit
) : ListAdapter<Alarm, AlarmsAdapter.AlarmViewHolder>(DIFF_CALLBACK) {

    /**
     * ViewHolder che mantiene i riferimenti alle viste del layout `item_alarm`.
     */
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

    /**
     * Crea una nuova istanza di [AlarmViewHolder].
     *
     * @param parent Il ViewGroup genitore.
     * @param viewType Il tipo di vista.
     * @return Un nuovo AlarmViewHolder.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlarmViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_alarm, parent, false)
        return AlarmViewHolder(view)
    }

    /**
     * Collega i dati dell'allarme alla vista.
     *
     * @param holder Il ViewHolder.
     * @param position La posizione nella lista.
     */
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

        // bottoni
        holder.buttonEdit.setOnClickListener { onAlarmEdit(alarm) }
        holder.buttonDelete.setOnClickListener { onAlarmDelete(alarm) }
        holder.cardView.setOnClickListener { onAlarmEdit(alarm) }
    }

    /**
     * Converte una lista di indici numerici (giorni) in una stringa leggibile localizzata.
     *
     * Utilizza l'array di risorse `R.array.alarm_repeat_days_short` per ottenere i nomi brevi dei giorni
     * (es. "Lun", "Mar") in base alla lingua del dispositivo.
     *
     * @param context Il contesto per accedere alle risorse.
     * @param days Lista di Long rappresentanti i giorni della settimana (es. 1 per Lunedì).
     * @return Una stringa formattata separata da virgole (es. "Lun, Mer, Ven").
     */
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

    /**
     * Oggetto Companion per gestire il confronto tra elementi della lista tramite DiffUtil.
     * Aggiorna solo gli elementi modificati.
     */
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