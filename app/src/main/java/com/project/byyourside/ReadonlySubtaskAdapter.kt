package com.project.byyourside

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ReadonlySubtaskAdapter :
    RecyclerView.Adapter<ReadonlySubtaskAdapter.VH>() {

    private var data: List<SubActivity> = emptyList()

    fun submitList(list: List<SubActivity>) {
        data = list
        notifyDataSetChanged()
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView? = v.findViewById(R.id.subtaskDescription)
        val checkbox: CheckBox? = v.findViewById(R.id.subtaskCheckbox)
        val img: ImageView = v.findViewById(R.id.subtaskImageIcon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_subtasks, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val sub = data[position]
        h.title?.text = sub.title
        h.checkbox?.apply {
            isChecked = sub.isCompleted
            isEnabled = false        // sola lettura
            isClickable = false
        }
        if (!sub.imageUrl.isNullOrEmpty()) {
            h.img.visibility = View.VISIBLE
            h.img.setOnClickListener {
                val ctx = it.context
                ctx.startActivity(Intent(ctx, FullscreenImageActivity::class.java).apply {
                    putExtra("imageUrl", sub.imageUrl)
                })
            }
        } else {
            h.img.visibility = View.GONE
        }
    }

    override fun getItemCount(): Int = data.size
}