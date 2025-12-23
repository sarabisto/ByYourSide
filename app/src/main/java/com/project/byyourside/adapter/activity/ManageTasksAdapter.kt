package com.project.byyourside.adapter.activity

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.model.Activity
import com.project.byyourside.ui.activities.manage.ActivityWithSubs
import com.project.byyourside.model.SubActivity

class ManageTasksAdapter(
    private val onEditActivity: (Activity) -> Unit,
    private val onDeleteActivity: (Activity) -> Unit,
    private val onEditSubtask: (SubActivity) -> Unit,
    private val onDeleteSubtask: (SubActivity) -> Unit,
    private val defaultMode: String // "edit" | "delete" | "both"
) : ListAdapter<ActivityWithSubs, ManageTasksAdapter.GroupVH>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GroupVH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_manage_group, parent, false)
        return GroupVH(v)
    }


    override fun onBindViewHolder(holder: GroupVH, position: Int) {
        holder.bind(getItem(position))
    }

    inner class GroupVH(v: View) : RecyclerView.ViewHolder(v) {
        private val tvTitle: TextView = v.findViewById(R.id.tvActTitle)
        private val btnEditAct: Button = v.findViewById(R.id.btnEditAct)
        private val btnDeleteAct: Button = v.findViewById(R.id.btnDeleteAct)
        private val containerSubs: LinearLayout = v.findViewById(R.id.containerSubs)

        fun bind(group: ActivityWithSubs) {
            val act = group.activity

            // Titolo attività
            tvTitle.text = act.title

            // Visibilità pulsanti in base alla modalità
            when (defaultMode) {
                "edit" -> { btnEditAct.visibility = View.VISIBLE; btnDeleteAct.visibility = View.GONE }
                "delete" -> { btnEditAct.visibility = View.GONE; btnDeleteAct.visibility = View.VISIBLE }
                else -> { btnEditAct.visibility = View.VISIBLE; btnDeleteAct.visibility = View.VISIBLE }
            }

            // Click pulsanti attività
            btnEditAct.setOnClickListener { onEditActivity(act) }
            btnDeleteAct.setOnClickListener { onDeleteActivity(act) }

            // Pulisci contenitore e aggiungi le sotto-attività
            containerSubs.removeAllViews()
            val inflater = LayoutInflater.from(itemView.context)

            group.subtasks.forEach { sub ->
                // infla la riga subtask già esistente
                val row = inflater.inflate(R.layout.item_manage_subtask, containerSubs, false)

                val tv = row.findViewById<TextView>(R.id.tvTitle)
                val bEdit = row.findViewById<Button>(R.id.btnEdit)
                val bDel = row.findViewById<Button>(R.id.btnDelete)

                tv.text = sub.title

                when (defaultMode) {
                    "edit" -> { bEdit.visibility = View.VISIBLE; bDel.visibility = View.GONE }
                    "delete" -> { bEdit.visibility = View.GONE; bDel.visibility = View.VISIBLE }
                    else -> { bEdit.visibility = View.VISIBLE; bDel.visibility = View.VISIBLE }
                }

                bEdit.setOnClickListener { onEditSubtask(sub) }
                bDel.setOnClickListener { onDeleteSubtask(sub) }

                containerSubs.addView(row)
            }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<ActivityWithSubs>() {
            override fun areItemsTheSame(oldItem: ActivityWithSubs, newItem: ActivityWithSubs): Boolean {
                return oldItem.activity.id == newItem.activity.id
            }

            override fun areContentsTheSame(oldItem: ActivityWithSubs, newItem: ActivityWithSubs): Boolean {
                return oldItem == newItem
            }

        }
    }
}