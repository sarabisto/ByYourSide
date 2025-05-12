data class ChatMessage(
    val senderId: String = "",
    val text: String = "",
    val timestamp: com.google.firebase.Timestamp? = null
)