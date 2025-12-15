package com.project.byyourside.adapter.home

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.R
import com.project.byyourside.util.ProfileIcons
import com.project.byyourside.model.User
import com.project.byyourside.ui.home.UserOverviewActivity
import com.project.byyourside.util.NameFormatter

class UserCardAdapter(private val utenti: List<User>) :
    RecyclerView.Adapter<UserCardAdapter.UtenteViewHolder>() {

    private val db = FirebaseFirestore.getInstance()

    // Cache in RAM
    private val iconCache = mutableMapOf<String, Int>()                  // email -> drawableRes
    private val statsCache = mutableMapOf<String, Pair<Int, Int>>()      // email -> (toDo, completed)

    inner class UtenteViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imgProfile: ImageView = view.findViewById(R.id.imageProfile)
        val tvName: TextView = view.findViewById(R.id.tvName)
        val tvEmail: TextView = view.findViewById(R.id.tvEmail)
        val tvStats: TextView = view.findViewById(R.id.tvTaskStats)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UtenteViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_user_card, parent, false)
        return UtenteViewHolder(view)
    }

    override fun onBindViewHolder(holder: UtenteViewHolder, position: Int) {
        val u = utenti[position]
        val ctx = holder.itemView.context

        // Testi base
        holder.tvName.text = NameFormatter.fullName(u.name, u.surname)
        holder.tvEmail.text = u.email

        // Placeholder immediato per lo stats text (in attesa del fetch)
        val cachedStats = statsCache[u.email]
        if (cachedStats != null) {
            holder.tvStats.text = ctx.getString(R.string.format_card, cachedStats.first, cachedStats.second)
        } else {
            // Mostro i valori attuali come fallback finché non arriva il dato corretto
            holder.tvStats.text = ctx.getString(R.string.format_card, u.attivitaAssegnate, u.attivitaCompletate)
            // Fetch 1-shot: conteggio "toDo" = non completate, "completed" = true
            val currentEmail = u.email
            db.collection("activities")
                .whereEqualTo("userId", currentEmail)
                .get()
                .addOnSuccessListener { qs ->
                    val completed = qs.documents.count { it.getBoolean("isCompleted") == true }
                    val toDo = qs.documents.count { it.getBoolean("isCompleted") != true } // include false e null/assente
                    statsCache[currentEmail] = toDo to completed

                    val posNow = holder.bindingAdapterPosition
                    if (posNow != RecyclerView.NO_POSITION &&
                        posNow < utenti.size &&
                        utenti[posNow].email == currentEmail
                    ) {
                        holder.tvStats.text = ctx.getString(R.string.format_card, toDo, completed)
                    }
                }
                .addOnFailureListener {
                    // lascio il fallback già mostrato
                }
        }

        // Icona profilo (placeholder + cache)
        holder.imgProfile.setImageResource(R.drawable.person_circle)
        iconCache[u.email]?.let { holder.imgProfile.setImageResource(it) } ?: run {
            db.collection("users")
                .whereEqualTo("email", u.email)
                .limit(1)
                .get()
                .addOnSuccessListener { qs ->
                    val key = qs.documents.firstOrNull()?.getString("profileImageKey")
                    val res = ProfileIcons.fromKey(key)
                    iconCache[u.email] = res

                    val posNow = holder.bindingAdapterPosition
                    if (posNow != RecyclerView.NO_POSITION &&
                        posNow < utenti.size &&
                        utenti[posNow].email == u.email
                    ) {
                        holder.imgProfile.setImageResource(res)
                    }
                }
                .addOnFailureListener { /* fallback già impostato */ }
        }

        // Click card → dettagli utente (rimane cliccabile)
        holder.itemView.setOnClickListener {
            val i = Intent(ctx, UserOverviewActivity::class.java).apply {
                putExtra("email", u.email)
                putExtra("name", u.name)
                putExtra("surname", u.surname)
            }
            ctx.startActivity(i)
        }
    }

    override fun getItemCount(): Int = utenti.size
}