package com.project.byyourside.adapter.activity

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.ui.activities.status.OngoingActivityUi

class OngoingActivitiesAdapter :
    ListAdapter<OngoingActivityUi, OngoingActivitiesAdapter.VH>(Diff) {

    object Diff : DiffUtil.ItemCallback<OngoingActivityUi>() {
        override fun areItemsTheSame(a: OngoingActivityUi, b: OngoingActivityUi) = a.id == b.id
        override fun areContentsTheSame(a: OngoingActivityUi, b: OngoingActivityUi) = a == b
    }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvTitle: TextView = v.findViewById(R.id.tvTitle)
        val tvDeadline: TextView = v.findViewById(R.id.tvDeadline)
        val tvNoDate: TextView = v.findViewById(R.id.tvNoDate)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_ongoing_activity, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val item = getItem(position)
        h.tvTitle.text = item.title
        if (item.deadline.isNullOrBlank()) {
            h.tvNoDate.visibility = View.VISIBLE
            h.tvDeadline.visibility = View.GONE
        } else {
            h.tvNoDate.visibility = View.GONE
            h.tvDeadline.visibility = View.VISIBLE
            h.tvDeadline.text = item.deadline
        }
    }
}