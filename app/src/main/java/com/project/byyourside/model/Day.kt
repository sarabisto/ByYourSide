package com.project.byyourside.model

/**
 * Modello di supporto per la visualizzazione del calendario.
 *
 * @property dayNumber Il numero del giorno da visualizzare (es. "15").
 * @property dayLetter La lettera o l'abbreviazione del giorno (es. "L" o "Lun").
 * @property fullDate La data completa formattata (es. "15/05/2025").
 * @property isSelected Flag per gestire lo stato visivo.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
data class Day(
    val dayNumber: String,
    val dayLetter: String,
    val fullDate: String,   // es: "15/05/2025"
    val isSelected: Boolean = false
)