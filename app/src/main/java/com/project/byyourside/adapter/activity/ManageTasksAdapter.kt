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

/**
 * Adapter per la gestione (modifica/eliminazione) delle attività e delle relative sotto-attività.
 *
 * Questo adapter visualizza una lista a due livelli:
 * 1. L'attività principale ([Activity]).
 * 2. Una lista di sotto-attività ([SubActivity]).
 *
 *
 * @property onEditActivity Callback invocata quando si clicca il tasto modifica dell'attività principale.
 * @property onDeleteActivity Callback invocata quando si clicca il tasto elimina dell'attività principale.
 * @property onEditSubtask Callback invocata quando si clicca il tasto modifica di un subtask.
 * @property onDeleteSubtask Callback invocata quando si clicca il tasto elimina di un subtask.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */

class ManageTasksAdapter(
    private val onEditActivity: (Activity) -> Unit,
    private val onDeleteActivity: (Activity) -> Unit,
    private val onEditSubtask: (SubActivity) -> Unit,
    private val onDeleteSubtask: (SubActivity) -> Unit
) : ListAdapter<ActivityWithSubs, ManageTasksAdapter.GroupVH>(DIFF_CALLBACK) {

    /**
     * Crea il ViewHolder per il gruppo (Attività + lista subtask).
     *
     * @param parent Il ViewGroup genitore.
     * @param viewType Il tipo di vista.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GroupVH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_manage_group, parent, false)
        return GroupVH(v)
    }

    /**
     * Collega i dati del gruppo al ViewHolder.
     *
     * @param holder Il ViewHolder da aggiornare.
     * @param position La posizione nella lista.
     */
    override fun onBindViewHolder(holder: GroupVH, position: Int) {
        holder.bind(getItem(position))
    }

    /**
     * ViewHolder che gestisce la visualizzazione di un'attività e genera dinamicamente le view per i suoi subtask.
     */
    inner class GroupVH(v: View) : RecyclerView.ViewHolder(v) {
        private val tvTitle: TextView = v.findViewById(R.id.tvActTitle)
        private val btnEditAct: Button = v.findViewById(R.id.btnEditAct)
        private val btnDeleteAct: Button = v.findViewById(R.id.btnDeleteAct)
        private val containerSubs: LinearLayout = v.findViewById(R.id.containerSubs)

        /**
         * Effettua il binding dei dati e costruisce l'interfaccia per i subtask.
         *
         * @param group Oggetto contenente l'attività principale e la lista dei suoi subtask.
         */
        fun bind(group: ActivityWithSubs) {
            val act = group.activity

            // Titolo attività
            tvTitle.text = act.title
            //pulsanti
            btnEditAct.visibility = View.VISIBLE
            btnDeleteAct.visibility = View.VISIBLE

            // Click pulsanti attività
            btnEditAct.setOnClickListener { onEditActivity(act) }
            btnDeleteAct.setOnClickListener { onDeleteActivity(act) }

            // Pulisci contenitore e aggiungi le sotto-attività
            containerSubs.removeAllViews()
            val inflater = LayoutInflater.from(itemView.context)

            group.subtasks.forEach { sub ->
                val row = inflater.inflate(R.layout.item_manage_subtask, containerSubs, false)

                val tv = row.findViewById<TextView>(R.id.tvTitle)
                val bEdit = row.findViewById<Button>(R.id.btnEdit)
                val bDel = row.findViewById<Button>(R.id.btnDelete)

                tv.text = sub.title

                bEdit.visibility = View.VISIBLE
                bDel.visibility = View.VISIBLE

                bEdit.setOnClickListener { onEditSubtask(sub) }
                bDel.setOnClickListener { onDeleteSubtask(sub) }

                containerSubs.addView(row)
            }
        }
    }

    /**
     * Oggetto Companion per gestire il confronto tra elementi della lista tramite DiffUtil.
     * Aggiorna solo gli elementi modificati.
     */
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