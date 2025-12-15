package com.project.byyourside.model

data class Day(
    val dayNumber: String,
    val dayLetter: String,
    val fullDate: String,   // es: "15/05/2025"
    val isSelected: Boolean = false
)