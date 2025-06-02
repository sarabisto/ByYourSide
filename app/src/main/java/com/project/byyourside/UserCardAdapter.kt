package com.project.byyourside

import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.storage.FirebaseStorage
import com.squareup.picasso.Picasso


class UserCardAdapter(private val utenti: List<User>):
    RecyclerView.Adapter<UserCardAdapter.UtenteViewHolder>()
    {

        inner class UtenteViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val imgProfile: ImageView? = view.findViewById(R.id.imageProfile)
            val tvName: TextView? = view.findViewById(R.id.tvName)
            val tvEmail: TextView? = view.findViewById(R.id.tvEmail)
            val tvStats: TextView? = view.findViewById(R.id.tvTaskStats)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UtenteViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_user_card, parent, false)
            return UtenteViewHolder(view)
        }

        override fun onBindViewHolder(holder: UtenteViewHolder, position: Int) {
            val utente = utenti[position]
            holder.tvName?.text = holder.itemView.context.getString(R.string.full_name_format,utente.name,utente.surname)
            holder.tvEmail?.text = utente.email
            holder.tvStats?.text = holder.itemView.context.getString(R.string.format_card,utente.attivitaAssegnate,utente.attivitaCompletate)
            Log.e("HOMECAREGIVERDEBUG", "imageUrl: ${utente.imageUrl}")

            if (!utente.imageUrl.isNullOrEmpty()) {
                val storageRef = FirebaseStorage.getInstance().reference.child(utente.imageUrl)
                Log.e("HOMECAREGIVERDEBUG", "storageRef: $storageRef")
                storageRef.downloadUrl
                    .addOnSuccessListener { uri ->
                        Picasso.get()
                            .load(uri)
                            .placeholder(R.drawable.person_circle)
                            .error(R.drawable.person_circle)
                            .fit()
                            .centerCrop()
                            .into(holder.imgProfile)
                    }
                    .addOnFailureListener { e->
                        Log.e("HOMECAREGIVERDEBUG", "Errore caricamento immagine: ${e.message}")
                        holder.imgProfile?.setImageResource(R.drawable.person_circle)
                    }
            } else {
                holder.imgProfile?.setImageResource(R.drawable.person_circle)
            }
        }

        override fun getItemCount(): Int = utenti.size
    }