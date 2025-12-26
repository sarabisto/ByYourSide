package com.project.byyourside.util

import java.util.Locale

/**
 * Utility object per la formattazione dei nomi.
 *
 * Fornisce metodi di supporto per normalizzare e formattare
 * nomi e cognomi secondo la locale del dispositivo.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
object NameFormatter {
    /**
     * Estensione privata per capitalizzare una parola.
     *
     * La stringa viene:
     * - ripulita dagli spazi iniziali e finali
     * - convertita in minuscolo
     * - capitalizzata sulla prima lettera
     *
     * @receiver stringa da formattare
     * @return parola formattata con iniziale maiuscola
     */
    private fun String.capWord(): String =
        trim()
            .lowercase(Locale.getDefault())
            .replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
            }

    /**
     * Restituisce il nome completo formattato a partire da nome e cognome.
     *
     * Vengono considerati solo i valori non nulli e non vuoti.
     * Ogni parte del nome viene formattata con iniziale maiuscola.
     *
     * @param name nome della persona (può essere null)
     * @param surname cognome della persona (può essere null)
     * @return nome completo formattato oppure stringa vuota se entrambi sono null o vuoti
     */
    fun fullName(name: String?, surname: String?): String =
        listOfNotNull(name, surname)
            .filter { it.isNotBlank() }
            .joinToString(" ") { it.capWord() }
}