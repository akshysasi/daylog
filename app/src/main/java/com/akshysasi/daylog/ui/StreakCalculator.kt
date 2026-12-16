package com.akshysasi.daylog.ui

import java.time.LocalDate

data class RoutineStreaks(
    val currentStreak: Int,
    val longestStreak: Int,
    val totalCompletedDays: Int
)

/**
 * Streaks derived from a routine's completed dates (rows with completed = true).
 *
 * Rules:
 * - Completing today counts toward today.
 * - If today is not yet completed but yesterday was, the streak ending yesterday
 *   is still the current streak (it only breaks once a full day is missed).
 * - [longestStreak] is the longest run of consecutive calendar days.
 * - Duplicate dates never double-count.
 */
object StreakCalculator {
    fun calculate(completedDates: Collection<LocalDate>, today: LocalDate): RoutineStreaks {
        val days = completedDates.toSortedSet()
        if (days.isEmpty()) return RoutineStreaks(0, 0, 0)

        var longest = 0
        var run = 0
        var previous: LocalDate? = null
        for (day in days) {
            run = if (previous != null && day == previous.plusDays(1)) run + 1 else 1
            if (run > longest) longest = run
            previous = day
        }

        val anchor = when {
            today in days -> today
            today.minusDays(1) in days -> today.minusDays(1)
            else -> null
        }
        var current = 0
        var cursor = anchor
        while (cursor != null && cursor in days) {
            current++
            cursor = cursor.minusDays(1)
        }

        return RoutineStreaks(currentStreak = current, longestStreak = longest, totalCompletedDays = days.size)
    }
}
