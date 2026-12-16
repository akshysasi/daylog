package com.akshysasi.daylog.ui

import com.akshysasi.daylog.data.JournalEntry
import java.time.LocalDate
import java.time.YearMonth

/** Pure calendar helpers for the journal calendar (Monday-first weeks). */
object JournalCalendarUtils {
    /** Monday-first weekday letters: index 0 is Monday. */
    val weekdayInitials = listOf("M", "T", "W", "T", "F", "S", "S")

    /** Number of blank cells before the 1st of [month] in a Monday-first grid. */
    fun leadingBlankCount(month: YearMonth): Int =
        month.atDay(1).dayOfWeek.value - 1 // Monday = 1 ... Sunday = 7

    /**
     * Full grid cells for [month]: leading blanks, every day of the month
     * (leap years handled by [YearMonth.lengthOfMonth]), then trailing blanks
     * so the total is a multiple of 7.
     */
    fun monthGrid(month: YearMonth): List<LocalDate?> {
        val cells = mutableListOf<LocalDate?>()
        repeat(leadingBlankCount(month)) { cells.add(null) }
        for (day in 1..month.lengthOfMonth()) cells.add(month.atDay(day))
        while (cells.size % 7 != 0) cells.add(null)
        return cells
    }

    /** Dates in [month] that have a saved journal entry. */
    fun entryDatesInMonth(entries: List<JournalEntry>, month: YearMonth): Set<LocalDate> =
        entries.mapNotNull { parseJournalDate(it.date) }
            .filter { YearMonth.from(it) == month }
            .toSet()
}
