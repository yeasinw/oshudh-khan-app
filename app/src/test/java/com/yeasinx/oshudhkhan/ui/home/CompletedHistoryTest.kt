package com.yeasinx.oshudhkhan.ui.home

import com.yeasinx.oshudhkhan.data.local.LoggedDose
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class CompletedHistoryTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val today = LocalDate.of(2026, 12, 31)
    private fun log(day: Int, time: String, name: String?) = LoggedDose(
        name, today.withDayOfMonth(day).atTime(LocalTime.parse(time)).atZone(zone).toInstant().toEpochMilli()
    )

    private val history = historyByDay(
        listOf(
            log(31, "10:00", null),
            log(14, "00:00", "Napa"),
            log(13, "23:59:59.999", "Napa"),
            log(13, "08:12", "Napa"),
            log(12, "12:00", "Vitamin D"),
            log(11, "09:16", "Napa"),
            log(10, "19:45", "Napa"),
            log(7, "00:00", "Napa"),
            log(6, "23:59", "Napa")
        ),
        zone
    )

    @Test fun allTimeKeepsOlderLogsAndUnavailableMedicines() {
        val all = history.matchingName("  ").inRange(null)
        assertEquals(9, all.doseCount)
        assertNull(all.getValue(today).single().medicineName)
        assertEquals(today.withDayOfMonth(6), all.keys.last())
        assertEquals(7, all.matchingName("Napa").doseCount)
    }

    @Test fun medicineAndInclusiveRangeMatchThePreview() {
        val range = HistoryRange(today.withDayOfMonth(7), today.withDayOfMonth(13))
        val result = history.matchingName("  aPA ").inRange(range)
        assertEquals(5, result.doseCount)
        assertEquals(listOf(13, 11, 10, 7), result.keys.map { it.dayOfMonth })
        assertEquals(listOf(23, 8), result.values.first().map { it.loggedTime.hour })
        assertTrue(history.matchingName("unrelated").inRange(range).isEmpty())
    }

    @Test fun aSingleDayIncludesEveryLogOnThatLocalDay() {
        val day = today.withDayOfMonth(13)
        assertEquals(2, history.inRange(HistoryRange(day, day)).doseCount)
        assertEquals(1, history.inRange(HistoryRange(today, today)).doseCount)
    }

    @Test fun presetsIncludeTodayAndUseCalendarDaysAcrossYears() {
        val jan = LocalDate.of(2027, 1, 2)
        assertEquals(HistoryRange(today.withDayOfMonth(27), jan), HistoryRange.lastDays(jan, 7))
        assertEquals(HistoryRange(today.withDayOfMonth(4), jan), HistoryRange.lastDays(jan, 30))
        assertEquals(1, history.inRange(HistoryRange.lastDays(today, 7)).doseCount)
        assertEquals(9, history.inRange(HistoryRange.lastDays(today, 30)).doseCount)
    }

    @Test fun pickerDatesAreUtcButLogDatesAreLocal() {
        val day = today.withDayOfMonth(7)
        val atMidnight = log(7, "00:00", "Napa")
        assertEquals(day, day.pickerMillis().pickerDay())
        assertEquals(day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), day.pickerMillis())
        assertEquals(day.minusDays(1), historyByDay(listOf(atMidnight), ZoneOffset.UTC).keys.single())
        assertEquals(day, historyByDay(listOf(atMidnight), zone).keys.single())
    }
}
