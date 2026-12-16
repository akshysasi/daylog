package com.akshysasi.daylog.ui

import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import java.time.LocalDate
import kotlin.math.roundToInt

data class BestRoutineWeek(val title: String, val completedCount: Int)

data class WeeklyInsights(
    val weekStart: LocalDate,
    /** Mon..Sun: 1 when a journal entry exists on that date, else 0. */
    val journalActivityByDay: List<Int>,
    val journalEntriesThisWeek: Int,
    val moodDaysThisWeek: Int,
    /** Mon..Sun completion percentage for that day (0 when there are no routines). */
    val routinePercentByDay: List<Int>,
    val routineCompletionsByDay: List<Int>,
    val totalRoutineCompletionsThisWeek: Int,
    /** Completed slots / (routines x 7 days) for the week; 0 when there are no routines. */
    val overallRoutinePercentThisWeek: Int,
    val bestRoutineThisWeek: BestRoutineWeek?
)

/**
 * Weekly (Monday-Sunday) insights from actual Room data.
 *
 * All dates are plain [LocalDate] calendar dates (no timezone conversion), so
 * month and year boundaries are handled correctly by java.time arithmetic.
 * Routine denominators use the current routine list; routines created mid-week
 * therefore count against the full week, a deliberate simplification for v0.3.
 */
object WeeklyInsightsCalculator {
    fun calculate(
        entries: List<JournalEntry>,
        routines: List<Routine>,
        completions: List<RoutineCompletion>,
        today: LocalDate
    ): WeeklyInsights {
        val weekStart = mondayOfWeek(today)
        val weekDays = (0..6).map { weekStart.plusDays(it.toLong()) }

        val entriesByDate = entries.mapNotNull { parseJournalDate(it.date)?.let { d -> d to it } }.toMap()
        val journalActivity = weekDays.map { if (entriesByDate.containsKey(it)) 1 else 0 }
        val moodDays = weekDays.count { day -> entriesByDate[day]?.let { Mood.fromName(it.mood) != null } == true }

        val routineIds = routines.map { it.id }.toSet()
        val completedByDay = weekDays.map { day ->
            val iso = day.toString()
            completions
                .filter { it.completed && it.date == iso && it.routineId in routineIds }
                .map { it.routineId }
                .toSet()
                .size
        }
        val percentByDay = completedByDay.map { count ->
            if (routines.isEmpty()) 0 else (count * 100.0 / routines.size).roundToInt()
        }
        val totalCompletions = completedByDay.sum()
        val overallPercent = if (routines.isEmpty()) 0
            else (totalCompletions * 100.0 / (routines.size * 7)).roundToInt()

        val best = if (totalCompletions == 0) null else routines
            .map { routine ->
                val count = weekDays.sumOf { day ->
                    if (completions.any { it.routineId == routine.id && it.completed && it.date == day.toString() }) 1 else 0
                }
                routine to count
            }
            .maxByOrNull { it.second }
            ?.let { BestRoutineWeek(it.first.title, it.second) }

        return WeeklyInsights(
            weekStart = weekStart,
            journalActivityByDay = journalActivity,
            journalEntriesThisWeek = journalActivity.sum(),
            moodDaysThisWeek = moodDays,
            routinePercentByDay = percentByDay,
            routineCompletionsByDay = completedByDay,
            totalRoutineCompletionsThisWeek = totalCompletions,
            overallRoutinePercentThisWeek = overallPercent,
            bestRoutineThisWeek = best
        )
    }
}
