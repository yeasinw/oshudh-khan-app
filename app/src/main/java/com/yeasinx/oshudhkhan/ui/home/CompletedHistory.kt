package com.yeasinx.oshudhkhan.ui.home

import com.yeasinx.oshudhkhan.data.local.LoggedDose
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal typealias DoseDays = Map<LocalDate, List<CompletedDose>>

internal data class CompletedHistory(val today: LocalDate, val days: DoseDays)

// Room returns newest first. Group by actual local log time, not scheduled time.
internal fun historyByDay(logs: List<LoggedDose>, zone: ZoneId): DoseDays {
    val days = linkedMapOf<LocalDate, MutableList<CompletedDose>>()
    for (log in logs) {
        val local = Instant.ofEpochMilli(log.takenAt).atZone(zone)
        days.getOrPut(local.toLocalDate()) { mutableListOf() }
            .add(CompletedDose(log.medicineName, local.toLocalTime()))
    }
    return days
}

internal fun DoseDays.matchingName(query: String): DoseDays {
    val name = query.trim()
    if (name.isEmpty()) return this
    return buildMap {
        for ((day, doses) in this@matchingName) {
            val matches = doses.filter { it.medicineName?.contains(name, ignoreCase = true) == true }
            if (matches.isNotEmpty()) put(day, matches)
        }
    }
}

// Material date pickers represent calendar days at midnight UTC, not phone-local instants.
internal fun LocalDate.pickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun Long.pickerDay(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

internal data class HistoryRange(val start: LocalDate, val end: LocalDate) : java.io.Serializable {
    init { require(!end.isBefore(start)) }

    val dayCount get() = end.toEpochDay() - start.toEpochDay() + 1

    fun label(): String {
        val full = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        if (start == end) return start.format(full)
        return if (start.year == end.year && start.month == end.month) {
            "${start.format(DateTimeFormatter.ofPattern("MMM d"))}–${end.dayOfMonth}, ${end.year}"
        } else {
            "${start.format(full)} – ${end.format(full)}"
        }
    }

    companion object {
        fun lastDays(today: LocalDate, count: Long) = HistoryRange(today.minusDays(count - 1), today)
    }
}

internal fun DoseDays.inRange(range: HistoryRange?): DoseDays =
    if (range == null) this else filterKeys { it in range.start..range.end }

internal val DoseDays.doseCount get() = values.sumOf { it.size }
