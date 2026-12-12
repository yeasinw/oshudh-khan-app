package com.yeasinx.oshudhkhan.data

import com.yeasinx.oshudhkhan.data.local.FrequencyType
import com.yeasinx.oshudhkhan.data.local.Medicine
import com.yeasinx.oshudhkhan.data.local.ReminderDuration
import com.yeasinx.oshudhkhan.data.local.ReminderDurationUnit
import com.yeasinx.oshudhkhan.data.local.ReminderDurationUnit.DAYS
import com.yeasinx.oshudhkhan.data.local.ReminderDurationUnit.MONTHS
import com.yeasinx.oshudhkhan.data.local.remindersEndedOn
import com.yeasinx.oshudhkhan.data.remote.medicineFromRecord
import com.yeasinx.oshudhkhan.data.remote.toRecord
import com.yeasinx.oshudhkhan.ui.home.scheduledDays
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ReminderDurationTest {
    private val start = LocalDate.of(2026, 12, 12)
    private val zone = ZoneId.of("Asia/Dhaka")
    private val morning = LocalTime.of(8, 0)
    private val night = LocalTime.of(23, 55)

    private fun course(amount: Int, unit: ReminderDurationUnit, from: LocalDate = start) =
        ReminderDuration(from.toEpochDay(), amount, unit)

    private fun medicine(duration: ReminderDuration?) = Medicine(
        name = "Sample",
        dosage = "Sample dose",
        frequencyType = FrequencyType.DAILY,
        reminderTimes = "08:00,23:55",
        createdAt = start.atStartOfDay(zone).toInstant().toEpochMilli(),
        reminderDuration = duration
    )

    @Test fun dayCoursesIncludeTheFirstDay() {
        assertEquals(start, course(1, DAYS).endDate)
        assertEquals(LocalDate.of(2026, 12, 18), course(7, DAYS).endDate)
        assertEquals(LocalDate.of(2026, 12, 26), course(15, DAYS).endDate)
    }

    @Test fun monthCoursesUseCalendarMonthsAndIncludeShortMonthEnds() {
        assertEquals(LocalDate.of(2027, 1, 11), course(1, MONTHS).endDate)
        assertEquals(LocalDate.of(2027, 2, 11), course(2, MONTHS).endDate)
        assertEquals(LocalDate.of(2027, 2, 28), course(1, MONTHS, LocalDate.of(2027, 1, 31)).endDate)
        assertEquals(LocalDate.of(2028, 2, 29), course(1, MONTHS, LocalDate.of(2028, 1, 31)).endDate)
    }

    @Test fun todayAndUpcomingIncludeTheEndDateButNothingAfter() {
        val course = course(7, DAYS)
        val m = medicine(course)
        val end = course.endDate
        assertEquals(listOf(morning, night), DoseSchedule.dosesFor(m, end, zone))
        assertTrue(DoseSchedule.dosesFor(m, end.plusDays(1), zone).isEmpty())
        assertEquals(setOf(end), scheduledDays(listOf(m), end.minusDays(1), zone).keys)
        assertFalse(m.remindersEndedOn(end))
        assertTrue(m.remindersEndedOn(end.plusDays(1)))
    }

    @Test fun recurrenceDoesNotCreateAnExtraAlarmPastTheEnd() {
        val m = medicine(course(5, DAYS)).copy(
            frequencyType = FrequencyType.EVERY_N_DAYS, intervalDays = 3
        )
        assertEquals(start.plusDays(3), DoseSchedule.nextDueDate(m, start.plusDays(1), zone))
        assertNull(DoseSchedule.nextDueDate(m, start.plusDays(4), zone))
        assertNull(DoseSchedule.nextReminderAt(m, night, start.plusDays(3).atTime(night).atZone(zone)))
    }

    @Test fun anAlreadyLoggedLastDoseDoesNotSearchPastTheEnd() {
        val m = medicine(course(1, DAYS)).copy(reminderTimes = "08:00")
        assertNull(DoseSchedule.nextReminder(m, start.atStartOfDay(zone)) { _, _ -> true })
    }

    @Test fun delayedDeliveryOrSnoozeCannotRunAfterTheCourseEnds() {
        val m = medicine(course(1, DAYS))
        val last = start.atTime(night).atZone(zone)
        assertTrue(DoseSchedule.canDeliverReminder(m, start, night, last))
        assertFalse(DoseSchedule.canDeliverReminder(m, start, night, last.plusMinutes(15)))
        assertFalse(DoseSchedule.canDeliverReminder(m, start, LocalTime.NOON, last))
        assertFalse(DoseSchedule.canDeliverReminder(m.copy(isActive = false), start, night, last))
    }

    @Test fun ongoingMedicineStillSchedulesBeyondTheSameCutoff() {
        val m = medicine(null)
        val last = start.plusDays(6).atTime(night).atZone(zone)
        assertEquals(start.plusDays(7).atTime(morning).atZone(zone), DoseSchedule.nextReminder(m, last)?.at)
        assertTrue(DoseSchedule.canDeliverReminder(m, last.toLocalDate(), night, last.plusMinutes(15)))
    }

    @Test fun locallySavedDatesAndUnitsSurviveSyncAndLegacyRecords() {
        val limited = medicine(course(2, MONTHS))
        val record = limited.toRecord()
        assertEquals(limited.reminderDuration, medicineFromRecord(record)?.reminderDuration)
        val legacy = record.copy(data = record.data - "reminderDuration")
        assertNotNull(medicineFromRecord(legacy))
        assertNull(medicineFromRecord(legacy)?.reminderDuration)
        assertEquals(limited.reminderDuration, medicineFromRecord(legacy, limited.reminderDuration)?.reminderDuration)
        val cleared = limited.copy(reminderDuration = null).toRecord()
        assertNotNull(medicineFromRecord(cleared, limited.reminderDuration))
        assertNull(medicineFromRecord(cleared, limited.reminderDuration)?.reminderDuration)
    }

    @Test fun malformedDurationDoesNotRestoreAsAnOngoingMedicine() {
        val record = medicine(course(7, DAYS)).toRecord()
        val malformed = record.copy(data = record.data + ("reminderDuration" to mapOf(
            "startEpochDay" to start.toEpochDay(), "amount" to 0L, "unit" to "DAYS"
        )))
        assertNull(medicineFromRecord(malformed))
    }
}
