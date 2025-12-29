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

/**
 * Adapter per la visualizzazione e la selezione di un Caregiver da una lista.
 *
 * Implementa una logica di **Selezione Singola**:
 * l'utente può selezionare un solo caregiver alla volta. Quando viene selezionato un nuovo elemento,
 * la selezione precedente viene automaticamente rimossa.
 *
 * @property onClick Callback invocata quando l'utente clicca su un caregiver. Restituisce l'oggetto [Caregiver] selezionato.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class CaregiverAdapter(
    private val onClick: (Caregiver) -> Unit
) : ListAdapter<Caregiver, CaregiverAdapter.ViewHolder>(DIFF_CALLBACK) {

    private var selectedPosition: Int = RecyclerView.NO_POSITION

    /**
     * ViewHolder che gestisce la visualizzazione del singolo Caregiver.
     * Gestisce anche il cambio di colore di sfondo per indicare lo stato di selezione.
     */
    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val nameText: TextView = view.findViewById(R.id.nameText)
        private val emailText: TextView = view.findViewById(R.id.emailText)

        /**
         * Collega i dati e gestisce la logica di click per la selezione singola.
         *
         * Quando un elemento viene cliccato:
         * 1. Viene salvata la posizione precedente.
         * 2. La nuova posizione diventa `selectedPosition`.
         * 3. Viene notificato all'adapter di ridisegnare sia la vecchia riga (per deselezionarla)
         * sia la nuova riga (per selezionarla).
         *
         * @param caregiver L'oggetto Caregiver da visualizzare.
         * @param isSelected `true` se questo elemento corrisponde a [selectedPosition], `false` altrimenti.
         */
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

    /**
     * Crea una nuova istanza di [ViewHolder].
     *
     * @param parent Il ViewGroup genitore.
     * @param viewType
     * @return Un nuovo ViewHolder con il layout `item_caregiver`.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_caregiver, parent, false)
        return ViewHolder(view)
    }

    /**
     * Esegue il binding verificando se la posizione attuale corrisponde a quella selezionata.
     */
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), position == selectedPosition)
    }

    /**
     * Oggetto Companion per la configurazione di [DiffUtil].
     * Aggiorna solo gli elementi che sono effettivamente cambiati.
     */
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