package com.project.byyourside.model

import com.google.firebase.Timestamp

/**
 * Rappresenta un sotto-task parte di un'attività principale complessa.
 *
 * @property id L'ID univoco del subtask.
 * @property title Il testo descrittivo.
 * @property isCompleted Flag di stato: `true` se terminato.
 * @property imageUrl URL di un'immagine di riferimento.
 * @property requireLocation Se `true`, l'app chiederà il permesso GPS prima di permettere il completamento.
 * @property startTime Timestamp di inizio. Viene valorizzato solo quando il gruppo precedente è completato.
 * @property endTime Timestamp di fine effettiva.
 * @property durationMs Durata calcolata dell'esecuzione (endTime - startTime).
 * @property groupId ID logico per raggruppare task che possono essere eseguiti in parallelo.
 * @property groupOrder Numero sequenziale per ordinare i gruppi. Il gruppo 2 si sblocca solo quando il gruppo 1 è finito.
 * @property caregiverComment Commento lasciato dal Caregiver.
 * @property userComment Commento lasciato dall'Utente durante l'esecuzione (feedback).
 * @property activityIdRef Riferimento all'ID dell'Attività padre (Foreign Key).
 * @property completedLatitude Latitudine registrata al momento del completamento (se [requireLocation] era true).
 * @property completedLongitude Longitudine registrata al momento del completamento.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
data class SubActivity(
    val id: String,
    val title: String,
    val isCompleted: Boolean,
    val imageUrl: String? = null,
    val requireLocation: Boolean,
    val startTime: Timestamp? = null,
    val endTime: Timestamp? = null,
    val durationMs: Long? = null,
    val groupId: String? = null,
    val groupOrder: Int? = null,
    val groupSize: Int? = null,
    val caregiverComment: String? = null,
    val caregiverCommentImageUrl: String? = null,
    val userComment: String? = null,
    val userCommentImageUrl:String? = null,
    val activityIdRef: String? = null,
    val completedLatitude: Double? = null,
    val completedLongitude: Double? = null
)