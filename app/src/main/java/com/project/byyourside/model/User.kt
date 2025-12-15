package com.project.byyourside.model

data class User(
    val name: String,
    val surname: String,
    val email: String,
    val imageUrl: String? = null,
    val attivitaAssegnate:Int = 0,
    val attivitaCompletate:Int = 0,
    val unreadMessages: Int = 0
)