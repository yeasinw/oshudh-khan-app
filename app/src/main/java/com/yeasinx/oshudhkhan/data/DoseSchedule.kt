package com.yeasinx.oshudhkhan.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import com.yeasinx.oshudhkhan.data.local.FrequencyType
import com.yeasinx.oshudhkhan.data.local.Medicine

// Single source of truth for which doses of a medicine are due on a given date.
data class ScheduledReminder(val time: LocalTime, val at: ZonedDateTime)

object DoseSchedule {

    fun reminderTimes(medicine: Medicine): List<LocalTime> =
        medicine.reminderTimes.split(",")
            .map { it.trim() }
            .mapNotNull { runCatching { LocalTime.parse(it) }.getOrNull() }

    fun isDueOn(medicine: Medicine, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val start = startDate(medicine, zone)
        if (date.isBefore(start)) return false
        return when (medicine.frequencyType) {
            FrequencyType.DAILY -> true
            FrequencyType.EVERY_N_DAYS ->
                ChronoUnit.DAYS.between(start, date) % medicine.intervalDays.coerceAtLeast(1) == 0L
        }
    }

    fun dosesFor(medicine: Medicine, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<LocalTime> =
        if (medicine.isActive && isDueOn(medicine, date, zone)) reminderTimes(medicine).distinct() else emptyList()

    // Shared by Android alarms and UI previews; "after" is deliberately exclusive.
    fun nextReminderAt(medicine: Medicine, time: LocalTime, after: ZonedDateTime): ZonedDateTime {
        val today = after.toLocalDate()
        val earliest = if (today.atTime(time).atZone(after.zone).isAfter(after)) today
            else today.plusDays(1)
        return nextDueDate(medicine, earliest, after.zone).atTime(time).atZone(after.zone)
    }

    fun nextReminder(
        medicine: Medicine,
        after: ZonedDateTime,
        isLogged: (LocalDate, LocalTime) -> Boolean = { _, _ -> false }
    ): ScheduledReminder? {
        if (!medicine.isActive) return null
        return reminderTimes(medicine).distinct().map { time ->
            var next = nextReminderAt(medicine, time, after)
            // The alarm receiver suppresses an occurrence already logged on Home.
            while (isLogged(next.toLocalDate(), time)) next = nextReminderAt(medicine, time, next)
            ScheduledReminder(time, next)
        }.minByOrNull { it.at.toInstant() }
    }

    // First date on or after `from` when the medicine is due.
    fun nextDueDate(medicine: Medicine, from: LocalDate, zone: ZoneId = ZoneId.systemDefault()): LocalDate {
        val start = startDate(medicine, zone)
        val earliest = maxOf(start, from)
        if (medicine.frequencyType == FrequencyType.DAILY) return earliest

        // Jump to the next multiple of the interval instead of scanning each day.
        val interval = medicine.intervalDays.coerceAtLeast(1).toLong()
        val remainder = ChronoUnit.DAYS.between(start, earliest) % interval
        return if (remainder == 0L) earliest else earliest.plusDays(interval - remainder)
    }

    private fun startDate(medicine: Medicine, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(medicine.createdAt).atZone(zone).toLocalDate()
}
