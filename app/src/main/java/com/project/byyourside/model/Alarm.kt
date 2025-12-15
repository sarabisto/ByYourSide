package com.project.byyourside.model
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