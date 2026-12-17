package com.akshysasi.daylog.data.export

import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.ui.parseJournalDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Inclusive date-range filter shared by TXT and PDF export (ISO dates compare lexicographically). */
object JournalExportFilter {
    fun filter(entries: List<JournalEntry>, from: LocalDate?, to: LocalDate?): List<JournalEntry> =
        entries.filter { entry ->
            (from == null || entry.date >= from.toString()) && (to == null || entry.date <= to.toString())
        }.sortedByDescending { it.date }
}

/** Plain-text journal export. Pure formatting logic (UTF-8 encoding happens when the file is written). */
object JournalTextExporter {
    private const val SEPARATOR = "----------------------------------------"

    fun format(entries: List<JournalEntry>, exportDate: LocalDate): String {
        val sorted = JournalExportFilter.filter(entries, null, null)
        val builder = StringBuilder()
        builder.append("DAYLOG — PERSONAL JOURNAL\n\n")
        builder.append("Exported on ${formatExportDate(exportDate)}\n\n")
        if (sorted.isEmpty()) {
            builder.append("No journal entries yet.\n")
            return builder.toString()
        }
        sorted.forEachIndexed { index, entry ->
            if (index > 0) builder.append("\n$SEPARATOR\n\n")
            val dateLabel = parseJournalDate(entry.date)?.let { formatExportDate(it) } ?: entry.date
            builder.append("Date: $dateLabel\n")
            Mood.fromName(entry.mood)?.let { builder.append("Mood: ${it.label}\n") }
            builder.append("\n")
            builder.append(entry.text.trim())
            builder.append("\n")
        }
        return builder.toString()
    }

    private fun formatExportDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()))
}
