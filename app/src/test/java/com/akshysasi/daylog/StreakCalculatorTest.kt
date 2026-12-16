package com.akshysasi.daylog

import com.akshysasi.daylog.ui.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    private val today = LocalDate.of(2026, 12, 16) // Wednesday

    private fun days(vararg iso: String) = iso.map { LocalDate.parse(it) }

    @Test
    fun `first completion gives a one day streak`() {
        val result = StreakCalculator.calculate(days("2026-12-16"), today)
        assertEquals(1, result.currentStreak)
        assertEquals(1, result.longestStreak)
        assertEquals(1, result.totalCompletedDays)
    }

    @Test
    fun `consecutive completions build the current streak`() {
        val result = StreakCalculator.calculate(days("2026-12-14", "2026-12-15", "2026-12-16"), today)
        assertEquals(3, result.currentStreak)
        assertEquals(3, result.longestStreak)
        assertEquals(3, result.totalCompletedDays)
    }

    @Test
    fun `completed yesterday but not yet today retains the streak`() {
        val result = StreakCalculator.calculate(days("2026-12-14", "2026-12-15"), today)
        assertEquals(2, result.currentStreak)
        assertEquals(2, result.longestStreak)
    }

    @Test
    fun `missing a full day breaks the current streak`() {
        // Last completed 14th; 15th missed -> coming into the 16th the streak is gone.
        val result = StreakCalculator.calculate(days("2026-12-13", "2026-12-14"), today)
        assertEquals(0, result.currentStreak)
        assertEquals(2, result.longestStreak)
        assertEquals(2, result.totalCompletedDays)
    }

    @Test
    fun `longest streak survives later gaps`() {
        val result = StreakCalculator.calculate(
            days("2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-10", "2026-12-16"),
            today
        )
        assertEquals(1, result.currentStreak)
        assertEquals(4, result.longestStreak)
        assertEquals(6, result.totalCompletedDays)
    }

    @Test
    fun `duplicate dates do not double count`() {
        val result = StreakCalculator.calculate(days("2026-12-16", "2026-12-16", "2026-12-15", "2026-12-15"), today)
        assertEquals(2, result.currentStreak)
        assertEquals(2, result.totalCompletedDays)
    }

    @Test
    fun `unchecking removes the date and can shorten the streak`() {
        // Simulates today being unchecked: only 14th and 15th remain completed.
        val result = StreakCalculator.calculate(days("2026-12-14", "2026-12-15"), today)
        assertEquals(2, result.currentStreak)
        assertEquals(2, result.totalCompletedDays)
    }

    @Test
    fun `no completions means all zeros`() {
        val result = StreakCalculator.calculate(emptyList(), today)
        assertEquals(0, result.currentStreak)
        assertEquals(0, result.longestStreak)
        assertEquals(0, result.totalCompletedDays)
    }
}
