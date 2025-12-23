package com.project.byyourside.util

import java.util.Locale

object TimeUtils {
    fun formatDuration(ms: Long?): String {
        val total = (ms ?: 0L).coerceAtLeast(0L)
        val h = total / 3600000
        val m = (total % 3600000) / 60000
        val s = (total % 60000) / 1000
        return if (h > 0) String.format(Locale.getDefault(),"%02dh %02dm %02ds", h, m, s)
        else String.format(Locale.getDefault(),"%02dm %02ds", m, s)
    }
}