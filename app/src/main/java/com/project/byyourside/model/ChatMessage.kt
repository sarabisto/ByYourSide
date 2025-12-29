package com.project.byyourside.model

/**
 * Rappresenta un singolo messaggio scambiato nella chat tra Utente e Caregiver.
 *
 * Mappa i documenti nelle sottocollezioni "messages" di Firestore.
 *
 * @property senderId L'ID dell'utente che ha inviato il messaggio.
 * @property nome Il nome visualizzato del mittente.
 * @property text Il contenuto testuale del messaggio.
 * @property read Flag che indica se il destinatario ha visualizzato il messaggio (per i badge "non letti").
 * @property notificationSent Flag tecnico utilizzato dal backend (Cloud Functions).
 * @property timestamp Data e ora di invio.
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
data class ChatMessage(
    val senderId: String? = "",
    val nome: String? = "",
    val text: String = "",
    val read: Boolean = false,
    val notificationSent: Boolean = false,
    val timestamp: com.google.firebase.Timestamp? = null
)