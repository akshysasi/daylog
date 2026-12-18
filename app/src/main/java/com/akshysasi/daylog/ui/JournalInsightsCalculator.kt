package com.akshysasi.daylog.ui

import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.ReflectionResponse
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt

data class MoodWindowStats(
    val windowDays: Int,
    val counts: Map<Mood, Int>,
    val mostFrequentMood: Mood?,
    val recordedMoodDays: Int,
    val daysWithoutMood: Int
)

data class ReflectionStats(
    val totalResponses: Int,
    val mostAnsweredPrompt: String?,
    val categoriesExplored: Int,
    val responsesLast7Days: Int
)

data class JournalTextStats(
    val totalWords: Int,
    val averageEntryLengthWords: Double,
    val topKeywords: List<Pair<String, Int>>
)

data class JournalInsights(
    val totalEntries: Int,
    val entriesLast7Days: Int,
    val averageEntriesPerWeek: Double,
    val currentWritingStreak: Int,
    val longestWritingStreak: Int,
    val mostActiveWeekday: DayOfWeek?,
    val monthlyActivity: List<Pair<YearMonth, Int>>,
    val moodWindows: Map<Int, MoodWindowStats>,
    val reflections: ReflectionStats,
    val textStats: JournalTextStats?,
    val summaries: List<String>
)

/**
 * Local, deterministic journal insights from explicitly recorded data only.
 * Mood analysis uses moods the user selected - nothing is inferred from text.
 * Keyword analysis is simple word frequency (stop words removed) and is
 * skipped entirely when [JournalInsightsCalculator.calculate] is called with
 * text analysis disabled.
 */
object JournalInsightsCalculator {

    private val stopWords = setOf(
        "the", "a", "an", "and", "or", "but", "if", "then", "else", "when", "at", "by", "for",
        "with", "about", "against", "between", "into", "through", "during", "before", "after",
        "above", "below", "to", "from", "up", "down", "in", "out", "on", "off", "over", "under",
        "again", "further", "once", "here", "there", "all", "any", "both", "each", "few", "more",
        "most", "other", "some", "such", "no", "nor", "not", "only", "own", "same", "so", "than",
        "too", "very", "can", "will", "just", "is", "am", "are", "was", "were", "be", "been",
        "being", "have", "has", "had", "having", "do", "does", "did", "doing", "would", "shall",
        "should", "may", "might", "must", "i", "you", "he", "she", "it", "we", "they", "me",
        "him", "her", "us", "them", "my", "your", "his", "its", "our", "their", "this", "that",
        "these", "those", "what", "which", "who", "whom", "how", "why", "today", "day"
    )

    fun calculate(
        entries: List<JournalEntry>,
        reflections: List<ReflectionResponse>,
        today: LocalDate,
        includeTextAnalysis: Boolean
    ): JournalInsights {
        val datedEntries = entries.mapNotNull { entry ->
            parseJournalDate(entry.date)?.let { it to entry }
        }
        val entryDates = datedEntries.map { it.first }.distinct()

        val streaks = StreakCalculator.calculate(entryDates, today)

        val weeksCovered = if (entryDates.isEmpty()) 1 else {
            val earliest = entryDates.min()
            val spanDays = (today.toEpochDay() - earliest.toEpochDay()) + 1
            maxOf(1, ((spanDays + 6) / 7).toInt())
        }
        val averagePerWeek = if (entryDates.isEmpty()) 0.0
            else round1(entries.size.toDouble() / weeksCovered)

        val mostActiveWeekday = if (entryDates.isEmpty()) null else {
            entryDates.groupingBy { it.dayOfWeek }.eachCount().entries
                .sortedWith(compareByDescending<Map.Entry<DayOfWeek, Int>> { it.value }.thenBy { it.key.value })
                .first().key
        }

        val monthlyActivity = (5 downTo 0).map { monthsAgo ->
            val month = YearMonth.from(today).minusMonths(monthsAgo.toLong())
            month to entryDates.count { YearMonth.from(it) == month }
        }

        val windows = listOf(7, 30, 90).associateWith { windowDays ->
            moodWindow(datedEntries, today, windowDays)
        }

        val last7Start = today.minusDays(6)
        val reflectionStats = ReflectionStats(
            totalResponses = reflections.size,
            mostAnsweredPrompt = reflections.groupingBy { it.promptText }.eachCount().entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .firstOrNull()?.key,
            categoriesExplored = reflections.map { it.category }.distinct().size,
            responsesLast7Days = reflections.count { response ->
                parseJournalDate(response.date)?.let { !it.isBefore(last7Start) && !it.isAfter(today) } == true
            }
        )

        val textStats = if (includeTextAnalysis) textStats(entries) else null

        val mood30 = windows[30]
        val summaries = buildSummaries(
            entriesThisWeek = entryDates.count { !it.isBefore(last7Start) && !it.isAfter(today) },
            entriesLastWeek = entryDates.count {
                !it.isBefore(today.minusDays(13)) && it.isBefore(last7Start)
            },
            mostFrequentMood30 = mood30?.mostFrequentMood,
            mostFrequentMoodCount30 = mood30?.counts?.get(mood30.mostFrequentMood) ?: 0,
            currentStreak = streaks.currentStreak,
            longestStreak = streaks.longestStreak,
            hasEntries = entryDates.isNotEmpty()
        )

        return JournalInsights(
            totalEntries = entries.size,
            entriesLast7Days = entryDates.count { !it.isBefore(last7Start) && !it.isAfter(today) },
            averageEntriesPerWeek = averagePerWeek,
            currentWritingStreak = streaks.currentStreak,
            longestWritingStreak = streaks.longestStreak,
            mostActiveWeekday = mostActiveWeekday,
            monthlyActivity = monthlyActivity,
            moodWindows = windows,
            reflections = reflectionStats,
            textStats = textStats,
            summaries = summaries
        )
    }

