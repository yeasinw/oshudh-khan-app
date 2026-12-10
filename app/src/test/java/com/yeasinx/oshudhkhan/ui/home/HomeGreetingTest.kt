package com.yeasinx.oshudhkhan.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class HomeGreetingTest {
    private val date = LocalDate.of(2026, 12, 10)
    private val dhaka = ZoneId.of("Asia/Dhaka")

    @Test fun greetingKeepsTheOriginalTimeOfDayBoundaries() {
        val expected = mapOf(
            0 to "Good night",
            4 to "Good night",
            5 to "Good morning",
            11 to "Good morning",
            12 to "Good afternoon",
            16 to "Good afternoon",
            17 to "Good evening",
            20 to "Good evening",
            21 to "Good night",
            23 to "Good night"
        )
        for ((hour, salutation) in expected) {
            val now = date.atTime(hour, 0).atZone(dhaka)
            assertEquals("At hour $hour", "$salutation, Sam Lee", HomeUiState(now = now, profileName = "Sam Lee").greeting)
        }
    }

    @Test fun profileUpdatesChangeTheGreetingAndBlankNameHasNoComma() {
        val initial = HomeUiState(now = date.atTime(9, 0).atZone(dhaka))
        val withName = initial.copy(profileName = "  Sam Lee  ")
        assertTrue(withName.hasProfile)
        assertEquals("Good morning, Sam Lee", withName.greeting)

        val cleared = withName.copy(profileName = "  ")
        assertFalse(cleared.hasProfile)
        assertEquals("Good morning", cleared.greeting)
    }

    @Test fun greetingUsesTheCurrentLocalHour() {
        val local = date.atTime(18, 0).atZone(dhaka)
        val state = HomeUiState(now = local, profileName = "Sam")
        assertEquals("Good evening, Sam", state.greeting)
        assertEquals("Good afternoon, Sam", state.copy(now = local.withZoneSameInstant(ZoneId.of("UTC"))).greeting)
    }
}
