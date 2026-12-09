package com.yeasinx.oshudhkhan.ui.home

import com.yeasinx.oshudhkhan.data.ScheduledReminder
import com.yeasinx.oshudhkhan.data.local.FrequencyType
import com.yeasinx.oshudhkhan.data.local.Medicine
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class TodayDosePresentationTest {
    private val date = LocalDate.of(2026, 12, 9)

    private fun dose(hour: Int, id: Int = hour, taken: Boolean = false, on: LocalDate = date): TodayDose {
        val time = LocalTime.of(hour, 0)
        val medicine = Medicine(
            id = id,
            name = "Medicine $id",
            dosage = "1 tablet",
            frequencyType = FrequencyType.DAILY,
            reminderTimes = time.toString()
        )
        return TodayDose(medicine, on, time, if (taken) 1L else null, id)
    }

    private fun next(dose: TodayDose) =
        UpcomingDose(dose.medicine, ScheduledReminder(dose.time, dose.date.atTime(dose.time).atZone(ZoneOffset.UTC)))

    @Test fun sixDoseDayShowsOnlyThreePendingOccurrencesAndKeepsEveryDoseInGroups() {
        val early = dose(8, taken = true)
        val second = dose(9, taken = true)
        val featured = dose(14)
        val later = listOf(dose(16), dose(19), dose(21))
        val groups = groupTodayDoses(listOf(second, featured, early) + later.reversed(), LocalTime.NOON)
        val preview = groups.toHomePreview(next(featured))

        assertEquals(listOf(early, second), groups.taken)
        assertEquals(listOf(featured) + later, groups.upcoming)
        assertEquals(featured, preview.nextToday)
        assertEquals(later.take(2), preview.later)
        assertTrue(preview.showAllDoses)
    }

    @Test fun dueDosesTakePriorityAndUseTheWholeMinute() {
        val pending = listOf(dose(7), dose(9), dose(12))
        val later = dose(18)
        val groups = groupTodayDoses(pending + later, LocalTime.of(12, 0, 59))
        val preview = groups.toHomePreview(next(later))

        assertEquals(pending, groups.due)
        assertEquals(pending.first(), preview.featuredDue)
        assertNull(preview.next)
        assertEquals(pending.drop(1), preview.otherDue)
        assertTrue(preview.later.isEmpty())
        assertTrue(preview.showAllDoses)
    }

    @Test fun sameTimeDosesAreNotCollapsedAcrossMedicines() {
        val a = dose(14, id = 1)
        val b = dose(14, id = 2)
        val c = dose(18)
        val preview = groupTodayDoses(listOf(a, b, c), LocalTime.NOON).toHomePreview(next(b))
        assertEquals(b, preview.nextToday)
        assertEquals(listOf(a, c), preview.later)
        assertFalse(preview.showAllDoses)
    }

    @Test fun allTakenStillLinksToTheFullListButDoesNotExposeTomorrowsAction() {
        val recorded = dose(8, taken = true)
        val tomorrow = next(dose(8, on = date.plusDays(1)))
        val preview = groupTodayDoses(listOf(recorded), LocalTime.NOON).toHomePreview(tomorrow)

        assertEquals(tomorrow, preview.next)
        assertNull(preview.nextToday)
        assertTrue(preview.later.isEmpty())
        assertTrue(preview.showAllDoses)
    }

    @Test fun noDosesTodayDoesNotShowASeeAllLink() {
        val tomorrow = next(dose(8, on = date.plusDays(1)))
        val preview = groupTodayDoses(emptyList(), LocalTime.NOON).toHomePreview(tomorrow)
        assertEquals(tomorrow, preview.next)
        assertFalse(preview.showAllDoses)
    }

    @Test fun orderingPromotesDueDosesWithoutHidingAnUpcomingDoseWhenThereIsSpace() {
        val due = listOf(dose(7), dose(9))
        val later = listOf(dose(16), dose(18))
        val preview = groupTodayDoses(due + later, LocalTime.NOON).toHomePreview(next(later.first()))
        assertEquals(due.first(), preview.featuredDue)
        assertEquals(due.drop(1), preview.otherDue)
        assertEquals(later.take(1), preview.later)
        assertTrue(preview.showAllDoses)
    }
}
