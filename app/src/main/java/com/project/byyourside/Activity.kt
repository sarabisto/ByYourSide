package com.project.byyourside

data class Activity(
    val title: String,
    val description: String,
    val id: String,
    val imageUrl: String? = null,
    val isCompleted: Boolean = false
)
