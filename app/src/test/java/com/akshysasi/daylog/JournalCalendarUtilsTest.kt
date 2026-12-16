package com.akshysasi.daylog

import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.ui.JournalCalendarUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class JournalCalendarUtilsTest {

    @Test
    fun `leap year February has 29 days`() {
        val grid = JournalCalendarUtils.monthGrid(YearMonth.of(2024, 2))
        assertEquals(29, grid.count { it != null })
        assertTrue(LocalDate.of(2024, 2, 29) in grid)
    }

    @Test
    fun `non-leap February has 28 days`() {
        val grid = JournalCalendarUtils.monthGrid(YearMonth.of(2026, 2))
        assertEquals(28, grid.count { it != null })
    }

    @Test
    fun `December 2026 starts on Tuesday with one Monday blank`() {
        // 1 Dec 2026 is a Tuesday -> exactly one leading blank in a Monday-first grid.
        assertEquals(1, JournalCalendarUtils.leadingBlankCount(YearMonth.of(2026, 12)))
        val grid = JournalCalendarUtils.monthGrid(YearMonth.of(2026, 12))
        assertEquals(null, grid[0])
        assertEquals(LocalDate.of(2026, 12, 1), grid[1])
        assertEquals(0, grid.size % 7)
    }

    @Test
    fun `month starting on Monday has no blanks`() {
        // 1 Jun 2026 is a Monday.
        assertEquals(0, JournalCalendarUtils.leadingBlankCount(YearMonth.of(2026, 6)))
        assertEquals(LocalDate.of(2026, 6, 1), JournalCalendarUtils.monthGrid(YearMonth.of(2026, 6))[0])
    }

    @Test
    fun `entry dates are filtered to the displayed month`() {
        val entries = listOf(
            JournalEntry(date = "2026-12-16", text = "a"),
            JournalEntry(date = "2026-12-01", text = "b"),
            JournalEntry(date = "2026-11-30", text = "other month")
        )
        val result = JournalCalendarUtils.entryDatesInMonth(entries, YearMonth.of(2026, 12))
        assertEquals(setOf(LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 1)), result)
    }

    @Test
    fun `empty entries give an empty date set`() {
        assertTrue(JournalCalendarUtils.entryDatesInMonth(emptyList(), YearMonth.of(2026, 12)).isEmpty())
    }
}
