package com.project.byyourside

import com.google.firebase.Timestamp

data class Activity(
    val title: String,
    val description: String,
    val id: String,
    val imageUrl: String? = null,
    val isCompleted: Boolean = false,
    val startTime: Timestamp? = null,
    val endTime: Timestamp? = null,
    val durationMs: Long? = null,
    val caregiverComment: String? = null,
    val caregiverCommentImageUrl: String? = null,
    val scheduledDate: String? = null,
    val alarmTime: String = "09:00",
    val alarmPending: Boolean = false,
    val alarmScheduled: Boolean = false,
    val alarmSkipped: Boolean = false
)
