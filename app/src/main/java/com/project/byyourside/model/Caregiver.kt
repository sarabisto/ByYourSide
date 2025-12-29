package com.project.byyourside.model

/**
 * Rappresenta i dati anagrafici essenziali di un Caregiver.
 *
 * @property id L'identificativo univoco.
 * @property name Il nome.
 * @property surname Il cognome.
 * @property email L'indirizzo email.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
data class Caregiver(
    val id: String,
    val name: String,
    val surname: String,
    val email: String
)