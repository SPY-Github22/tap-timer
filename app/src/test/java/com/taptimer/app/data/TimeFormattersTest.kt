package com.taptimer.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormattersTest {
    @Test
    fun formatElapsed_handlesZeroAndNegative() {
        assertEquals("00:00", TimeFormatters.formatElapsed(0L))
        assertEquals("00:00", TimeFormatters.formatElapsed(-1500L))
    }

    @Test
    fun formatElapsed_formatsMinutesAndSeconds() {
        assertEquals("00:09", TimeFormatters.formatElapsed(9_500L))
        assertEquals("01:05", TimeFormatters.formatElapsed(65_000L))
        assertEquals("59:59", TimeFormatters.formatElapsed(3_599_000L))
    }

    @Test
    fun formatElapsed_formatsHoursWhenAtLeastOneHour() {
        assertEquals("1:00:00", TimeFormatters.formatElapsed(3_600_000L))
        assertEquals("2:05:09", TimeFormatters.formatElapsed((2 * 3600 + 5 * 60 + 9) * 1000L))
    }
}
