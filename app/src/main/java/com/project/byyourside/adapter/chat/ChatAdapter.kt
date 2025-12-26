package com.project.byyourside.adapter.chat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R
import com.project.byyourside.model.ChatMessage

/**
 * Adapter per la visualizzazione della cronologia messaggi in una chat.
 *
 * Questa classe gestisce due tipi di visualizzazione (ViewType) diversi all'interno della stessa lista:
 * 1. **Messaggi Inviati:** Allineati a destra, creati dall'utente corrente.
 * 2. **Messaggi Ricevuti:** Allineati a sinistra, creati da altri utenti, che mostrano anche il nome del mittente.
 *
 * La distinzione avviene confrontando l'ID del mittente del messaggio con [currentUserId].
 *
 * @param messages La lista immutabile dei messaggi da visualizzare.
 * @param currentUserId L'ID univoco dell'utente loggato nell'app, usato per determinare l'allineamento dei messaggi.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class ChatAdapter(
    private val messages: List<ChatMessage>,
    private val currentUserId: String
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val viewTypeSent = 1 //constante per identificare il tipo di vista "messaggio inviato"
    private val viewTypeReceived = 2 //constante per identificare il tipo di vista "messaggio ricevuto"

    /**
     * Determina quale layout utilizzare per una specifica posizione nella lista.
     *
     * @param position La posizione dell'elemento nel dataset.
     * @return [viewTypeSent] (1) se l'ID del mittente corrisponde all'utente attuale,
     * altrimenti [viewTypeReceived] (2).
     */
    override fun getItemViewType(position: Int): Int {
        return if (messages[position].senderId == currentUserId) viewTypeSent else viewTypeReceived
    }

    /**
     * Crea il ViewHolder appropriato in base al [viewType] restituito da [getItemViewType].
     *
     * - Se [viewType] è [viewTypeSent], infla `item_chat_sent` (bolla destra).
     * - Se [viewType] è [viewTypeReceived], infla `item_chat_received` (bolla sinistra).
     *
     * @param parent Il ViewGroup genitore.
     * @param viewType Il tipo di vista (1 o 2).
     * @return Un'istanza di [SentMessageViewHolder] o [ReceivedMessageViewHolder].
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == viewTypeSent) {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_chat_sent, parent, false)
            SentMessageViewHolder(view)
        } else {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_chat_received, parent, false)
            ReceivedMessageViewHolder(view)
        }
    }

    /**
     * Collega i dati del messaggio alle viste del ViewHolder.
     *
     * Esegue un cast del [holder] per determinare se sta gestendo un messaggio inviato o ricevuto
     * e popola i campi di testo di conseguenza.
     *
     * @param holder Il ViewHolder da popolare.
     * @param position La posizione del messaggio nella lista.
     */
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val message = messages[position]
        if (holder is SentMessageViewHolder) {
            holder.messageView.text = message.text
        } else if (holder is ReceivedMessageViewHolder) {
            holder.senderView.text = message.nome
            holder.messageView.text = message.text
        }
    }
    /**
     * Restituisce il numero totale di messaggi nella lista.
     */
    override fun getItemCount(): Int = messages.size

    /**
     * ViewHolder specifico per i messaggi inviati dall'utente corrente.
     * Contiene solo il testo del messaggio (il nome non serve perché è l'utente stesso).
     */
    inner class SentMessageViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val messageView: TextView = view.findViewById(R.id.textViewMessage)
    }

    /**
     * ViewHolder specifico per i messaggi ricevuti da altri.
     * Contiene il testo del messaggio e il nome del mittente per identificarlo.
     */
    inner class ReceivedMessageViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val senderView: TextView = view.findViewById(R.id.textViewSender)
        val messageView: TextView = view.findViewById(R.id.textViewMessage)
    }
}
