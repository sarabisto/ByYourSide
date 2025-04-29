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
        val cardView: CardView = view.findViewById(R.id.cardView)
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
            dayNumber.text = day.dayNumber  // Usa dayNumber come nella tua classe
            dayLetter.text = day.dayLetter  // Usa dayLetter come nella tua classe

            updateSelectionAppearance(this, day.isSelected)

            cardView.setOnClickListener {
                handleDaySelection(position)
            }
        }
    }

    private fun handleDaySelection(newPosition: Int) {
        if (selectedPosition != newPosition) {
            // Crea una nuova lista con gli stati aggiornati
            days = days.mapIndexed { index, day ->
                day.copy(isSelected = index == newPosition)
            }

            notifyItemChanged(selectedPosition)
            notifyItemChanged(newPosition)
            selectedPosition = newPosition
            onDaySelected(newPosition)
        }
    }

    private fun updateSelectionAppearance(holder: DayViewHolder, isSelected: Boolean) {
        with(holder) {
            val backgroundRes = if (isSelected) R.drawable.bg_day_selected else R.drawable.bg_day_default
            val textColor = if (isSelected) Color.WHITE else Color.BLACK

            cardView.setCardBackgroundColor(cardView.context.getColor(backgroundRes))
            dayNumber.setTextColor(textColor)
            dayLetter.setTextColor(textColor)
        }
    }

    override fun getItemCount() = days.size

    fun updateDays(newDays: List<Day>) {
        days = newDays
        selectedPosition = newDays.indexOfFirst { it.isSelected }
        notifyDataSetChanged()
    }
}