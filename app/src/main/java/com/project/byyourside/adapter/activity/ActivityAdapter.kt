package com.project.byyourside.adapter.activity

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.recyclerview.widget.ListAdapter
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.R
import com.project.byyourside.model.Activity
import com.project.byyourside.ui.activities.detail.FullscreenImageActivity
import com.project.byyourside.ui.subtasks.SubtaskDialogFragment
import com.project.byyourside.util.TimeUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Adapter per la visualizzazione della lista delle attività (Activity) in un RecyclerView.
 *
 * Questa classe gestisce la visualizzazione delle attività quotidiane differenziando l'interfaccia
 * in base al ruolo dell'utente corrente ([isUser]). Supporta la visualizzazione di dettagli,
 * stato di completamento, valutazioni del caregiver e logiche temporali.
 *
 * @property isUser Flag che indica il ruolo dell'utente corrente:
 * - `true`: L'utente è il l'user. Può interagire con le checkbox e aprire i subtask e visualizzare valutazione e commenti.
 * - `false`: L'utente è il caregiver. Può visualizzare lo stato, valutare le attività completate e lasciare commenti.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */

class ActivityAdapter(private val isUser: Boolean) : ListAdapter<Activity, ActivityAdapter.ActivityViewHolder>(DIFF_CALLBACK) {

