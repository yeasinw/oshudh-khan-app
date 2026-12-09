package com.yeasinx.oshudhkhan.ui.profile

import java.util.Locale

internal fun profileEmailLabel(profileEmail: String, accountEmail: String?): String {
    val email = profileEmail.trim()
    if (email.isEmpty()) return "Not set"
    return if (email.equals(accountEmail?.trim(), ignoreCase = true)) "Same as sign-in" else email
}

internal fun profileInitials(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return "?"
    val initials = if (words.size == 1) words else listOf(words.first(), words.last())
    return initials.joinToString("") { word ->
        word.substring(0, word.offsetByCodePoints(0, 1)).uppercase(Locale.getDefault())
    }
}
