package com.project.byyourside

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

// Se il  model User non ha profileImageKey lo prendiamo da Firestore per email.
class UserCardAdapter(private val utenti: List<User>) :
    RecyclerView.Adapter<UserCardAdapter.UtenteViewHolder>() {

    private val db = FirebaseFirestore.getInstance()
    // cache in RAM: email -> drawableRes
    private val iconCache = mutableMapOf<String, Int>()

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

        holder.tvName.text = holder.itemView.context.getString(
            R.string.full_name_format, u.name, u.surname
        )
        holder.tvEmail.text = u.email
        holder.tvStats.text = holder.itemView.context.getString(
            R.string.format_card, u.attivitaAssegnate, u.attivitaCompletate
        )

        // placeholder immediato
        holder.imgProfile.setImageResource(R.drawable.person_circle)

        // 1) se in cache, usa subito
        iconCache[u.email]?.let {
            holder.imgProfile.setImageResource(it)
            return
        }

        // 2) altrimenti leggi profileImageKey dal doc users cercando per email
        db.collection("users")
            .whereEqualTo("email", u.email)
            .limit(1)
            .get()
            .addOnSuccessListener { qs ->
                val key = qs.documents.firstOrNull()?.getString("profileImageKey")
                val res = ProfileIcons.fromKey(key) // gestisce anche null → fallback
                iconCache[u.email] = res

                // evita set su view riciclata
                if (holder.bindingAdapterPosition != RecyclerView.NO_POSITION &&
                    holder.bindingAdapterPosition < utenti.size &&
                    utenti[holder.bindingAdapterPosition].email == u.email
                ) {
                    holder.imgProfile.setImageResource(res)
                }
            }
        // .addOnFailureListener { /* opzionale: log */ }
    }

    override fun getItemCount(): Int = utenti.size
}