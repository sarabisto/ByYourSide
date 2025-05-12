package com.project.byyourside

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

class CaregiverAdapter(
    private val caregivers: List<Caregiver>,
    private val onClick: (Caregiver) -> Unit
) : RecyclerView.Adapter<CaregiverAdapter.ViewHolder>() {

    private var selectedPosition: Int = RecyclerView.NO_POSITION

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val nameText: TextView = view.findViewById(R.id.nameText)
        private val emailText: TextView = view.findViewById(R.id.emailText)

        fun bind(caregiver: Caregiver, isSelected: Boolean) {
            nameText.text = "${caregiver.name} ${caregiver.surname}"
            emailText.text = caregiver.email

            // Sfondo selezionato o trasparente
            itemView.setBackgroundColor(
                if (isSelected)
                    ContextCompat.getColor(itemView.context, R.color.green) // cambia colore se vuoi
                else
                    Color.TRANSPARENT
            )

            itemView.setOnClickListener {
                val previousPosition = selectedPosition
                selectedPosition = adapterPosition
                notifyItemChanged(previousPosition)
                notifyItemChanged(selectedPosition)
                onClick(caregiver)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_caregiver, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(caregivers[position], position == selectedPosition)
    }

    override fun getItemCount(): Int = caregivers.size
}