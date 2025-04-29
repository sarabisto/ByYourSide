package com.project.byyourside

data class Day(
    val dayNumber: String,  // Es: "01", "02"
    val dayLetter: String,  // Es: "L", "M"
    val isSelected: Boolean = false
) {
    // Funzione di utilità per creare una copia modificabile
    fun copyWithSelection(selected: Boolean): Day {
        return this.copy(isSelected = selected)
    }
}