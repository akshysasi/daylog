package com.akshysasi.daylog

import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import com.akshysasi.daylog.ui.InsightsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class InsightsCalculatorTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 16) // a Wednesday

    private fun entry(date: String) = JournalEntry(date = date, text = "entry")

    @Test
    fun `counts entries by week and month`() {
        val entries = listOf(
            entry("2026-12-16"), // today, this week, this month
            entry("2026-12-14"), // Monday of this week
            entry("2026-12-13"), // Sunday of last week, still this month
            entry("2026-12-01"), // this month, earlier
            entry("2026-11-30") // last month
        )
        val stats = InsightsCalculator.calculate(entries, emptyList(), emptyList(), today)
        assertEquals(5, stats.totalEntries)
        assertEquals(2, stats.entriesThisWeek)
        assertEquals(4, stats.entriesThisMonth)
        assertEquals(LocalDate.of(2026, 12, 16), stats.mostRecentEntryDate)
    }

    @Test
    fun `most recent date is null when there are no entries`() {
        val stats = InsightsCalculator.calculate(emptyList(), emptyList(), emptyList(), today)
        assertEquals(0, stats.totalEntries)
        assertNull(stats.mostRecentEntryDate)
    }

    @Test
    fun `completion percent is zero when there are no routines`() {
        val stats = InsightsCalculator.calculate(emptyList(), emptyList(), emptyList(), today)
        assertEquals(0, stats.totalRoutines)
        assertEquals(0, stats.completedToday)
        assertEquals(0, stats.completionPercentToday)
    }

    @Test
    fun `completion percent reflects completed routines today`() {
        val routines = listOf(Routine(id = 1, title = "A"), Routine(id = 2, title = "B"), Routine(id = 3, title = "C"))
        val completions = listOf(
            RoutineCompletion(routineId = 1, date = "2026-12-16", completed = true),
            RoutineCompletion(routineId = 2, date = "2026-12-16", completed = true),
            RoutineCompletion(routineId = 3, date = "2026-12-16", completed = false),
            RoutineCompletion(routineId = 1, date = "2026-12-15", completed = true)
        )
        val stats = InsightsCalculator.calculate(emptyList(), routines, completions, today)
        assertEquals(3, stats.totalRoutines)
        assertEquals(2, stats.completedToday)
        // 2 / 3 * 100 = 66.6..., rounded to 67
        assertEquals(67, stats.completionPercentToday)
    }

    @Test
    fun `completions for deleted routines are not counted`() {
        val routines = listOf(Routine(id = 1, title = "A"))
        val completions = listOf(RoutineCompletion(routineId = 99, date = "2026-12-16", completed = true))
        val stats = InsightsCalculator.calculate(emptyList(), routines, completions, today)
        assertEquals(0, stats.completedToday)
        assertEquals(0, stats.completionPercentToday)
    }
}
