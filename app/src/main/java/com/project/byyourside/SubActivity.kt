package com.project.byyourside

data class SubActivity(
    val id: String,
    val title: String,
    val isCompleted: Boolean,
    val imageUrl: String? = null,
    val requireLocation: Boolean
)