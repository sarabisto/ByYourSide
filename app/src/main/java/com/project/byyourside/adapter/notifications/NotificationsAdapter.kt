package com.project.byyourside.adapter.notifications

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.ListAdapter
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.model.Notification
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Adapter responsabile della visualizzazione della lista delle notifiche utente.
 *
 * Visualizza per ogni notifica: Titolo, Corpo del messaggio e Data/Ora di ricezione.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class NotificationsAdapter:
ListAdapter<Notification, NotificationsAdapter.NotificationViewHolder>(DIFF_CALLBACK) {

    /**
     * ViewHolder che mantiene i riferimenti alle view del layout `item_notifications`.
     */
    class NotificationViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.notificationTitle)
        val body: TextView = view.findViewById(R.id.notificationBody)
        val time: TextView = view.findViewById(R.id.notificationTime)
    }

    /**
     * Crea una nuova istanza di [NotificationViewHolder].
     *
     * @param parent Il ViewGroup genitore.
     * @param viewType
     * @return Un nuovo ViewHolder con il layout `item_notifications`.
     */
    override fun onCreateViewHolder(parent: ViewGroup,viewType: Int): NotificationViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notifications,parent,false)
        return NotificationViewHolder(view)
    }

    /**
     * Collega i dati dell'oggetto [Notification] alle view del ViewHolder.
     *
     * In questo metodo avviene la formattazione del timestamp:
     * Se il timestamp è presente, viene convertito in una stringa leggibile nel formato "dd/M/yy HH:mm"
     * (es: 25/5/24 14:30).
     *
     * @param holder Il ViewHolder da aggiornare.
     * @param position La posizione della notifica nella lista.
     */
    override fun onBindViewHolder(holder: NotificationViewHolder, position: Int) {
        val notification = getItem(position)
        holder.title.text = notification.title
        holder.body.text = notification.body
        holder.time.text = notification.timestamp?.toDate()?.let {
            SimpleDateFormat("dd/M/yy HH:mm", Locale.getDefault()).format(it)
        } ?: ""
    }

    /**
     * Oggetto Companion per la configurazione di [DiffUtil].
     * Aggiorna solo gli elementi che sono effettivamente cambiati.
     */
    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Notification>() {
            override fun areItemsTheSame(oldItem: Notification, newItem: Notification): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: Notification, newItem: Notification): Boolean {
                return oldItem == newItem
            }

        }
    }
}