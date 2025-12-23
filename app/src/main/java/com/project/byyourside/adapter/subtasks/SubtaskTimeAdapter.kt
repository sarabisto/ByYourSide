package com.project.byyourside.adapter.subtasks

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.util.TimeUtils
import com.project.byyourside.ui.activities.detail.ActivityDetailActivity.SubtaskRow

class SubtaskTimeAdapter :
    ListAdapter<SubtaskRow, SubtaskTimeAdapter.VH>(DIFF_CALLBACK) {
    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        private val title: TextView = v.findViewById(R.id.tvSubtaskTitle)
        private val time: TextView = v.findViewById(R.id.tvSubtaskTime)
        fun bind(row: SubtaskRow) {
            title.text = row.title
            time.text = TimeUtils.formatDuration(row.durationMs)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_subtask_time, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<SubtaskRow>() {
            override fun areItemsTheSame(oldItem: SubtaskRow,  newItem: SubtaskRow): Boolean {
                return oldItem.title == newItem.title && oldItem.durationMs == newItem.durationMs
            }
            override fun areContentsTheSame(oldItem: SubtaskRow, newItem: SubtaskRow): Boolean  {
                return oldItem == newItem
            }
        }
    }
}