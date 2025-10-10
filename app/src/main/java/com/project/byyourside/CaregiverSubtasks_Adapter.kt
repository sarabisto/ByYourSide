package com.project.byyourside

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class CaregiverSubtasksAdapter(
    private val onCommentClick: (SubtaskUI) -> Unit,
    private val onViewCommentClick: (SubtaskUI) -> Unit,
    private val onViewImageClick: (String) -> Unit
) : ListAdapter<SubtaskUI, CaregiverSubtasksAdapter.VH>(DIFF) {

    object DIFF : DiffUtil.ItemCallback<SubtaskUI>() {
        override fun areItemsTheSame(o: SubtaskUI, n: SubtaskUI) = o.id == n.id
        override fun areContentsTheSame(o: SubtaskUI, n: SubtaskUI) = o == n
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvTitle: TextView = v.findViewById(R.id.tvTitle)
        val ivBubble: ImageView = v.findViewById(R.id.ivBubble)
        val btnComment: TextView = v.findViewById(R.id.btnComment)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_subtask_caregiver, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, pos: Int) {
        val row = getItem(pos)

        // Titolo
        h.tvTitle.text = row.title


        // Bolla: visibile solo se esiste un commento o immagine del commento
        val hasCaregiverComment = !row.caregiverComment.isNullOrBlank() ||
                !row.caregiverCommentImageUrl.isNullOrBlank()
        h.ivBubble.visibility = if (hasCaregiverComment) View.VISIBLE else View.GONE
        h.ivBubble.setOnClickListener {
            onViewCommentClick(row) // dialog di sola lettura
        }

        // Pulsante commento: inserisci/modifica commento
        h.btnComment.setOnClickListener {
            onCommentClick(row) // dialog di editing (testo + immagine opz.)
        }

        // Evita che il click sulla card apra altro
        h.itemView.setOnClickListener(null)
    }

}