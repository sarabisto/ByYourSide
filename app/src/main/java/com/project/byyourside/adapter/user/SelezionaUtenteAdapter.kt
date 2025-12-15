package com.project.byyourside.adapter.user


import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.model.User
import java.util.Locale

class SelezionaUtenteAdapter(
    private val utenti: MutableList<User>,
    private val onClick:(User)-> Unit
) :  RecyclerView.Adapter<SelezionaUtenteAdapter.UserViewHolder>(){

    class UserViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val nomeUtente: TextView = view.findViewById(R.id.nomeUtente)
        val badgeMessaggi: TextView = view.findViewById(R.id.badgeMessaggi)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_user_chat, parent, false)
        return UserViewHolder(view)
    }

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

    fun clearAll(){
        val size = utenti.size
        utenti.clear()
        if (size > 0) {
            notifyItemRangeRemoved(0, size)
        }
    }
}