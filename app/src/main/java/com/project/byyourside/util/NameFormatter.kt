package com.project.byyourside.util

import java.util.Locale

object NameFormatter {
    private fun String.capWord(): String =
        trim()
            .lowercase(Locale.getDefault())
            .replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
            }

    fun fullName(name: String?, surname: String?): String =
        listOfNotNull(name, surname)
            .filter { it.isNotBlank() }
            .joinToString(" ") { it.capWord() }
}