package com.yeasinx.oshudhkhan.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReminderPresentationTest {
    @Test fun showsTheYearForRemindersInADifferentYear() {
        val today = LocalDate.of(2026, 12, 1)

        assertFalse(reminderDayLabel(today.plusDays(14), today).contains("2026"))
        assertTrue(reminderDayLabel(today.plusDays(60), today).contains("2027"))
    }
}
