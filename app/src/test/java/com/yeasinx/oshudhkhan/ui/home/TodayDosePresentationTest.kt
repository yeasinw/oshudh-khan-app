package com.yeasinx.oshudhkhan.ui.home

import com.yeasinx.oshudhkhan.data.local.DoseLog
import com.yeasinx.oshudhkhan.data.local.FrequencyType
import com.yeasinx.oshudhkhan.data.local.Medicine
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class TodayDosePresentationTest {
    private val date = LocalDate.of(2026, 12, 10)
    private val zone = ZoneId.of("Asia/Dhaka")

    private fun medicine(
        id: Int,
        times: String = "08:00",
        start: LocalDate = date,
        interval: Int = 1,
        active: Boolean = true
    ) = Medicine(
        id = id,
        uuid = "uuid-$id",
        name = "Medicine $id",
        dosage = "1 tablet",
        frequencyType = if (interval == 1) FrequencyType.DAILY else FrequencyType.EVERY_N_DAYS,
        reminderTimes = times,
        intervalDays = interval,
        isActive = active,
        createdAt = start.atStartOfDay(zone).toInstant().toEpochMilli()
    )

    private fun dose(hour: Int, id: Int = hour, taken: Boolean = false): TodayDose {
        val time = LocalTime.of(hour, 0)
        return TodayDose(medicine(id, time.toString()), date, time, if (taken) 1L else null, id)
    }

    @Test fun sixDoseDayCountsAllRemainingButUsesOneQuickDose() {
        val doses = listOf(dose(12), dose(14), dose(16), dose(18), dose(20), dose(22))
        val groups = groupTodayDoses(doses.reversed(), LocalTime.NOON)

        assertEquals(6, groups.remainingCount)
        assertEquals(doses.first(), groups.quickDose)
        assertEquals(listOf(doses.first()), groups.due)
        assertEquals(doses.drop(1), groups.upcoming)
    }

    @Test fun dueFirstIncludesTheWholeMinuteAndExcludesTakenDoses() {
        val remaining = listOf(dose(7), dose(12), dose(18))
        val groups = groupTodayDoses(remaining + dose(8, taken = true), LocalTime.of(12, 0, 59))

        assertEquals(remaining.take(2), groups.due)
        assertEquals(remaining.takeLast(1), groups.upcoming)
        assertEquals(remaining.first(), groups.quickDose)
        assertEquals(3, groups.remainingCount)
    }

    @Test fun sameTimeDosesFromDifferentMedicinesAreNotCollapsed() {
        val first = dose(14, id = 1)
        val second = dose(14, id = 2)
        val groups = groupTodayDoses(listOf(first, second, dose(18)), LocalTime.NOON)

        assertEquals(3, groups.remainingCount)
        assertEquals(listOf(first, second), groups.upcoming.take(2))
        assertEquals(first, groups.quickDose)
    }

    @Test fun allTakenHasNoQuickDoseOrRemainingCount() {
        val groups = groupTodayDoses(listOf(dose(8, taken = true)), LocalTime.NOON)

        assertEquals(0, groups.remainingCount)
        assertNull(groups.quickDose)
    }

    @Test fun scheduledHasSevenFutureDaysAndSortsDistinctTimesWithinEachDay() {
        val daily = medicine(1, times = "20:00,08:00,08:00")
        val newOnLastDay = medicine(2, times = "07:30", start = date.plusDays(7))
        val afterWindow = medicine(3, start = date.plusDays(8))
        val paused = medicine(4, active = false)
        val schedule = scheduledDays(listOf(daily, newOnLastDay, afterWindow, paused), date, zone)

        assertEquals((1L..7L).map(date::plusDays), schedule.keys.toList())
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)), schedule.getValue(date.plusDays(1)).map { it.time })
        assertEquals(listOf(2, 1, 1), schedule.getValue(date.plusDays(7)).map { it.medicine.id })
    }

    @Test fun scheduledPreservesTheStartDayOfACustomInterval() {
        val recurring = medicine(1, start = date.minusDays(27), interval = 30)
        val schedule = scheduledDays(listOf(recurring), date, zone)

        assertEquals(listOf(date.plusDays(3)), schedule.keys.toList())
        assertEquals(recurring, schedule.values.single().single().medicine)
    }

    @Test fun completedUsesLocalLogTimeNewestFirstAndKeepsRemovedMedicines() {
        val window = HomeLogWindow(date, zone)
        val current = medicine(1)
        val deletedUuid = "deleted"
        fun log(uuid: String, millis: Long, id: Int = 1) = DoseLog(
            medicineId = id,
            medicineUuid = uuid,
            date = date.minusDays(9).toString(),
            time = "08:00",
            takenAt = millis
        )
        val recentTime = date.atTime(0, 15).atZone(zone).toInstant().toEpochMilli()
        val days = completedDays(
            listOf(current),
            listOf(
                log(current.uuid, window.firstLoggedAt - 1),
                log(current.uuid, window.firstLoggedAt),
                log(current.uuid, recentTime),
                log(deletedUuid, recentTime + 60_000),
                log(current.uuid, window.afterLastLoggedAt)
            ),
            window
        )

        assertEquals(listOf(date, date.minusDays(6)), days.keys.toList())
        assertEquals(listOf(null, current.name), days.getValue(date).map { it.medicineName })
        assertEquals(listOf(LocalTime.of(0, 16), LocalTime.of(0, 15)), days.getValue(date).map { it.loggedTime })
        assertEquals(3, days.values.sumOf { it.size })
    }

    @Test fun homeLogWindowUsesCalendarDaysAcrossDaylightSaving() {
        val dst = HomeLogWindow(LocalDate.of(2026, 11, 1), ZoneId.of("America/New_York"))
        val utc = HomeLogWindow(dst.today, ZoneOffset.UTC)
        val hour = 3_600_000L

        assertEquals(7 * 24 * hour, utc.afterLastLoggedAt - utc.firstLoggedAt)
        assertEquals((7 * 24 + 1) * hour, dst.afterLastLoggedAt - dst.firstLoggedAt)
    }
}
