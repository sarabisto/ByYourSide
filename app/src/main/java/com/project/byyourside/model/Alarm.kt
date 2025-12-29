package com.project.byyourside.model

/**
 * Modello dati che rappresenta un Allarme/Promemoria programmato.
 *
 * Mappa i documenti della collezione "alarms" di Firestore.
 * Viene utilizzato da [com.project.byyourside.alarm.ActivityAlarmScheduler] per impostare
 * i [android.app.PendingIntent] nel sistema operativo.
 *
 * @property id L'ID univoco del documento Firestore.
 * @property userId L'ID dell'utente a cui appartiene l'allarme.
 * @property activityId L'ID dell'attività ([Activity]) associata a questo promemoria.
 * @property title Il titolo del promemoria.
 * @property body Il testo descrittivo della notifica.
 * @property scheduledDate La data di inizio validità in formato stringa **"dd/MM/yyyy"**.
 * @property alarmTime L'orario di esecuzione in formato stringa **"HH:mm"** (24 ore).
 * @property isEnabled Flag per attivare/disattivare l'allarme senza doverlo cancellare.
 * @property repeatDays Lista di Long che indica i giorni della settimana in cui ripetere l'allarme.
 * Mappatura: **1 = Lunedì**, ... , **7 = Domenica**. Se vuota, l'allarme è singolo (one-shot).
 *
 * @author Asia Baselice
 * @author Sara Bistoncini
 */
data class Alarm(
    val id: String = "",
    val userId: String = "",
    val activityId: String = "",
    val title: String = "",
    val body: String = "",
    val scheduledDate: String = "", // formato "dd/MM/yyyy"
    val alarmTime: String = "", // formato "HH:mm"
    val isEnabled: Boolean = true,
    val repeatDays: List<Long> = emptyList() // 1=Lunedì, 7=Domenica
)