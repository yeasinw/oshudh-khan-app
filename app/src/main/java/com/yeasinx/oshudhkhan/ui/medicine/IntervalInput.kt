package com.yeasinx.oshudhkhan.ui.medicine

// Daily schedules are selected separately. Reject values that do not fit the stored Int.
internal fun parseIntervalDays(input: String): Int? =
    input.trim().toIntOrNull()?.takeIf { it >= 2 }
