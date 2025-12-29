package com.project.byyourside.model

/**
 * Rappresenta una notifica di sistema ricevuta dall'utente.
 *
 * Mappa i documenti della collezione "notifications".
 *
 * @property id L'ID univoco del documento notifica.
 * @property userId L'ID dell'utente destinatario.
 * @property title Il titolo breve della notifica.
 * @property body Il contenuto esteso del messaggio.
 * @property timestamp Data e ora di creazione.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
data class Notification(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val timestamp: com.google.firebase.Timestamp? = null
)
