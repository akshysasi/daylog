package com.akshysasi.daylog.ui

import com.akshysasi.daylog.data.GratitudeEntry
import com.akshysasi.daylog.data.JournalEntry
import java.time.LocalDate
import kotlin.math.roundToInt

data class GratitudePair(
    val date: LocalDate,
    val diaryScore: Int,
    val gratitudeScore: Int,
    val difference: Int,
    val outOfOrder: Boolean
)

data class ImpactWindow(
    val pairedDays: Int,
    val averageDiaryScore: Double?,
    val averageGratitudeScore: Double?,
    val averageDifference: Double?,
    val improvedCount: Int,
    val declinedCount: Int,
    val unchangedCount: Int,
    val improvedPercent: Int,
    val declinedPercent: Int,
    val unchangedPercent: Int
)

data class GratitudeImpact(
    val pairs: List<GratitudePair>,
    val outOfOrderCount: Int,
    val last30Days: ImpactWindow,
    val last7Days: ImpactWindow,
    val last90Days: ImpactWindow,
    val currentWeek: ImpactWindow,
    val currentMonth: ImpactWindow,
    /** The most recent valid (sequential) pair, for summaries. */
    val latestPair: GratitudePair?
)

/**
 * Before/after emotional comparison.
 *
 * A pair is "sequential" (counted in the primary statistics) only when both
 * scores exist for the same date AND the gratitude score was recorded at or
 * after the diary score. Pairs recorded out of order are reported separately
 * and never silently presented as before/after. Missing scores are never
 * treated as zero, and averages cover paired days only.
 */
object GratitudeImpactCalculator {

    fun pairs(entries: List<JournalEntry>, gratitudes: List<GratitudeEntry>): List<GratitudePair> {
        val gratitudeByDate = gratitudes.associateBy { it.date }
        return entries.mapNotNull { entry ->
            val diaryScore = entry.emotionalScore ?: return@mapNotNull null
            val gratitude = gratitudeByDate[entry.date] ?: return@mapNotNull null
            val gratitudeScore = gratitude.emotionalScore ?: return@mapNotNull null
            val date = parseJournalDate(entry.date) ?: return@mapNotNull null
            val diaryAt = entry.emotionalScoreAt
            val gratitudeAt = gratitude.emotionalScoreAt
            val outOfOrder = diaryAt == null || gratitudeAt == null || gratitudeAt < diaryAt
            GratitudePair(
                date = date,
                diaryScore = diaryScore,
                gratitudeScore = gratitudeScore,
                difference = gratitudeScore - diaryScore,
                outOfOrder = outOfOrder
            )
        }.sortedBy { it.date }
    }

    fun calculate(entries: List<JournalEntry>, gratitudes: List<GratitudeEntry>, today: LocalDate): GratitudeImpact {
        val allPairs = pairs(entries, gratitudes)
        val sequential = allPairs.filter { !it.outOfOrder }

        fun window(pairsInWindow: List<GratitudePair>): ImpactWindow {
            if (pairsInWindow.isEmpty()) {
                return ImpactWindow(0, null, null, null, 0, 0, 0, 0, 0, 0)
            }
            val improved = pairsInWindow.count { it.difference > 0 }
            val declined = pairsInWindow.count { it.difference < 0 }
            val unchanged = pairsInWindow.size - improved - declined
            fun pct(count: Int) = (count * 100.0 / pairsInWindow.size).roundToInt()
            return ImpactWindow(
                pairedDays = pairsInWindow.size,
                averageDiaryScore = round1(pairsInWindow.map { it.diaryScore }.average()),
                averageGratitudeScore = round1(pairsInWindow.map { it.gratitudeScore }.average()),
                averageDifference = round1(pairsInWindow.map { it.difference }.average()),
                improvedCount = improved,
                declinedCount = declined,
                unchangedCount = unchanged,
                improvedPercent = pct(improved),
                declinedPercent = pct(declined),
                unchangedPercent = pct(unchanged)
            )
        }

        fun lastDays(days: Int): List<GratitudePair> {
            val start = today.minusDays((days - 1).toLong())
            return sequential.filter { !it.date.isBefore(start) && !it.date.isAfter(today) }
        }

        val weekStart = mondayOfWeek(today)
        val weekEnd = weekStart.plusDays(6)
        val monthStart = today.withDayOfMonth(1)
        val monthEnd = monthStart.plusMonths(1).minusDays(1)

        return GratitudeImpact(
            pairs = sequential,
            outOfOrderCount = allPairs.count { it.outOfOrder },
            last30Days = window(lastDays(30)),
            last7Days = window(lastDays(7)),
            last90Days = window(lastDays(90)),
            currentWeek = window(sequential.filter { !it.date.isBefore(weekStart) && !it.date.isAfter(weekEnd) }),
            currentMonth = window(sequential.filter { !it.date.isBefore(monthStart) && !it.date.isAfter(monthEnd) }),
            latestPair = sequential.lastOrNull()
        )
    }

    private fun round1(value: Double): Double = (value * 10).roundToInt() / 10.0
}
