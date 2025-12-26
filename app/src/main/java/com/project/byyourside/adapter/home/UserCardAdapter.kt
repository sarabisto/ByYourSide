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

/**
 * Adapter per la visualizzazione delle "Card Utente" nella dashboard principale (lato Caregiver).
 *
 * Questa classe non si limita a visualizzare i dati statici passati nel costruttore, ma esegue anche il
 * **Lazy Loading** di dati aggiuntivi da Firestore (statistiche dei task e icona del profilo).
 *
 * Per ottimizzare le prestazioni e ridurre le letture su Firestore, implementa un sistema di **Caching in RAM**:
 * una volta scaricati i dati per un utente, vengono salvati in mappe locali ([iconCache], [statsCache])
 * e riutilizzati per i successivi binding.
 *
 * @param utenti La lista iniziale degli utenti da visualizzare.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class UserCardAdapter(
    private val utenti: List<User>
) : RecyclerView.Adapter<UserCardAdapter.UtenteViewHolder>() {

    private val db = FirebaseFirestore.getInstance()

    /*
        email -> drawableRes
        cache in memoria per le icone del profilo
        evita di rifare le query ogni volta che la riga diventa visibile
     */

    private val iconCache = mutableMapOf<String, Int>()

    /*
        email -> pair(TaskDaFare,TaskCompletati).
        evita di ricalcolare la query activities durante lo scroll
     */
    private val statsCache = mutableMapOf<String, Pair<Int, Int>>()

    /**
     * ViewHolder che contiene i riferimenti alle view della card utente.
     */
    inner class UtenteViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imgProfile: ImageView = view.findViewById(R.id.imageProfile)
        val tvName: TextView = view.findViewById(R.id.tvName)
        val tvEmail: TextView = view.findViewById(R.id.tvEmail)
        val tvStats: TextView = view.findViewById(R.id.tvTaskStats)
    }

    /**
     * Crea una nuova istanza di [UtenteViewHolder].
     *
     * @param parent Il ViewGroup genitore.
     * @param viewType Il tipo di vista.
     * @return Un nuovo UtenteViewHolder.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UtenteViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_user_card, parent, false)
        return UtenteViewHolder(view)
    }


    /**
     * Collega i dati dell'utente alla vista ed esegue il fetch asincrono dei dettagli.
     *
     * Flusso logico:
     * 1. Imposta i dati statici (Nome, Email).
     * 2. Controlla se le statistiche sono in [statsCache]. Se sì, le usa. Se no, avvia una query Firestore.
     * 3. Controlla se l'icona è in [iconCache]. Se sì, la usa. Se no, avvia una query Firestore.
     * 4. Gestisce il click sulla card per aprire [UserOverviewActivity].
     *
     * @param holder Il ViewHolder da aggiornare.
     * @param position La posizione dell'utente nella lista.
     */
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