package com.project.byyourside.adapter.subtasks

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.ui.subtasks.LocationConfirmActivity
import com.project.byyourside.R
import com.project.byyourside.ui.activities.detail.FullscreenImageActivity
import com.project.byyourside.model.SubActivity

/**
 * Adapter per la gestione della lista di sotto-attività (Subtasks).
 *
 * Gestisce:
 * 1. **Visualizzazione:** Mostra titolo, checkbox e icone di stato (immagine, posizione, commenti).
 * 2. **Permessi:** Gestisce la richiesta di permessi di geolocalizzazione in tempo reale.
 * 3. **Logica Sequenziale:** Impedisce il completamento di task futuri finché il gruppo corrente non è terminato.
 * 4. **Persistenza:** Aggiorna Firestore usando scritture Batch.
 *
 * @property context Contesto per risorse e avvio activity.
 * @property isUser Flag che determina il comportamento: `true` (User, può completare), `false` (Caregiver, sola lettura/interazione limitata).
 * @property onSubtaskStatusChanged Callback per aggiornare la UI locale dopo una modifica.
 * @property requestLocationPermission Callback verso l'Activity/Fragment per richiedere i permessi a runtime.
 * @property locationConfirmLauncher Launcher per gestire il risultato dell'activity della mappa.
 * @property onCommentClick CallBack per la visualizzazione dei commenti
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
class SubtaskAdapter(
    private val context: Context,
    private val isUser: Boolean,
    private val onSubtaskStatusChanged: (SubActivity) -> Unit,
    private val requestLocationPermission: () -> Unit,
    private val onCommentClick: (String, String?) -> Unit,
    private val locationConfirmLauncher: androidx.activity.result.ActivityResultLauncher<Intent>
) : ListAdapter<SubActivity, SubtaskAdapter.SubtaskViewHolder>(DIFF_CALLBACK) {

    private val db = FirebaseFirestore.getInstance()
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    /*
    Flag per forzare la modalità solo lettura
     */
    private var readOnly: Boolean = false

    /**
     * Imposta la modalità sola lettura e aggiorna la vista.
     */
    @SuppressLint("NotifyDataSetChanged")
    fun setReadOnly(value: Boolean) {
        readOnly = value
        notifyDataSetChanged()
    }

    /**
     * ViewHolder che mantiene i riferimenti alle view del layout.
     */
    class SubtaskViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView? = view.findViewById(R.id.subtaskDescription)
        val checkbox: CheckBox? = view.findViewById(R.id.subtaskCheckbox)
        val subtaskImageIcon: ImageView = view.findViewById(R.id.subtaskImageIcon)
        val locationIcon: ImageView = view.findViewById(R.id.subtaskLocationIcon)
        val subtaskCommentIcon: ImageView = view.findViewById(R.id.subtaskCommentIcon)
    }

    /**
     * Crea una nuova istanza di [SubtaskViewHolder].
     *
     * @param parent Il ViewGroup genitore.
     * @param viewType
     * @return Un nuovo ViewHolder con il layout `item_subtasks`.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SubtaskViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_subtasks, parent, false)
        return SubtaskViewHolder(view)
    }

    /**
     * Gestisce il binding logico della UI.
     *
     * Punti critici:
     * - **Logica di Blocco:** Se il task non è abilitato (`isEnabled`), la checkbox appare disattivata e semi-trasparente.
     * - **Gestione Posizione:** Se il task richiede GPS, intercetta il click sulla checkbox e devia il flusso verso `getCurrentLocationAndComplete`.
     */
    override fun onBindViewHolder(holder: SubtaskViewHolder, position: Int) {
        val subtask = getItem(position)

        holder.title?.text = subtask.title
        // Rimuoviamo il listener prima di settare lo stato per evitare loop
        holder.checkbox?.setOnCheckedChangeListener(null)
        holder.checkbox?.isChecked = subtask.isCompleted

        val isEnabled = isSubtaskEnabled(subtask)

        // GESTIONE CHECKBOX E STATO
        if (readOnly) {
            // CAREGIVER o modalità sola lettura
            holder.checkbox?.isEnabled = false
            holder.itemView.alpha = if (subtask.isCompleted) 0.7f else 1.0f
        } else {
            // UTENTE
            if (subtask.isCompleted) {
                // Se completata, disabilita e rendi opaca
                holder.checkbox?.isEnabled = false
                holder.itemView.alpha = 0.7f
            } else {
                // Se non completata, abilita solo se è il suo turno (startTime != null)
                holder.checkbox?.isEnabled = isEnabled
                holder.itemView.alpha = if (isEnabled) 1.0f else 0.5f
            }

            holder.checkbox?.setOnCheckedChangeListener { _, isChecked ->
                // Impedisci di deselezionare se già completata
                if (subtask.isCompleted) {
                    holder.checkbox.isChecked = true
                    return@setOnCheckedChangeListener
                }
                //se non è abilitata setto la checkbox false
                if (!isEnabled) {
                    holder.checkbox.isChecked = false
                    Toast.makeText(context, context.getString(R.string.err_complete_previous_group), Toast.LENGTH_SHORT).show()
                    return@setOnCheckedChangeListener
                }

                if (isChecked) {
                    if (subtask.requireLocation) {
                        // Richiede Posizione
                        if (checkLocationPermission()) {
                            getCurrentLocationAndComplete(subtask, holder)
                        } else {
                            holder.checkbox.isChecked = false
                            requestLocationPermission()
                            Toast.makeText(context, context.getString(R.string.err_location_permission_required), Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        // Task Semplice
                        completeSubtask(subtask)
                    }
                } else {
                    // Se l'utente prova a togliere la spunta
                    holder.checkbox.isChecked = true
                }
            }
        }

        // ICONA IMMAGINE
        if (!subtask.imageUrl.isNullOrEmpty()) {
            holder.subtaskImageIcon.visibility = View.VISIBLE
            holder.subtaskImageIcon.setOnClickListener {
                val intent = Intent(context, FullscreenImageActivity::class.java)
                intent.putExtra("imageUrl", subtask.imageUrl)
                context.startActivity(intent)
            }
        } else {
            holder.subtaskImageIcon.visibility = View.GONE
        }

        // ICONA POSIZIONE
        if (subtask.requireLocation) {
            holder.locationIcon.visibility = View.VISIBLE

            // Se siamo in modalità sola lettura (Caregiver)
            if (!isUser || readOnly) {
                holder.locationIcon.setOnClickListener {
                    val lat = subtask.completedLatitude
                    val lon = subtask.completedLongitude

                    // Verifica validità coordinate
                    val hasValidLocation = subtask.isCompleted &&
                            lat != null && lon != null &&
                            (lat != 0.0 || lon != 0.0)

                    if (hasValidLocation) {
                        val intent = Intent(context, LocationConfirmActivity::class.java).apply {
                            putExtra("latitude", lat)
                            putExtra("longitude", lon)
                            putExtra("subtaskTitle", subtask.title)
                            putExtra("subtaskId", subtask.id)
                            putExtra("viewOnly", true) // Flag per nascondere i bottoni
                        }
                        context.startActivity(intent)
                    } else {
                        Toast.makeText(context, context.getString(R.string.positionNotEnter), Toast.LENGTH_SHORT).show()
                    }
                }

                // Feedback visivo: icona sbiadita se non c'è posizione
                val isLocationPresent = subtask.isCompleted && subtask.completedLatitude != null
                holder.locationIcon.alpha = if (isLocationPresent) 1.0f else 0.5f
            } else {
                // Per l'utente, l'interazione avviene tramite Checkbox, l'icona è solo indicativa
                holder.locationIcon.setOnClickListener(null)
                holder.locationIcon.alpha = 1.0f
            }
        } else {
            holder.locationIcon.visibility = View.GONE
        }

        // ICONA COMMENTI
        val commentText: String?
        val commentImage: String?
        if (isUser) {
            commentText = subtask.caregiverComment
            commentImage = subtask.caregiverCommentImageUrl
        } else {
            commentText = subtask.userComment
            commentImage = subtask.userCommentImageUrl
        }

        if (!commentText.isNullOrBlank() || !commentImage.isNullOrBlank()) {
            holder.subtaskCommentIcon.visibility = View.VISIBLE
            holder.subtaskCommentIcon.setOnClickListener {
                onCommentClick(commentText ?: "", commentImage)
            }
        } else {
            holder.subtaskCommentIcon.visibility = View.GONE
        }
    }

    /**
     * Calcola logicamente quali sono i prossimi Subtask da sbloccare.
     *
     * Algoritmo:
     * 1. Isola i task dello stesso gruppo di quello appena completato.
     * 2. Verifica se TUTTI i task di quel gruppo sono ora completi.
     * 3. Se il gruppo è finito, cerca il gruppo successivo (basato su `groupOrder`).
     * 4. Ritorna gli ID di tutte le task appartenenti a quel nuovo gruppo.
     *
     * @param completedSubtask Il subtask che sta venendo completato in questo momento.
     * @return Una lista di ID (String) dei subtask da sbloccare, o una lista vuota.
     */
    private fun getNextGroupIdsToUnlock(completedSubtask: SubActivity): ArrayList<String> {
        val currentList = currentList // Snapshot della lista attuale
        val currentGroupId = completedSubtask.groupId

        // Se non ha gruppo, non facciamo nulla
        if (currentGroupId == null) return ArrayList()

        // 1. Filtra le task dello stesso gruppo
        val groupTasks = currentList.filter { it.groupId == currentGroupId }

        // 2. Controlla se il gruppo è finito (escludendo se stessa che stiamo completando ora)
        val isGroupFinished = groupTasks.all { it.id == completedSubtask.id || it.isCompleted }

        if (!isGroupFinished) {
            // Gruppo non ancora finito
            return ArrayList()
        }

        // 3. Trova il prossimo gruppo
        val currentOrder = completedSubtask.groupOrder ?: 0

        // Cerchiamo task con ordine maggiore
        val nextTaskCandidate = currentList
            .filter { (it.groupOrder ?: 0) > currentOrder }
            .minByOrNull { it.groupOrder ?: 0 }

        if (nextTaskCandidate != null) {
            val nextGroupId = nextTaskCandidate.groupId
            val idsToUnlock = currentList
                .filter { it.groupId == nextGroupId }
                .map { it.id }
            return ArrayList(idsToUnlock)
        }

        return ArrayList()
    }


    /**
     * Verifica se un subtask è "sbloccato" e cliccabile.
     * Un subtask è abilitato se ha un `startTime` valorizzato (che viene settato quando il gruppo precedente finisce).
     */
    private fun isSubtaskEnabled(subtask: SubActivity): Boolean {
        return subtask.startTime != null
    }

    /**
     * Controlla che i parmessi GPS siano stati accettati
     */
    private fun checkLocationPermission(): Boolean {
        return ActivityCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Ottiene la posizione GPS corrente e avvia il processo di conferma.
     * In caso di errore o permessi mancanti, ripristina la checkbox a "unchecked".
     */
    private fun getCurrentLocationAndComplete(subtask: SubActivity, holder: SubtaskViewHolder) {
        if (!checkLocationPermission()) {
            holder.checkbox?.isChecked = false
            return
        }
        try {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location: Location? ->
                    if (location != null) {
                        showLocationConfirmDialog(subtask, location)
                    } else {
                        holder.checkbox?.isChecked = false
                        Toast.makeText(context, context.getString(R.string.err_location_unavailable), Toast.LENGTH_LONG).show()
                    }
                }
                .addOnFailureListener { e ->
                    holder.checkbox?.isChecked = false
                    Toast.makeText(context, context.getString(R.string.err_location_getting, e.message ?: ""), Toast.LENGTH_LONG).show()
                }
        } catch (e: SecurityException) {
            holder.checkbox?.isChecked = false
            Toast.makeText(context, context.getString(R.string.err_location_permission_denied, e.message ?: ""), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Lancia l'activity di conferma posizione passandole i dati necessari.
     * Calcola preventivamente gli ID da sbloccare per passarli all'activity successiva,
     * delegando a lei la responsabilità della scrittura su DB se l'utente conferma.
     */
    private fun showLocationConfirmDialog(subtask: SubActivity, location: Location) {
        // Calcoliamo QUI chi deve essere sbloccato e passiamo la lista all'Activity
        val idsToUnlock = getNextGroupIdsToUnlock(subtask)

        val intent = Intent(context, LocationConfirmActivity::class.java).apply {
            putExtra("latitude", location.latitude)
            putExtra("longitude", location.longitude)
            putExtra("subtaskId", subtask.id)
            putExtra("subtaskTitle", subtask.title)
            putStringArrayListExtra("nextGroupIds", idsToUnlock) // Passaggio dati
        }
        locationConfirmLauncher.launch(intent)
    }

    /**
     * Completa un subtask standard (senza GPS) effettuando una scrittura Batch su Firestore.
     *
     * Esegue atomicamente:
     * 1. Aggiornamento stato task corrente (completed = true, endTime = now).
     * 2. Sblocco (set `startTime`) delle task del gruppo successivo, se applicabile.
     */
    private fun completeSubtask(subtask: SubActivity) {
        val batch = db.batch()

        // 1. Aggiorna task corrente
        val currentRef = db.collection("subtasks").document(subtask.id)
        batch.update(currentRef, "isCompleted", true)
        batch.update(currentRef, "endTime", com.google.firebase.Timestamp.now())

        // 2. Aggiorna task successive (sblocco gruppo successivo)
        val idsToUnlock = getNextGroupIdsToUnlock(subtask)
        for (nextId in idsToUnlock) {
            val nextRef = db.collection("subtasks").document(nextId)
            batch.update(nextRef, "startTime", com.google.firebase.Timestamp.now())
        }

        // 3. Esegui Batch
        batch.commit()
            .addOnSuccessListener {
                val updatedTask = subtask.copy(isCompleted = true)
                onSubtaskStatusChanged(updatedTask)
            }
            .addOnFailureListener { error ->
                Toast.makeText(
                    context,
                    context.getString(R.string.err_generic_with_message, error.message ?: ""),
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    /**
     * Oggetto Companion per la configurazione di [DiffUtil].
     * Aggiorna solo gli elementi che sono effettivamente cambiati.
     */
    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<SubActivity>() {
            override fun areItemsTheSame(oldItem: SubActivity, newItem: SubActivity): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: SubActivity, newItem: SubActivity): Boolean {
                return oldItem == newItem
            }
        }
    }
}