    /**
     * ViewHolder che mantiene i riferimenti alle viste del layout `item_activity`.
     */
    inner class ActivityViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tvTitle)
        val description: TextView = view.findViewById(R.id.tvDescription)
        val time: TextView = view.findViewById(R.id.tvStartTime)
        val separator: View = view.findViewById(R.id.separator)
        val completionCheckbox: CheckBox = view.findViewById(R.id.activityCompletionCheckbox)
        val imageIcon: ImageView = view.findViewById(R.id.activityImageIcon)
        val caregiverActions: LinearLayout = view.findViewById(R.id.layoutCaregiverActions)
        val btnRateAct: MaterialButton = view.findViewById(R.id.btnRateAct)
        val layoutRatingDisplay: LinearLayout = view.findViewById(R.id.layoutRatingDisplay)
        val ratingBarDisplay: android.widget.RatingBar = view.findViewById(R.id.ratingBarDisplay)
        val tvEndTime: TextView = view.findViewById(R.id.tvEndTime)
        val tvDuration: TextView = view.findViewById(R.id.tvDuration)
    }

    /**
     * Crea una nuova istanza di [ActivityViewHolder].
     *
     * @param parent Il ViewGroup genitore.
     * @param viewType Il tipo di vista.
     * @return Un nuovo ActivityViewHolder.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ActivityViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_activity, parent, false)
        return ActivityViewHolder(view)
    }

    /**
     * Collega i dati dell'oggetto [Activity] alle viste del ViewHolder.
     *
     * Questo metodo gestisce:
     * - Formattazione delle date e calcolo della durata se l'attività è completata.
     * - Gestione della visibilità in base al ruolo ([isUser]).
     * - Configurazione dei listener per aprire dettagli, immagini o dialoghi di valutazione.
     * - Controllo dello sblocco temporale dell'attività tramite [isActivityUnlockable].
     *
     * @param holder Il ViewHolder da aggiornare.
     * @param position La posizione dell'elemento nella lista.
     */
    override fun onBindViewHolder(holder: ActivityViewHolder, position: Int) {
        val activity = getItem(position)
        val context = holder.itemView.context
        val startStr = "${activity.scheduledDate} ${activity.startTime}" //data di inizio dell'attività

        holder.title.text = activity.title
        holder.description.text = activity.description
        holder.time.text = context.getString(R.string.activity_time_format_start,activity.startTime, activity.scheduledDate)
        //se l'attività è completata e ha una data di fine
        if(activity.isCompleted && activity.endTime != null && !activity.scheduledDate.isNullOrEmpty() && !activity.startTime.isNullOrEmpty()){
            holder.tvEndTime.visibility = View.VISIBLE //data di fine visibile
            holder.tvDuration.visibility = View.VISIBLE //durata visibile
            try {
                val sdfParser = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                val startDate = sdfParser.parse(startStr)
                val endDate = activity.endTime.toDate()

                val displayFormat = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault())

                holder.tvEndTime.text = context.getString(R.string.activity_time_format_end, displayFormat.format(endDate))
                //calcolo della durata dell'attività
                if (startDate != null) {
                    val diffInMillis = endDate.time - startDate.time
                    val durationFormatted = TimeUtils.formatDuration(diffInMillis)
                    holder.tvDuration.text = context.getString(R.string.durationActivity, durationFormatted)
                }

            } catch (e: Exception) {
                e.printStackTrace()
                holder.tvEndTime.visibility = View.GONE
                holder.tvDuration.visibility = View.GONE
            }
        } else { //altrimenti data di fine e durata non vengono visualizzate
            holder.tvEndTime.visibility = View.GONE
            holder.tvDuration.visibility = View.GONE
        }

        holder.separator.visibility = if (position == itemCount - 1) View.GONE else View.VISIBLE

        // Icona immagine attività (se presente)
        if (!activity.imageUrl.isNullOrEmpty()) {
            holder.imageIcon.visibility = View.VISIBLE
            holder.imageIcon.setOnClickListener {
                val intent = Intent(holder.itemView.context, FullscreenImageActivity::class.java)
                intent.putExtra("imageUrl", activity.imageUrl)
                holder.itemView.context.startActivity(intent)
            }
        } else {
            holder.imageIcon.visibility = View.GONE
        }

        val rating = activity.caregiverRating ?: 0
        //se l'utente loggato è un User
        if(isUser) {
            holder.completionCheckbox.visibility = View.VISIBLE //checkbox visibile
            holder.completionCheckbox.isEnabled = false //checkbox cliccabile
            holder.completionCheckbox.isChecked = activity.isCompleted
            holder.completionCheckbox.buttonTintList = ContextCompat.getColorStateList(context, R.color.checkbox_tint)

        }else{ //se l'utente è un caregiver
            holder.completionCheckbox.visibility = View.GONE
        }

        if (rating > 0) { //se il reting è maggiore di 0
            holder.layoutRatingDisplay.visibility = View.VISIBLE //reting visibile
            holder.ratingBarDisplay.rating = rating.toFloat()
            holder.layoutRatingDisplay.setOnClickListener { //visualizzazione commento
                showCommentDialog(
                    hostActivity = holder.itemView.context as AppCompatActivity,
                    comment = activity.caregiverActivityComment,
                )
            }
        } else {
            holder.layoutRatingDisplay.visibility = View.GONE
        }

        val alreadyRated = (activity.caregiverRating ?: 0) > 0
        //se è un Caregiver e l'attività non è già stata valutata
        if (!isUser && activity.isCompleted && !alreadyRated) {
            holder.caregiverActions.visibility = View.VISIBLE //mostrare bottone valuta
            holder.btnRateAct.setOnClickListener {
                showRateActivityDialog(
                    holder.itemView.context as AppCompatActivity, activity)
            }
        } else {
            holder.caregiverActions.visibility = View.GONE
        }
        //se l'utente loggato è un User può aprire l'attività solo se il tempo corrente è uguale o maggiore dello scheduledDate
        val canOpen = if(isUser){
            isActivityUnlockable(activity.scheduledDate, activity.startTime)
        }else { //altrimento lo può sempre aprire
            true
        }
        holder.itemView.alpha = if (canOpen) 1.0f else 0.5f
        holder.itemView.setOnClickListener {
            if (canOpen) {
                val dialog = SubtaskDialogFragment(activity.id, isUser) { }
                dialog.show(
                    (holder.itemView.context as AppCompatActivity).supportFragmentManager,
                    "SubtaskDialogFragment"
                )
            } else {
                Toast.makeText(context, context.getString(R.string.activity_not_available), Toast.LENGTH_SHORT).show()            }
        }
    }

    /**
     * Aggiorna la lista dei dati visualizzati.
     * Wrapper semplice per [submitList].
     *
     * @param newList La nuova lista di oggetti [Activity].
     */
    fun updateData(newList: List<Activity>) {
        submitList(newList)
    }

    /**
     * Verifica se un'attività è sbloccabile (ovvero se l'orario attuale è successivo all'orario programmato).
     *
     * @param scheduledDate La data programmata (formato stringa).
     * @param startTime L'ora di inizio programmata (formato stringa).
     * @return `true` se l'attività è accessibile, `false` altrimenti o in caso di errore di parsing.
     */
    private fun isActivityUnlockable(scheduledDate: String?, startTime: String?): Boolean {
        if (scheduledDate.isNullOrEmpty() || startTime.isNullOrEmpty()) return false

        return try {
            // Formato combinato: "20/05/2024 14:30"
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val dateString = "$scheduledDate $startTime"

            val activityTime = sdf.parse(dateString)
            val currentTime = Calendar.getInstance().time

            activityTime != null && (activityTime.before(currentTime) || activityTime == currentTime)

        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Mostra un dialog contenente il commento lasciato dal caregiver.
     *
     * @param hostActivity L'activity che ospita il dialog.
     * @param comment Il testo del commento.
     */
    private fun showCommentDialog(
        hostActivity: AppCompatActivity,
        comment: String?
    ) {
        val v = LayoutInflater.from(hostActivity).inflate(R.layout.dialog_view_comment, null)

        val tvTitle = v.findViewById<TextView>(R.id.tvDialogTitle)
        val tvComment = v.findViewById<TextView>(R.id.tvDialogComment)

        tvTitle.text = hostActivity.getString(R.string.caregiver_comment_title)
        tvComment.text = if (!comment.isNullOrBlank())
            comment
        else
            hostActivity.getString(R.string.no_comment_available)

        AlertDialog.Builder(hostActivity)
            .setView(v)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /**
     * Mostra un dialog che permette al Caregiver di valutare un'attività completata.
     *
     * Alla conferma:
     * 1. Aggiorna il documento dell'attività su Firestore con rating e commento.
     * 2. Invia una notifica (collection "notifications") all'utente assegnatario.
     * 3. Aggiorna localmente la lista per riflettere le modifiche senza ricaricare tutto.
     *
     * @param host L'activity ospitante.
     * @param activity L'oggetto Activity da valutare.
     */
    private fun showRateActivityDialog(
        host: AppCompatActivity,
        activity: Activity
    ) {
        val v = LayoutInflater.from(host)
            .inflate(R.layout.dialog_rate_activity, null)

        val ratingBar = v.findViewById<android.widget.RatingBar>(R.id.ratingBar)
        val etComment = v.findViewById<android.widget.EditText>(R.id.etComment)

        ratingBar.rating = (activity.caregiverRating ?: 0).toFloat()
        etComment.setText(activity.caregiverActivityComment ?: "")

        val dialog = AlertDialog.Builder(host)
            .setView(v)
            .create()

        v.findViewById<android.widget.Button>(R.id.btnSubmit).setOnClickListener {
            val rating = ratingBar.rating.toInt()
            val comment = etComment.text.toString().trim()

            if (rating == 0) {
                Toast.makeText(host, host.getString(R.string.insert_rating), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val db = FirebaseFirestore.getInstance()

            db.collection("activities")
                .document(activity.id)
                .update(
                    mapOf(
                        "caregiverRating" to rating,
                        "caregiverActivityComment" to comment
                    )
                )
                .addOnSuccessListener {
                    Toast.makeText(host, host.getString(R.string.rating_saved), Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    val newList = currentList.map {
                        if (it.id == activity.id) it.copy(caregiverRating = rating, caregiverActivityComment = comment)
                        else it
                    }
                    submitList(newList)
                    db.collection("activities").document(activity.id).get().addOnSuccessListener { docSnapshot ->
                        val targetUserId = docSnapshot.getString("userId")
                        if (targetUserId != null) {
                            val payload = hashMapOf(
                                "type" to "caregiver_activity_rating",
                                "userId" to targetUserId,
                                "activityId" to activity.id,
                                "activity_titolo" to activity.title,
                                "caregiver_rating" to rating,
                                "caregiver_comment" to comment,
                                "read" to false,
                                "timestamp" to com.google.firebase.Timestamp.now()
                            )
                            db.collection("notifications").add(payload)
                        }
                    }

                }
                .addOnFailureListener {
                    Toast.makeText(host, host.getString(R.string.error_saving), Toast.LENGTH_SHORT).show()
                }
        }

        dialog.show()
    }

    /**
     * Oggetto Companion per gestire il confronto tra elementi della lista tramite DiffUtil.
     * Aggiorna solo gli elementi modificati.
     */
    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Activity>() {
            override fun areItemsTheSame(oldItem: Activity, newItem: Activity): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: Activity, newItem: Activity): Boolean {
                return oldItem == newItem
            }

        }
    }
}