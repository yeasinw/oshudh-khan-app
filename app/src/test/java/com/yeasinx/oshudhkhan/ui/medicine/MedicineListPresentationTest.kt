package com.yeasinx.oshudhkhan.ui.medicine

import com.yeasinx.oshudhkhan.data.local.FrequencyType
import com.yeasinx.oshudhkhan.data.local.Medicine
import com.yeasinx.oshudhkhan.data.local.ReminderDuration
import com.yeasinx.oshudhkhan.data.local.ReminderDurationUnit
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class MedicineListPresentationTest {
    private val twelveHour = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val twentyFourHour = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    private fun medicine(
        id: Int = 1,
        active: Boolean = true,
        times: String = "08:00",
        type: FrequencyType = FrequencyType.DAILY,
        interval: Int = 1
    ) = Medicine(
        id = id, name = "Medicine $id", dosage = "Sample dose", isActive = active,
        frequencyType = type, intervalDays = interval, reminderTimes = times
    )

    @Test fun groupsActiveAndPausedWithoutChangingTheirOrder() {
        val medicines = listOf(
            medicine(1, active = false), medicine(2), medicine(3, active = false), medicine(4)
        )
        val groups = medicines.toMedicineSections(LocalDate.of(2026, 12, 12))
        assertEquals(listOf(2, 4), groups.active.map { it.id })
        assertEquals(listOf(1, 3), groups.paused.map { it.id })
    }

    @Test fun expiredSchedulesMoveOutOfActiveAndPausedAfterTheLastDay() {
        val first = LocalDate.of(2026, 12, 12)
        val duration = ReminderDuration(first.toEpochDay(), 7, ReminderDurationUnit.DAYS)
        val entries = listOf(
            medicine(1).copy(reminderDuration = duration),
            medicine(2, active = false).copy(reminderDuration = duration),
            medicine(3)
        )
        val onLastDay = entries.toMedicineSections(duration.endDate)
        assertEquals(listOf(1, 3), onLastDay.active.map { it.id })
        assertEquals(listOf(2), onLastDay.paused.map { it.id })
        val after = entries.toMedicineSections(duration.endDate.plusDays(1))
        assertEquals(listOf(3), after.active.map { it.id })
        assertEquals(emptyList<Medicine>(), after.paused)
        assertEquals(listOf(1, 2), after.ended.map { it.id })
    }

    @Test fun dailyScheduleSortsAndDeduplicatesDisplayedTimes() {
        assertEquals(
            "Daily · 8:00 AM, 9:00 PM",
            scheduleText(medicine(times = "21:00,08:00,21:00"), twelveHour)
        )
    }

    @Test fun intervalScheduleHonorsTheChosenTimeFormat() {
        val recurring = medicine(active = false, times = "21:00", type = FrequencyType.EVERY_N_DAYS, interval = 3)
        assertEquals("Every 3 days · 21:00", scheduleText(recurring, twentyFourHour))
    }

    @Test fun missingTimesAreNotPresentedAsAScheduledReminder() {
        assertEquals("Daily · No reminder time", scheduleText(medicine(times = " "), twelveHour))
    }
}
