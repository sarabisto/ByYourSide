package com.project.byyourside.model

/**
 * Modello che rappresenta l'Utente.
 *
 * @property name Nome dell'utente.
 * @property surname Cognome dell'utente.
 * @property email Email.
 * @property imageUrl URL dell'immagine del profilo (o chiave dell'icona locale).
 * @property attivitaAssegnate Contatore delle attività totali assegnate.
 * @property attivitaCompletate Contatore delle attività completate.
 * @property unreadMessages Numero di messaggi chat non letti.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
data class User(
    val name: String,
    val surname: String,
    val email: String,
    val imageUrl: String? = null,
    val attivitaAssegnate:Int = 0,
    val attivitaCompletate:Int = 0,
    val unreadMessages: Int = 0
)