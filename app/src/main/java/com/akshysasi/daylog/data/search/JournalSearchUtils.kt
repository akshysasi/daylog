package com.akshysasi.daylog.data.search

/** Pure helpers for journal search (no Android, no database) so they are unit-testable. */
object JournalSearchUtils {

    /**
     * Escapes a user query for a SQL LIKE pattern used with ESCAPE '\',
     * so %, _ and \ in user input match literally instead of as wildcards.
     */
    fun escapeLikePattern(query: String): String =
        query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    data class Snippet(val text: String, val matchStart: Int, val matchLength: Int)

    /**
     * Builds a short preview around the first case-insensitive match of [query]
     * in [fullText] (whitespace collapsed). When there is no match the preview
     * is simply the start of the entry and matchStart is -1.
     */
    fun makeSnippet(fullText: String, query: String): Snippet {
        val collapsed = fullText.replace(Regex("\\s+"), " ").trim()
        val trimmedQuery = query.trim()
        if (collapsed.isEmpty()) return Snippet("", -1, 0)
        if (trimmedQuery.isEmpty()) return Snippet(collapsed.take(120), -1, 0)

        val index = collapsed.indexOf(trimmedQuery, ignoreCase = true)
        if (index < 0) return Snippet(collapsed.take(120), -1, 0)

        val start = maxOf(0, index - 40)
        val end = minOf(collapsed.length, index + trimmedQuery.length + 50)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < collapsed.length) "…" else ""
        return Snippet(
            text = prefix + collapsed.substring(start, end) + suffix,
            matchStart = prefix.length + (index - start),
            matchLength = trimmedQuery.length
        )
    }
}
