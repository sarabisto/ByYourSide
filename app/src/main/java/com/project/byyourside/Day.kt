package com.project.byyourside

data class Day(
    val dayNumber: String,
    val dayLetter: String,
    val fullDate: String,   // es: "15/05/2025"
    val isSelected: Boolean = false
) {
    fun copyWithSelection(selected: Boolean): Day {
        return this.copy(isSelected = selected)
    }
}