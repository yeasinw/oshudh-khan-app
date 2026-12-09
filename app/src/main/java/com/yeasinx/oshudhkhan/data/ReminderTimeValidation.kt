package com.yeasinx.oshudhkhan.data

import java.time.LocalTime
import java.time.temporal.ChronoUnit

data class ReminderTimeValidation(
    val times: List<LocalTime>,
    val missingIndices: Set<Int>,
    val duplicateIndices: Set<Int>
) {
    val isValid: Boolean get() = times.isNotEmpty() && missingIndices.isEmpty() && duplicateIndices.isEmpty()
}

fun validateReminderTimes(slots: List<String>): ReminderTimeValidation {
    val times = slots.map { slot -> runCatching { LocalTime.parse(slot).truncatedTo(ChronoUnit.MINUTES) }.getOrNull() }
    val seen = mutableSetOf<LocalTime>()
    return ReminderTimeValidation(
        times.filterNotNull(),
        times.indices.filterTo(mutableSetOf()) { times[it] == null },
        times.indices.filterTo(mutableSetOf()) { index ->
            times[index]?.let { !seen.add(it) } ?: false
        }
    )
}
