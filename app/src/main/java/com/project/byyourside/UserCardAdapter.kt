package com.project.byyourside

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

class UserCardAdapter(private val utenti: List<User>) :
    RecyclerView.Adapter<UserCardAdapter.UtenteViewHolder>() {

    private val db = FirebaseFirestore.getInstance()
    // Cache in RAM: email -> drawableRes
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

        // Testi
        holder.tvName.text = NameFormatter.fullName(u.name, u.surname)
        holder.tvEmail.text = u.email
        holder.tvStats.text = holder.itemView.context.getString(
            R.string.format_card, u.attivitaAssegnate, u.attivitaCompletate
        )

        // Placeholder immediato
        holder.imgProfile.setImageResource(R.drawable.person_circle)

        // Se ho già la risorsa in cache → uso subito
        iconCache[u.email]?.let { cached ->
            holder.imgProfile.setImageResource(cached)
        } ?: run {
            // Altrimenti leggo profileImageKey dal documento 'users' filtrando per email
            db.collection("users")
                .whereEqualTo("email", u.email)
                .limit(1)
                .get()
                .addOnSuccessListener { qs ->
                    val key = qs.documents.firstOrNull()?.getString("profileImageKey")
                    val res = ProfileIcons.fromKey(key) // gestisce anche null → fallback
                    iconCache[u.email] = res

                    // Evita di impostare su view riciclata
                    val posNow = holder.bindingAdapterPosition
                    if (posNow != RecyclerView.NO_POSITION &&
                        posNow < utenti.size &&
                        utenti[posNow].email == u.email
                    ) {
                        holder.imgProfile.setImageResource(res)
                    }
                }
                .addOnFailureListener {
                    // fallback già impostato
                }
        }

        // Click sulla card → pagina di recap utente
        holder.itemView.setOnClickListener {
            val ctx = holder.itemView.context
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