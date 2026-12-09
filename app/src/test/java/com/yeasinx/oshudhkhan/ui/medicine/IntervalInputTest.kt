package com.yeasinx.oshudhkhan.ui.medicine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IntervalInputTest {
    @Test fun acceptsWholeDayIntervalsBeyondTheOldLimit() {
        assertEquals(2, parseIntervalDays("2"))
        assertEquals(14, parseIntervalDays("14"))
        assertEquals(15, parseIntervalDays("15"))
        assertEquals(30, parseIntervalDays(" 30 "))
        assertEquals(90, parseIntervalDays("৯০"))
        assertEquals(Int.MAX_VALUE, parseIntervalDays(Int.MAX_VALUE.toString()))
    }

    @Test fun rejectsInvalidOrUnrepresentableIntervals() {
        for (input in listOf("", " ", "0", "1", "-30", "2.5", "30 days", "2147483648")) {
            assertNull(input, parseIntervalDays(input))
        }
    }
}
