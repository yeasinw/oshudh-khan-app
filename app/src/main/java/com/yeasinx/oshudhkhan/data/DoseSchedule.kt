package com.yeasinx.oshudhkhan.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import com.yeasinx.oshudhkhan.data.local.FrequencyType
import com.yeasinx.oshudhkhan.data.local.Medicine
import com.yeasinx.oshudhkhan.data.local.remindersEndedOn

// Single source of truth for which doses of a medicine are due on a given date.
data class ScheduledReminder(val time: LocalTime, val at: ZonedDateTime)

object DoseSchedule {

    fun reminderTimes(medicine: Medicine): List<LocalTime> =
        medicine.reminderTimes.split(",")
            .map { it.trim() }
            .mapNotNull { runCatching { LocalTime.parse(it) }.getOrNull() }

    fun isDueOn(medicine: Medicine, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        return nextDueDate(medicine, date, zone) == date
    }

    fun dosesFor(medicine: Medicine, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<LocalTime> =
        if (medicine.isActive && isDueOn(medicine, date, zone)) reminderTimes(medicine).distinct() else emptyList()

    // Shared by Android alarms and UI previews; "after" is deliberately exclusive.
    fun canDeliverReminder(
        medicine: Medicine,
        doseDate: LocalDate,
        doseTime: LocalTime,
        deliveryAt: ZonedDateTime
    ): Boolean =
        !medicine.remindersEndedOn(deliveryAt.toLocalDate()) &&
            doseTime in dosesFor(medicine, doseDate, deliveryAt.zone)

    fun nextReminderAt(medicine: Medicine, time: LocalTime, after: ZonedDateTime): ZonedDateTime? {
        if (!medicine.isActive) return null
        val today = after.toLocalDate()
        val earliest = if (today.atTime(time).atZone(after.zone).isAfter(after)) today
            else today.plusDays(1)
        return nextDueDate(medicine, earliest, after.zone)?.atTime(time)?.atZone(after.zone)
    }

    fun nextReminder(
        medicine: Medicine,
        after: ZonedDateTime,
        isLogged: (LocalDate, LocalTime) -> Boolean = { _, _ -> false }
    ): ScheduledReminder? {
        if (!medicine.isActive) return null
        return reminderTimes(medicine).distinct().mapNotNull { time ->
            var next = nextReminderAt(medicine, time, after) ?: return@mapNotNull null
            // Stop if the final occurrence has already been logged.
            while (isLogged(next.toLocalDate(), time)) {
                next = nextReminderAt(medicine, time, next) ?: return@mapNotNull null
            }
            ScheduledReminder(time, next)
        }.minByOrNull { it.at.toInstant() }
    }

    // First date on or after `from` when the medicine is due.
    fun nextDueDate(medicine: Medicine, from: LocalDate, zone: ZoneId = ZoneId.systemDefault()): LocalDate? {
        val start = startDate(medicine, zone)
        val earliest = maxOf(start, from)
        if (medicine.remindersEndedOn(earliest)) return null
        val next = if (medicine.frequencyType == FrequencyType.DAILY) earliest else {
            // Keep the original interval anchor rather than restarting the interval at expiry edits.
            val interval = medicine.intervalDays.coerceAtLeast(1).toLong()
            val remainder = ChronoUnit.DAYS.between(start, earliest) % interval
            if (remainder == 0L) earliest else earliest.plusDays(interval - remainder)
        }
        return next.takeUnless { medicine.remindersEndedOn(it) }
    }

    private fun startDate(medicine: Medicine, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(medicine.createdAt).atZone(zone).toLocalDate()
}
