package com.akshysasi.daylog

import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import com.akshysasi.daylog.ui.WeeklyInsightsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WeeklyInsightsCalculatorTest {

    private fun entry(date: String, mood: Mood? = null) = JournalEntry(date = date, text = "x", mood = mood?.name)
    private fun done(routineId: Long, date: String) = RoutineCompletion(routineId, date, true)

    @Test
    fun `empty week is all zeros`() {
        val result = WeeklyInsightsCalculator.calculate(emptyList(), emptyList(), emptyList(), LocalDate.of(2026, 12, 16))
        assertEquals(LocalDate.of(2026, 12, 14), result.weekStart) // Monday
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0), result.journalActivityByDay)
        assertEquals(0, result.journalEntriesThisWeek)
        assertEquals(0, result.moodDaysThisWeek)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0), result.routinePercentByDay)
        assertEquals(0, result.overallRoutinePercentThisWeek)
        assertNull(result.bestRoutineThisWeek)
    }

    @Test
    fun `complete week counts every day`() {
        val week = listOf("2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17", "2026-12-18", "2026-12-19", "2026-12-20")
        val entries = week.map { entry(it, Mood.GOOD) }
        val routines = listOf(Routine(id = 1, title = "Walk"))
        val completions = week.flatMap { date -> listOf(done(1, date)) }
        val result = WeeklyInsightsCalculator.calculate(entries, routines, completions, LocalDate.of(2026, 12, 16))
        assertEquals(listOf(1, 1, 1, 1, 1, 1, 1), result.journalActivityByDay)
        assertEquals(7, result.journalEntriesThisWeek)
        assertEquals(7, result.moodDaysThisWeek)
        assertEquals(listOf(100, 100, 100, 100, 100, 100, 100), result.routinePercentByDay)
        assertEquals(7, result.totalRoutineCompletionsThisWeek)
        assertEquals(100, result.overallRoutinePercentThisWeek)
        assertEquals("Walk", result.bestRoutineThisWeek?.title)
        assertEquals(7, result.bestRoutineThisWeek?.completedCount)
    }

    @Test
    fun `partial week and percentages are computed from real data`() {
        val routines = listOf(Routine(id = 1, title = "Walk"), Routine(id = 2, title = "Read"))
        val entries = listOf(
            entry("2026-12-14", Mood.GREAT),
            entry("2026-12-16") // no mood
        )
        val completions = listOf(
            done(1, "2026-12-14"), done(2, "2026-12-14"),
            done(1, "2026-12-16"),
            done(99, "2026-12-16") // unknown routine, ignored
        )
        val result = WeeklyInsightsCalculator.calculate(entries, routines, completions, LocalDate.of(2026, 12, 16))
        assertEquals(listOf(1, 0, 1, 0, 0, 0, 0), result.journalActivityByDay)
        assertEquals(2, result.journalEntriesThisWeek)
        assertEquals(1, result.moodDaysThisWeek)
        assertEquals(listOf(100, 0, 50, 0, 0, 0, 0), result.routinePercentByDay)
        assertEquals(3, result.totalRoutineCompletionsThisWeek)
        // 3 completed of 2 routines x 7 days = 14 slots -> 21%
        assertEquals(21, result.overallRoutinePercentThisWeek)
        assertEquals("Walk", result.bestRoutineThisWeek?.title)
        assertEquals(2, result.bestRoutineThisWeek?.completedCount)
    }

    @Test
    fun `week spanning a month boundary is handled`() {
        // 1 Dec 2026 (Tue): week starts Monday 30 Nov.
        val entries = listOf(entry("2026-11-30", Mood.OKAY), entry("2026-12-06", Mood.LOW))
        val result = WeeklyInsightsCalculator.calculate(entries, emptyList(), emptyList(), LocalDate.of(2026, 12, 1))
        assertEquals(LocalDate.of(2026, 11, 30), result.weekStart)
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 1), result.journalActivityByDay)
        assertEquals(2, result.moodDaysThisWeek)
    }

    @Test
    fun `week spanning a year boundary is handled`() {
        // 1 Jan 2027 (Fri): week starts Monday 28 Dec 2026.
        val entries = listOf(entry("2026-12-28"), entry("2027-01-03"))
        val result = WeeklyInsightsCalculator.calculate(entries, emptyList(), emptyList(), LocalDate.of(2027, 1, 1))
        assertEquals(LocalDate.of(2026, 12, 28), result.weekStart)
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 1), result.journalActivityByDay)
        assertEquals(2, result.journalEntriesThisWeek)
    }
}
