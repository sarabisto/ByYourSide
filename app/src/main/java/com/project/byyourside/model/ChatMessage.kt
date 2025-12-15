package com.project.byyourside.model

data class ChatMessage(
    val senderId: String? = "",
    val nome: String? = "",
    val text: String = "",
    val read: Boolean = false,
    val notificationSent: Boolean = false,
    val timestamp: com.google.firebase.Timestamp? = null
)