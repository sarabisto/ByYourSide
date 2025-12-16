package com.project.byyourside.model

import com.google.firebase.Timestamp

data class Activity(
    val title: String,
    val description: String,
    val id: String,
    val imageUrl: String? = null,
    val isCompleted: Boolean = false,
    val startTime: String? = null,
    val endTime: Timestamp? = null,
    val durationMs: Long? = null,
    val caregiverComment: String? = null,
    val caregiverCommentImageUrl: String? = null,
    val scheduledDate: String? = null,
    val caregiverRating: Int? = null,
    val caregiverActivityComment: String? = null,
)
