package com.akshysasi.daylog.widget

import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import java.time.LocalDate
import kotlin.math.roundToInt

data class WidgetRoutineUi(val id: Long, val title: String, val completed: Boolean)

data class DaylogWidgetState(
    val date: LocalDate,
    val completedCount: Int,
    val totalCount: Int,
    val percent: Int,
    val routines: List<WidgetRoutineUi>,
    val gratitudeDoneToday: Boolean = false,
    val wisdomSnippet: String = ""
)

/** Pure widget state derivation from Room data (shared shape with the app screens). */
object DaylogWidgetStateBuilder {
    fun build(
        routines: List<Routine>,
        completions: List<RoutineCompletion>,
        today: LocalDate,
        gratitudeDoneToday: Boolean = false,
        wisdomSnippet: String = ""
    ): DaylogWidgetState {
        val todayIso = today.toString()
        val completedIds = completions
            .filter { it.completed && it.date == todayIso }
            .map { it.routineId }
            .toSet()
        val uiRoutines = routines.map { routine ->
            WidgetRoutineUi(id = routine.id, title = routine.title, completed = routine.id in completedIds)
        }
        val percent = if (routines.isEmpty()) 0
            else (uiRoutines.count { it.completed } * 100.0 / routines.size).roundToInt()
        return DaylogWidgetState(
            date = today,
            completedCount = uiRoutines.count { it.completed },
            totalCount = routines.size,
            percent = percent,
            routines = uiRoutines,
            gratitudeDoneToday = gratitudeDoneToday,
            wisdomSnippet = wisdomSnippet
        )
    }
}
