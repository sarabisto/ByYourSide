package com.project.byyourside.model

data class Notification(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val timestamp: com.google.firebase.Timestamp? = null
)
