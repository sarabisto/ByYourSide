package com.project.byyourside.adapter.user


import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.model.User
import java.util.Locale

/**
 * Adapter per la visualizzazione di una lista di utenti con stato dei messaggi.
 *
 * Viene utilizzato principalmente nella schermata di selezione utenti per la chat.
 * Oltre ai dati anagrafici, visualizza un **badge di notifica** se sono presenti messaggi non letti
 * provenienti da quell'utente.
 *
 * @property utenti La lista mutabile degli utenti iniziali.
 * @property onClick Callback invocata al click su un utente (passa l'oggetto [User] cliccato).
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class SelezionaUtenteAdapter(
    private val utenti: MutableList<User>,
    private val onClick:(User)-> Unit
) :  RecyclerView.Adapter<SelezionaUtenteAdapter.UserViewHolder>(){

    /**
     * ViewHolder che contiene i riferimenti alle view della riga utente.
     * @property nomeUtente TextView per Nome e Cognome.
     * @property badgeMessaggi TextView (circolare) che mostra il contatore dei messaggi non letti.
     */
    class UserViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val nomeUtente: TextView = view.findViewById(R.id.nomeUtente)
        val badgeMessaggi: TextView = view.findViewById(R.id.badgeMessaggi)
    }

    /**
     * Crea una nuova istanza di [UserViewHolder].
     *
     * @param parent Il ViewGroup genitore.
     * @param viewType
     * @return Un nuovo ViewHolder con il layout `item_user_chat`.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_user_chat, parent, false)
        return UserViewHolder(view)
    }

    /**
     * Collega i dati dell'utente alla vista.
     *
     * Gestisce dinamicamente la visibilità del badge:
     * - Se `unreadMessages > 0`: Il badge diventa VISIBLE e mostra il numero.
     * - Se `unreadMessages == 0`: Il badge diventa GONE (nascosto).
     *
     * @param holder Il ViewHolder da aggiornare.
     * @param position La posizione nella lista.
     */
    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        val utente = utenti[position]
        holder.nomeUtente.text = holder.itemView.context.getString(R.string.full_name_format, utente.name, utente.surname)

        if(utente.unreadMessages > 0){
            holder.badgeMessaggi.visibility = View.VISIBLE
            holder.badgeMessaggi.text = String.format(Locale.getDefault(), "%d", utente.unreadMessages)
        }else {
            holder.badgeMessaggi.visibility = View.GONE
        }

        holder.itemView.setOnClickListener {
            onClick(utente)
        }
    }

    /**
     * Aggiorna un utente esistente o ne inserisce uno nuovo.
     *
     * Cerca nella lista attuale un utente con la stessa email di [updateUser]:
     * 1. **Trovato:** Aggiorna l'oggetto alla posizione specifica e notifica solo quel cambiamento (`notifyItemChanged`).
     * 2. **Non Trovato:** Aggiunge l'utente in coda alla lista e notifica l'inserimento (`notifyItemInserted`).
     *
     * @param updateUser L'oggetto User con i dati aggiornati.
     */
    fun updateUser(updateUser: User) {
        val index = utenti.indexOfFirst { it.email == updateUser.email }
        if (index >= 0) {
            utenti[index] = updateUser
            notifyItemChanged(index)
        }
        else{
            utenti.add(updateUser)
            notifyItemInserted(utenti.size - 1)
        }
    }

    override fun getItemCount(): Int = utenti.size

    /**
     * Rimuove tutti gli elementi dalla lista e notifica l'adapter.
     */
    fun clearAll(){
        val size = utenti.size
        utenti.clear()
        if (size > 0) {
            notifyItemRangeRemoved(0, size)
        }
    }
}
