package com.akshysasi.daylog.data

import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlin.math.roundToInt

data class GoalProgress(
    val currentValue: Int,
    val targetValue: Int?,
    val percent: Int?,
    val isRoutineLinked: Boolean
)

/**
 * Pure goal progress calculation.
 *
 * Manual goals use the stored [Goal.manualCurrent]. Routine-linked goals count
 * distinct completed (routine, date) records for linked routines on/after the
 * goal's creation date - duplicates can never inflate the count. [Goal.manualTarget]
 * is the measurable target for both types (books for manual, check-ins for routine).
 */
object GoalProgressCalculator {

    fun calculate(
        goal: Goal,
        linkedRoutineIds: Set<Long>,
        completions: List<RoutineCompletion>,
        createdDate: LocalDate
    ): GoalProgress {
        val isRoutine = goal.progressType == GoalProgressType.ROUTINE.name
        val current = if (isRoutine) {
            completions
                .filter { it.completed && it.routineId in linkedRoutineIds && parseOrNull(it.date)?.let { d -> !d.isBefore(createdDate) } == true }
                .map { it.routineId to it.date }
                .distinct()
                .size
        } else {
            goal.manualCurrent.coerceAtLeast(0)
        }
        val target = goal.manualTarget?.takeIf { it > 0 }
        val percent = target?.let {
            (current * 100.0 / it).roundToInt().coerceIn(0, 100)
        }
        return GoalProgress(
            currentValue = current,
            targetValue = target,
            percent = percent,
            isRoutineLinked = isRoutine
        )
    }

    private fun parseOrNull(value: String): LocalDate? = try {
        LocalDate.parse(value)
    } catch (e: DateTimeParseException) {
        null
    }
}
