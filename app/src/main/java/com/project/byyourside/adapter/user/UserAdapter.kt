package com.project.byyourside.adapter.user

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.ListAdapter
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.model.User

/**
 * Adapter per la visualizzazione e la selezione di un singolo Utente da una lista.
 *
 * Simile al [CaregiverAdapter], implementa una logica di **Selezione Singola**:
 * cliccando su un utente, questo viene evidenziato e la selezione precedente viene rimossa.
 *
 * @property onClick Callback invocata quando l'utente clicca sulla riga. Restituisce l'oggetto [User] selezionato.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class UserAdapter(
    private val onClick: (User) -> Unit
) : ListAdapter<User, UserAdapter.ViewHolder>(DIFF_CALLBACK) {
    private var selectedPosition = RecyclerView.NO_POSITION

    /**
     * ViewHolder che gestisce il layout della riga utente.
     */
    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val nameText: TextView = view.findViewById(R.id.nameText)
        private val emailText: TextView = view.findViewById(R.id.emailText)

        /**
         * Effettua il binding dei dati e aggiorna lo stato visivo della selezione.
         *
         * @param user L'oggetto Utente da visualizzare.
         * @param isSelected `true` se l'indice corrente corrisponde a [selectedPosition].
         */
        fun bind(user: User, isSelected: Boolean) {
            nameText.text = itemView.context.getString(R.string.full_name_format,user.name,user.surname)
            emailText.text = user.email

            itemView.setBackgroundColor(
                if (isSelected)
                    ContextCompat.getColor(itemView.context, R.color.green)
                else
                    Color.TRANSPARENT
            )

            itemView.setOnClickListener {
                val previousPosition = selectedPosition
                selectedPosition = bindingAdapterPosition
                notifyItemChanged(previousPosition)
                notifyItemChanged(selectedPosition)
                onClick(user)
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
     * Gestisce il binding logico della UI.
     */
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), position == selectedPosition)
    }

    /**
     * Oggetto Companion per la configurazione di [DiffUtil].
     * Aggiorna solo gli elementi che sono effettivamente cambiati.
     */
    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<User>(){
            override fun areItemsTheSame(oldItem: User, newItem: User): Boolean {
                return oldItem.email == newItem.email
            }

            override fun areContentsTheSame(oldItem: User, newItem: User): Boolean {
                return oldItem == newItem
            }
        }
    }
}