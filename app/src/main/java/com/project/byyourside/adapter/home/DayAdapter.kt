package com.project.byyourside.adapter.home

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.model.Day
import com.project.byyourside.util.DiffCallback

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
            val mutableDays = days.toMutableList()

            if (selectedPosition in mutableDays.indices) {
                val oldDay = mutableDays[selectedPosition]
                mutableDays[selectedPosition] = oldDay.copy(isSelected = false)
            }

            val newDay = mutableDays[newPosition]
            mutableDays[newPosition] = newDay.copy(isSelected = true)

            selectedPosition = newPosition

            val diffCallback = DiffCallback(
                oldList = days,
                newList = mutableDays,
                areItemsSame = { old, new -> old.fullDate == new.fullDate }
            )
            val diffResult = DiffUtil.calculateDiff(diffCallback)

            days = mutableDays
            diffResult.dispatchUpdatesTo(this)

            onDaySelected(newPosition)
        }
    }


    override fun getItemCount() = days.size

    fun selectDay(index: Int) {
        handleDaySelection(index)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun updateDays(newDays: List<Day>) {
        days = newDays
        selectedPosition = newDays.indexOfFirst { it.isSelected }
        notifyDataSetChanged()
    }
}