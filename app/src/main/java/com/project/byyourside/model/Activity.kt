package com.project.byyourside.model

import com.google.firebase.Timestamp

/**
 * Modello dati che rappresenta una singola Attività (o Task) assegnata all'utente.
 *
 * Questa classe mappa direttamente i documenti presenti nella collezione "activities" di Firestore.
 * Contiene tutte le informazioni necessarie per la visualizzazione, la pianificazione temporale,
 * il tracciamento dello stato e il feedback post-esecuzione da parte del Caregiver.
 *
 * @property title Il titolo dell'attività (es. "Prendere le medicine").
 * @property description La descrizione dettagliata dell'attività.
 * @property id L'ID univoco del documento Firestore.
 * @property imageUrl URL (opzionale) di un'immagine visiva associata al task.
 * @property isCompleted Flag booleano: `true` se l'attività è terminata, `false` se è in corso.
 * @property startTime L'orario **programmato** di inizio in formato stringa (es. "09:00").
 * @property endTime Il [Timestamp] effettivo del momento in cui l'utente ha completato l'attività. Null se non ancora completata.
 * @property durationMs La durata totale dell'esecuzione in millisecondi.
 * @property caregiverComment Eventuali note o istruzioni aggiuntive lasciate dal Caregiver.
 * @property caregiverCommentImageUrl URL di un'immagine allegata al commento del Caregiver.
 * @property scheduledDate La data di pianificazione in formato stringa (es. "25/12/2023").
 * @property caregiverRating Valutazione (es. 1-5 stelle) assegnata dal Caregiver dopo il completamento dell'attività.
 * @property caregiverActivityComment Commento di feedback lasciato dal Caregiver dopo il completamento.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
data class Activity(
    val title: String,
    val description: String,
    val id: String,
    val imageUrl: String? = null,
    val isCompleted: Boolean = false,
    val startTime: String? = null,
    val endTime: Timestamp? = null,
    val durationMs: Long? = null,
    val caregiverComment: String? = null,
    val caregiverCommentImageUrl: String? = null,
    val scheduledDate: String? = null,
    val caregiverRating: Int? = null,
    val caregiverActivityComment: String? = null,
)