    private fun moodWindow(
        datedEntries: List<Pair<LocalDate, JournalEntry>>,
        today: LocalDate,
        windowDays: Int
    ): MoodWindowStats {
        val start = today.minusDays((windowDays - 1).toLong())
        val inWindow = datedEntries.filter { (date, _) -> !date.isBefore(start) && !date.isAfter(today) }
        val counts = Mood.entries.associateWith { mood ->
            inWindow.count { Mood.fromName(it.second.mood) == mood }
        }
        val recordedDays = inWindow
            .filter { Mood.fromName(it.second.mood) != null }
            .map { it.first }
            .distinct()
            .size
        val mostFrequent = counts.entries
            .sortedByDescending { it.value }
            .firstOrNull { it.value > 0 }?.key
        return MoodWindowStats(
            windowDays = windowDays,
            counts = counts,
            mostFrequentMood = mostFrequent,
            recordedMoodDays = recordedDays,
            daysWithoutMood = windowDays - recordedDays
        )
    }

    private fun textStats(entries: List<JournalEntry>): JournalTextStats {
        var totalWords = 0
        val keywordCounts = mutableMapOf<String, Int>()
        // Letters + combining marks + joiners, so Indic scripts (e.g. Malayalam
        // vowel signs and chillu sequences) stay inside their words.
        val tokenRegex = Regex("[^\\p{L}\\p{M}\\p{N}\\u200C\\u200D]+")
        entries.forEach { entry ->
            entry.text.split(tokenRegex).forEach { raw ->
                val token = raw.lowercase(Locale.ROOT)
                if (token.isEmpty()) return@forEach
                totalWords++
                if (token.length >= 3 && token !in stopWords && token.any { it.isLetter() }) {
                    keywordCounts[token] = (keywordCounts[token] ?: 0) + 1
                }
            }
        }
        val topKeywords = keywordCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(8)
            .map { it.key to it.value }
        return JournalTextStats(
            totalWords = totalWords,
            averageEntryLengthWords = if (entries.isEmpty()) 0.0 else round1(totalWords.toDouble() / entries.size),
            topKeywords = topKeywords
        )
    }

    private fun buildSummaries(
        entriesThisWeek: Int,
        entriesLastWeek: Int,
        mostFrequentMood30: Mood?,
        mostFrequentMoodCount30: Int,
        currentStreak: Int,
        longestStreak: Int,
        hasEntries: Boolean
    ): List<String> {
        if (!hasEntries) return emptyList()
        val summaries = mutableListOf<String>()
        if (entriesThisWeek > 0) {
            summaries += "You wrote $entriesThisWeek journal ${if (entriesThisWeek == 1) "entry" else "entries"} in the last 7 days."
        }
        when {
            entriesThisWeek > entriesLastWeek && entriesLastWeek > 0 ->
                summaries += "You wrote more frequently than the previous week."
            entriesThisWeek < entriesLastWeek ->
                summaries += "You wrote less frequently than the previous week."
            entriesThisWeek > 0 && entriesThisWeek == entriesLastWeek ->
                summaries += "You wrote the same number of entries as the previous week."
        }
        if (mostFrequentMood30 != null && mostFrequentMoodCount30 > 0) {
            summaries += "Your most frequently recorded mood in the last 30 days was ${mostFrequentMood30.label} " +
                "($mostFrequentMoodCount30 ${if (mostFrequentMoodCount30 == 1) "time" else "times"})."
        }
        if (currentStreak >= 2) {
            summaries += "You are on a $currentStreak-day writing streak."
        } else if (longestStreak >= 7) {
            summaries += "Your longest writing streak is $longestStreak days."
        }
        return summaries.take(4)
    }

    private fun round1(value: Double): Double = (value * 10).roundToInt() / 10.0
}
