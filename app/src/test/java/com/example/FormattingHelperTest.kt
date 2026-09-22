package com.example.queuequick

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingHelperTest {

    @Test
    fun formatMinutes_zero_returnsZeroMinutes() {
        assertEquals("0m", FormattingHelper.formatMinutes(0))
    }

    @Test
    fun formatMinutes_underAnHour_returnsMinutesOnly() {
        assertEquals("45m", FormattingHelper.formatMinutes(45))
    }

    @Test
    fun formatMinutes_exactHour_returnsHoursOnly() {
        assertEquals("2h", FormattingHelper.formatMinutes(120))
    }

    @Test
    fun formatMinutes_mixed_returnsHoursAndMinutes() {
        assertEquals("1h 15m", FormattingHelper.formatMinutes(75))
    }

    @Test
    fun timeAgo_freshTimestamp_returnsJustNow() {
        val now = System.currentTimeMillis()
        assertEquals("Just now", FormattingHelper.timeAgo(now))
    }

    @Test
    fun timeAgo_fiveMinutesAgo_returnsFiveMinAgo() {
        val fiveMinAgo = System.currentTimeMillis() - 5 * 60_000L
        assertEquals("5 min ago", FormattingHelper.timeAgo(fiveMinAgo))
    }
}