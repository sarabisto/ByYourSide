package com.project.byyourside.gamification

import android.content.Context
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R

/**
 * Adapter per la visualizzazione della griglia di icone sbloccabili nella sezione Gamification.
 * gestisce una lista semplice di **Resource IDs** (Int) che puntano a immagini locali (`R.drawable...`).
 *
 * @property context
 * @property images La lista degli ID risorsa delle immagini da visualizzare (Icone o Lucchetti).
 * @property onItemClick Callback (Lambda) invocata quando l'utente clicca su un'icona. Restituisce la posizione (Int) dell'elemento cliccato.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class IconsAdapter(
    private val context: Context,
    private val images: List<Int>,
    private val onItemClick: (Int) -> Unit
) : RecyclerView.Adapter<IconsAdapter.IconViewHolder>() {

    /**
     * ViewHolder che mantiene il riferimento alla [ImageView].
     */
    class IconViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val imageView: ImageView = view as ImageView
    }

    /**
     * Crea una nuova istanza di [IconViewHolder].
     *
     * @param parent Il ViewGroup genitore.
     * @param viewType
     * @return Il ViewHolder creato.
     */
    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): IconViewHolder {
        val view = android.view.LayoutInflater.from(context)
            .inflate(R.layout.item_icon, parent, false)
        return IconViewHolder(view)
    }

    /**
     * Collega l'ID della risorsa immagine alla ImageView e imposta il click listener.
     *
     * @param holder Il ViewHolder da aggiornare.
     * @param position La posizione dell'elemento nella lista.
     */
    override fun onBindViewHolder(holder: IconViewHolder, position: Int) {
        holder.imageView.setImageResource(images[position])

        holder.itemView.setOnClickListener {
            onItemClick(position)
        }
    }

    /**
     * Restituisce il numero totale di icone nella lista.
     */
    override fun getItemCount() = images.size
}