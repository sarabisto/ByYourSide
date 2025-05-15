import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.Day
import com.project.byyourside.R

class DayAdapter(
    private var days: List<Day>,
    private val onDaySelected: (Int) -> Unit
) : RecyclerView.Adapter<DayAdapter.DayViewHolder>() {

    private var selectedPosition = days.indexOfFirst { it.isSelected }

    inner class DayViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val dayNumber: TextView = view.findViewById(R.id.dayNumber)
        val dayLetter: TextView = view.findViewById(R.id.dayLetter)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_day, parent, false)
        return DayViewHolder(view)
    }

    override fun onBindViewHolder(holder: DayViewHolder, position: Int) {
        val day = days[position]
        with(holder) {
            dayNumber.text = day.dayNumber
            dayLetter.text = day.dayLetter
            itemView.setBackgroundResource(
                if(day.isSelected) R.drawable.bg_day_selected
                else R.drawable.bg_day_default
            )
            holder.dayNumber.setTextColor(Color.BLACK)
            holder.dayLetter.setTextColor(Color.BLACK)

            itemView.setOnClickListener {
                handleDaySelection(position)
            }
        }
    }

    private fun handleDaySelection(newPosition: Int) {
        if (selectedPosition != newPosition) {
            // Copia la lista in una mutabile
            val mutableDays = days.toMutableList()

            // Deseleziona il precedente
            if (selectedPosition in mutableDays.indices) {
                val oldDay = mutableDays[selectedPosition]
                mutableDays[selectedPosition] = oldDay.copy(isSelected = false)
            }

            // Seleziona il nuovo
            val newDay = mutableDays[newPosition]
            mutableDays[newPosition] = newDay.copy(isSelected = true)

            // Aggiorna lista e stato
            days = mutableDays
            val oldPosition = selectedPosition
            selectedPosition = newPosition

            notifyItemChanged(oldPosition)
            notifyItemChanged(newPosition)

            onDaySelected(newPosition)
        }
    }

    override fun getItemCount() = days.size

    fun selectDay(index: Int) {
        handleDaySelection(index)
    }

    fun updateDays(newDays: List<Day>) {
        days = newDays
        selectedPosition = days.indexOfFirst { it.isSelected }
        notifyDataSetChanged()
    }
}