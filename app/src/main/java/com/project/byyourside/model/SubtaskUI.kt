package com.project.byyourside.model

data class SubtaskUI(
    val id: String,
    val title: String,
    val isCompleted: Boolean,
    val imageUrl: String? = null,
    val caregiverComment: String? = null,
    val caregiverCommentImageUrl: String? = null,
    val userComment: String? = null,
    val userCommentImageUrl: String? = null,
    val activityIdRef: String? = null
)