package com.project.byyourside.ui.subtasks

import com.google.firebase.Timestamp

data class SubActivity(
    val id: String,
    val title: String,
    val isCompleted: Boolean,
    val imageUrl: String? = null,
    val requireLocation: Boolean,
    val startTime: Timestamp? = null,
    val endTime: Timestamp? = null,
    val durationMs: Long? = null,
    val groupId: String? = null,
    val groupOrder: Int? = null,
    val groupSize: Int? = null,
    val caregiverComment: String? = null,
    val caregiverCommentImageUrl: String? = null,
    val activityIdRef: String? = null
)