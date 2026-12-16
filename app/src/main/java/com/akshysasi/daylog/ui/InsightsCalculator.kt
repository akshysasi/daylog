package com.akshysasi.daylog.ui

import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

data class InsightsStats(
    val totalEntries: Int,
    val entriesThisWeek: Int,
    val entriesThisMonth: Int,
    val mostRecentEntryDate: LocalDate?,
    val totalRoutines: Int,
    val completedToday: Int,
    val completionPercentToday: Int
)

/**
 * Derives the v0.2 Insights statistics from actual Room data.
 *
 * "This week" is the current Monday-Sunday calendar week containing [today].
 * The completion percentage is 0 when there are no routines (no division by zero).
 */
object InsightsCalculator {
    fun calculate(
        entries: List<JournalEntry>,
        routines: List<Routine>,
        completions: List<RoutineCompletion>,
        today: LocalDate
    ): InsightsStats {
        val parsedDates = entries.mapNotNull { parseJournalDate(it.date) }
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEnd = weekStart.plusDays(6)
        val entriesThisWeek = parsedDates.count { !it.isBefore(weekStart) && !it.isAfter(weekEnd) }
        val entriesThisMonth = parsedDates.count { it.year == today.year && it.month == today.month }

        val routineIds = routines.map { it.id }.toSet()
        val todayIso = today.toString()
        val completedToday = completions
            .filter { it.completed && it.date == todayIso && it.routineId in routineIds }
            .map { it.routineId }
            .toSet()
            .size
        val percent = if (routines.isEmpty()) 0 else (completedToday * 100.0 / routines.size).roundToInt()

        return InsightsStats(
            totalEntries = entries.size,
            entriesThisWeek = entriesThisWeek,
            entriesThisMonth = entriesThisMonth,
            mostRecentEntryDate = parsedDates.maxOrNull(),
            totalRoutines = routines.size,
            completedToday = completedToday,
            completionPercentToday = percent
        )
    }
}
