package com.project.byyourside.adapter.user

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.model.Caregiver

class CaregiverAdapter(
    private val onClick: (Caregiver) -> Unit
) : ListAdapter<Caregiver, CaregiverAdapter.ViewHolder>(DIFF_CALLBACK) {

    private var selectedPosition: Int = RecyclerView.NO_POSITION

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val nameText: TextView = view.findViewById(R.id.nameText)
        private val emailText: TextView = view.findViewById(R.id.emailText)

        fun bind(caregiver: Caregiver, isSelected: Boolean) {
            nameText.text = itemView.context.getString(R.string.full_name_format,caregiver.name,caregiver.surname)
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
                selectedPosition = bindingAdapterPosition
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
        holder.bind(getItem(position), position == selectedPosition)
    }

    companion object {
        private val DIFF_CALLBACK = object: DiffUtil.ItemCallback<Caregiver>()
        {
            override fun areItemsTheSame(oldItem: Caregiver, newItem: Caregiver): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: Caregiver, newItem: Caregiver): Boolean {
                return oldItem == newItem
            }
        }
    }
}