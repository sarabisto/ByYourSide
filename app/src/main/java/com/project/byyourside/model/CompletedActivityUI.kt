package com.project.byyourside.model

import java.util.Date
import kotlin.math.max

data class CompletedActivityUI(
    val title: String,
    val description: String?,
    val start: Date?,
    val end: Date?,
    val id: String? = null,
    val caregiverRating: Double? = null,
    val caregiverComment: String? = null,
    val caregiverId: String? = null
) {
    val durationMillis: Long?
        get() = if (start != null && end != null) max(0L, end.time - start.time) else null
}