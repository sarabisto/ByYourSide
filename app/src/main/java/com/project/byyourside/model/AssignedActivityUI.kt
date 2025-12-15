package com.project.byyourside.model

import java.util.Date

data class AssignedActivityUI(
    val id: String,
    val title: String,
    val description: String?,
    val start: Date?,
    val caregiverComment: String? = null,
    val caregiverCommentImageUrl: String? = null
)