package com.yeasinx.oshudhkhan.data

import com.yeasinx.oshudhkhan.data.local.FrequencyType
import com.yeasinx.oshudhkhan.data.local.Medicine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class DoseScheduleTest {
    private val zone = ZoneOffset.UTC
    private val start = LocalDate.of(2026, 10, 1)

    private fun medicine(type: FrequencyType, interval: Int = 1, active: Boolean = true) = Medicine(
        name = "A", dosage = "1", frequencyType = type, intervalDays = interval,
        reminderTimes = "08:00, 20:30", isActive = active,
        createdAt = start.atTime(12, 0).toInstant(zone).toEpochMilli()
    )

    @Test fun dailyReturnsAllTimes() {
        assertEquals(
            listOf(LocalTime.of(8, 0), LocalTime.of(20, 30)),
            DoseSchedule.dosesFor(medicine(FrequencyType.DAILY), start.plusDays(5), zone)
        )
    }

    @Test fun everyNDaysOnlyOnDueDays() {
        val m = medicine(FrequencyType.EVERY_N_DAYS, interval = 3)
        assertEquals(2, DoseSchedule.dosesFor(m, start.plusDays(3), zone).size)
        assertTrue(DoseSchedule.dosesFor(m, start.plusDays(4), zone).isEmpty())
        assertEquals(start.plusDays(6), DoseSchedule.nextDueDate(m, start.plusDays(4), zone))
    }

    @Test fun inactiveAndBeforeCreationHaveNoDoses() {
        assertTrue(DoseSchedule.dosesFor(medicine(FrequencyType.DAILY, active = false), start, zone).isEmpty())
        assertTrue(DoseSchedule.dosesFor(medicine(FrequencyType.DAILY), start.minusDays(1), zone).isEmpty())
    }

    @Test fun nextDailyReminderRollsForwardAfterTheLastTime() {
        val daily = medicine(FrequencyType.DAILY)
        assertEquals(
            start.atTime(20, 30).atZone(zone),
            DoseSchedule.nextReminder(daily, start.atTime(17, 0).atZone(zone))?.at
        )
        assertEquals(
            start.plusDays(1).atTime(8, 0).atZone(zone),
            DoseSchedule.nextReminder(daily, start.atTime(20, 30).atZone(zone))?.at
        )
    }

    @Test fun nextIntervalReminderKeepsTheOriginalAnchor() {
        val recurring = medicine(FrequencyType.EVERY_N_DAYS, interval = 3)
        val now = start.plusDays(4).atTime(9, 0).atZone(zone)
        val next = start.plusDays(6).atTime(8, 0).atZone(zone)
        assertEquals(next, DoseSchedule.nextReminder(recurring, now)?.at)
        assertEquals(next, DoseSchedule.nextReminderAt(recurring, LocalTime.of(8, 0), now))
    }

    @Test fun monthLongScheduleStaysAnchoredAfterTheLastDoseTime() {
        val recurring = medicine(FrequencyType.EVERY_N_DAYS, interval = 30).copy(reminderTimes = "08:00")
        val nextDay = start.plusDays(30)
        val firstDose = start.atTime(8, 0).atZone(zone)

        assertEquals(nextDay, DoseSchedule.nextDueDate(recurring, nextDay, zone))
        assertTrue(DoseSchedule.isDueOn(recurring, nextDay, zone))
        assertTrue(DoseSchedule.dosesFor(recurring, nextDay.minusDays(1), zone).isEmpty())
        assertEquals(nextDay.atTime(8, 0).atZone(zone), DoseSchedule.nextReminder(recurring, firstDose)?.at)
    }

    @Test(timeout = 1000L) fun largeIntervalsDoNotScanEveryDay() {
        val recurring = medicine(FrequencyType.EVERY_N_DAYS, interval = Int.MAX_VALUE)
        val next = start.plusDays(Int.MAX_VALUE.toLong())
        assertEquals(start, DoseSchedule.nextDueDate(recurring, start.minusDays(1), zone))
        assertEquals(next, DoseSchedule.nextDueDate(recurring, start.plusDays(1), zone))
        assertTrue(DoseSchedule.isDueOn(recurring, next, zone))
    }

    @Test fun pausedMedicineHasNoUpcomingReminder() {
        val paused = medicine(FrequencyType.DAILY, active = false)
        assertNull(DoseSchedule.nextReminder(paused, start.atStartOfDay(zone)))
    }

    @Test fun nextReminderSkipsAnOccurrenceAlreadyLogged() {
        val daily = medicine(FrequencyType.DAILY)
        val next = DoseSchedule.nextReminder(daily, start.atStartOfDay(zone)) { date, time ->
            date == start && time == LocalTime.of(8, 0)
        }
        assertEquals(start.atTime(20, 30).atZone(zone), next?.at)
    }

    @Test fun homeCollapsesLegacyDuplicateTimes() {
        val daily = medicine(FrequencyType.DAILY).copy(reminderTimes = "08:00,12:00,12:00")
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.NOON), DoseSchedule.dosesFor(daily, start, zone))
    }

    @Test fun duplicateDetectionUsesTheMinuteActuallySaved() {
        val validation = validateReminderTimes(listOf("08:00", "12:00", "12:00:30", ""))
        assertEquals(setOf(2), validation.duplicateIndices)
        assertEquals(setOf(3), validation.missingIndices)
        assertTrue(!validation.isValid)
    }

    @Test fun distinctReminderTimesCanBeSaved() {
        val validation = validateReminderTimes(listOf("08:00", "12:00", "21:00"))
        assertTrue(validation.isValid)
        assertEquals(LocalTime.of(21, 0), validation.times.last())
    }
}
