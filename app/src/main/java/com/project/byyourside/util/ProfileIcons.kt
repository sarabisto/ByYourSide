package com.project.byyourside.util

import com.project.byyourside.R

/**
 * Utility object per la gestione delle icone profilo.
 *
 * Fornisce un metodo per ottenere la risorsa drawable corretta
 * a partire da una chiave testuale salvat.
 *
 * Le icone supportate includono profili utente e caregiver.
 * In caso di chiave nulla o non riconosciuta, viene restituita un’icona di default.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */

object ProfileIcons {
    /**
     * Restituisce l'id della risorsa drawable associata alla chiave fornita.
     *
     * @param key chiave identificativa dell’icona (es. "user_icon1", "caregiver_icon3")
     * @return resource id del drawable corrispondente, o icona di default se la chiave non è valida
     */
    fun fromKey(key: String?): Int {
        return when (key) {

            "user_icon1" -> R.drawable.user_icon1
            "user_icon2" -> R.drawable.user_icon2
            "user_icon3" -> R.drawable.user_icon3
            "user_icon4" -> R.drawable.user_icon4
            "user_icon5" -> R.drawable.user_icon5
            "user_icon6" -> R.drawable.user_icon6
            "user_icon7" -> R.drawable.user_icon7
            "user_icon8" -> R.drawable.user_icon8
            "user_icon9" -> R.drawable.user_icon9

            "caregiver_icon1" -> R.drawable.caregiver_icon1
            "caregiver_icon2" -> R.drawable.caregiver_icon2
            "caregiver_icon3" -> R.drawable.caregiver_icon3
            "caregiver_icon4" -> R.drawable.caregiver_icon4
            "caregiver_icon5" -> R.drawable.caregiver_icon5
            "caregiver_icon6" -> R.drawable.caregiver_icon6
            "caregiver_icon7" -> R.drawable.caregiver_icon7
            "caregiver_icon8" -> R.drawable.caregiver_icon8
            "caregiver_icon9" -> R.drawable.caregiver_icon9

            else -> R.drawable.person_circle
        }
    }
}