package com.yeasinx.oshudhkhan.data.local

import java.time.LocalDate

enum class ReminderDurationUnit(val label: String, val maxAmount: Int) {
    DAYS("Days", 3650),
    MONTHS("Months", 120)
}

/** Calendar dates, independent of the repeating interval and of time-zone offsets. */
data class ReminderDuration(
    val startEpochDay: Long,
    val amount: Int,
    val unit: ReminderDurationUnit
) {
    init {
        require(amount in 1..unit.maxAmount)
    }

    val startDate: LocalDate get() = LocalDate.ofEpochDay(startEpochDay)

    val endDate: LocalDate
        get() = when (unit) {
            ReminderDurationUnit.DAYS -> startDate.plusDays(amount.toLong() - 1)
            ReminderDurationUnit.MONTHS -> {
                val anniversary = startDate.plusMonths(amount.toLong())
                // If the anniversary does not exist (e.g. Jan 31 → February),
                // include the last day of the shorter month.
                if (anniversary.dayOfMonth < startDate.dayOfMonth) anniversary
                else anniversary.minusDays(1)
            }
        }
}

fun Medicine.remindersEndedOn(date: LocalDate): Boolean =
    reminderDuration?.let { date.isAfter(it.endDate) } == true
