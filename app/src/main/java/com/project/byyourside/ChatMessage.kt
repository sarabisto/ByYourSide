package com.project.byyourside

data class ChatMessage(
    val senderId: String? = "",
    val nome: String? = "",
    val text: String = "",
    val timestamp: com.google.firebase.Timestamp? = null
)