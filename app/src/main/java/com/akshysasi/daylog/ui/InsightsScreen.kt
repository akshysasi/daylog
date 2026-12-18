package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Future-ready sections: weekly routine completion, monthly consistency,
// journal frequency and streaks can be added below without restructuring.
@Composable
fun InsightsScreen(viewModel: DaylogViewModel) {
    val colors = daylogColors()
    val today = remember { LocalDate.now() }
    val entries by viewModel.journalHistory().collectAsState(initial = null)
    val routines by viewModel.routines().collectAsState(initial = null)
    val completions by viewModel.allCompletions().collectAsState(initial = null)
    val reflections by viewModel.allReflections().collectAsState(initial = null)
    val settings by viewModel.settings.collectAsState()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Text("Insights", color = Color.White, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(8.dp))
        Text("A quiet look at your consistency.", color = colors.muted, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(32.dp))

        if (entries == null || routines == null || completions == null || reflections == null) {
            Box(Modifier.fillMaxWidth().padding(vertical = 64.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            return@Column
        }

        val stats = remember(entries, routines, completions, today) {
            InsightsCalculator.calculate(entries!!, routines!!, completions!!, today)
        }

        SectionLabel("JOURNAL")
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(104.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(
                label = "TOTAL ENTRIES",
                value = stats.totalEntries.toString(),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "THIS WEEK",
                value = stats.entriesThisWeek.toString(),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().height(104.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(
                label = "THIS MONTH",
                value = stats.entriesThisMonth.toString(),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "MOST RECENT",
                value = stats.mostRecentEntryDate?.format(
                    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
                ) ?: "—",
                valueFontSize = 18.sp,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(36.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(24.dp))
        SectionLabel("TODAY’S ROUTINES")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${stats.completionPercentToday}%", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Light)
                Column(Modifier.padding(start = 20.dp)) {
                    Text(
                        "${stats.completedToday} of ${stats.totalRoutines}",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 16.sp,
                        lineHeight = 22.sp
                    )
                    Text(
                        if (stats.totalRoutines == 0) "No routines yet" else "routines completed today",
                        color = colors.muted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(
                progress = { stats.completionPercentToday / 100f },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = colors.accent,
                trackColor = colors.border
            )
            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = colors.border)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total routines", color = colors.muted, fontSize = 14.sp)
                Text(stats.totalRoutines.toString(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        val weekly = remember(entries, routines, completions, today) {
            WeeklyInsightsCalculator.calculate(entries!!, routines!!, completions!!, today)
        }
        val journalInsights = remember(entries, reflections, today, settings.textAnalysisEnabled) {
            JournalInsightsCalculator.calculate(entries!!, reflections!!, today, settings.textAnalysisEnabled)
        }
        val todayIndex = weekDayIndex(today)

        Spacer(Modifier.height(36.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(24.dp))
        SectionLabel("THIS WEEK")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Journal activity", color = Color.White, fontSize = 16.sp)
                    Text(
                        "${weekly.journalEntriesThisWeek} entries · ${weekly.moodDaysThisWeek} mood days",
                        color = colors.muted, fontSize = 13.sp
                    )
                }
                Text(weekly.journalEntriesThisWeek.toString(), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light)
            }
            Spacer(Modifier.height(20.dp))
            WeekBars(values = weekly.journalActivityByDay, maxValue = 1, todayIndex = todayIndex)
        }
        Spacer(Modifier.height(10.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Routine completion", color = Color.White, fontSize = 16.sp)
                    Text(
                        "${weekly.totalRoutineCompletionsThisWeek} completions this week",
                        color = colors.muted, fontSize = 13.sp
                    )
                }
                Text("${weekly.overallRoutinePercentThisWeek}%", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light)
            }
            Spacer(Modifier.height(20.dp))
            WeekBars(values = weekly.routinePercentByDay, maxValue = 100, todayIndex = todayIndex)
            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = colors.border)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Best routine this week", color = colors.muted, fontSize = 14.sp)
                Text(
                    weekly.bestRoutineThisWeek?.let { "${it.title} · ${it.completedCount}" } ?: "—",
                    color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }

        var moodWindowDays by rememberSaveable { mutableStateOf(30) }
        val moodWindow = journalInsights.moodWindows[moodWindowDays]

        Spacer(Modifier.height(36.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(24.dp))
        SectionLabel("MOOD TRENDS")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 30, 90).forEach { days ->
                    val selected = moodWindowDays == days
                    Surface(
                        onClick = { moodWindowDays = days },
                        color = if (selected) colors.accent else colors.surface,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "${days}d",
                                color = if (selected) colors.onAccent else colors.muted,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (moodWindow != null) {
                val maxCount = moodWindow.counts.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                com.akshysasi.daylog.data.Mood.entries.forEach { mood ->
                    val count = moodWindow.counts[mood] ?: 0
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(mood.label, color = colors.muted, fontSize = 13.sp, modifier = Modifier.width(64.dp))
                        Box(
                            Modifier.weight(1f).height(8.dp)
                                .background(colors.border, RoundedCornerShape(999.dp))
                        ) {
                            if (count > 0) {
                                Box(
                                    Modifier.fillMaxWidth(count.toFloat() / maxCount).height(8.dp)
                                        .background(colors.accent, RoundedCornerShape(999.dp))
                                )
                            }
                        }
                        Text(
                            count.toString(),
                            color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(36.dp).padding(start = 10.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Most frequent: ${moodWindow.mostFrequentMood?.label ?: "—"}",
                    color = colors.muted, fontSize = 13.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Days without a recorded mood: ${moodWindow.daysWithoutMood}",
                    color = colors.muted, fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionLabel("WRITING PATTERNS")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            InsightStatRow("Average entries per week", String.format(Locale.getDefault(), "%.1f", journalInsights.averageEntriesPerWeek))
            InsightStatRow("Current writing streak", "${journalInsights.currentWritingStreak} days")
            InsightStatRow("Longest writing streak", "${journalInsights.longestWritingStreak} days")
            InsightStatRow(
                "Most active weekday",
                journalInsights.mostActiveWeekday?.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()) ?: "—"
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = colors.border)
            Spacer(Modifier.height(14.dp))
            Text("Monthly entries · last 6 months", color = colors.muted, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            MonthlyActivityBars(journalInsights.monthlyActivity)
        }

        if (journalInsights.reflections.totalResponses > 0) {
            Spacer(Modifier.height(28.dp))
            SectionLabel("REFLECTIONS")
            Spacer(Modifier.height(12.dp))
            NoirCard(Modifier.fillMaxWidth()) {
                InsightStatRow("Total reflection responses", journalInsights.reflections.totalResponses.toString())
                InsightStatRow("Responses in last 7 days", journalInsights.reflections.responsesLast7Days.toString())
                InsightStatRow("Prompt categories explored", journalInsights.reflections.categoriesExplored.toString())
                journalInsights.reflections.mostAnsweredPrompt?.let { prompt ->
                    Spacer(Modifier.height(10.dp))
                    Text("Most answered prompt", color = colors.muted, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("“$prompt”", color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionLabel("TEXT PATTERNS")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            if (!settings.textAnalysisEnabled) {
                Text(
                    "Text analysis is off, so your journal words are not processed for patterns. Basic counts above still use dates and recorded moods only.",
                    color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp
                )
            } else if (journalInsights.textStats != null) {
                val textStats = journalInsights.textStats
                InsightStatRow("Total words written", textStats.totalWords.toString())
                InsightStatRow("Average words per entry", String.format(Locale.getDefault(), "%.1f", textStats.averageEntryLengthWords))
                if (textStats.topKeywords.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text("Frequently used words", color = colors.muted, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        textStats.topKeywords.chunked(3).forEach { chunk ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                chunk.forEach { (word, count) ->
                                    Surface(
                                        color = colors.surface,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.dp, colors.border),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                "$word · $count",
                                                color = colors.accent, fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 10.dp),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Simple word frequency only — patterns in your writing, not conclusions about you.",
                    color = colors.faint, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }

        if (journalInsights.summaries.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            SectionLabel("SUMMARY")
            Spacer(Modifier.height(12.dp))
            NoirCard(Modifier.fillMaxWidth()) {
                journalInsights.summaries.forEachIndexed { index, summary ->
                    if (index > 0) Spacer(Modifier.height(8.dp))
                    Text("·  $summary", color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }

        Spacer(Modifier.height(32.dp))
        Text("A quiet moment, kept for you.", color = colors.faint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 16.dp))
    }
}

@Composable
private fun InsightStatRow(label: String, value: String) {
    val colors = daylogColors()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = colors.muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MonthlyActivityBars(monthly: List<Pair<java.time.YearMonth, Int>>) {
    val colors = daylogColors()
    val maxCount = (monthly.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(84.dp), verticalAlignment = Alignment.Bottom) {
        monthly.forEach { (month, count) ->
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                val barHeight = (6 + 44 * count.toFloat() / maxCount).dp
                Box(
                    Modifier.width(22.dp).height(barHeight)
                        .background(if (count > 0) colors.accent else colors.border, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    month.format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault())),
                    color = colors.muted, fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueFontSize: androidx.compose.ui.unit.TextUnit = 30.sp
) {
    val colors = daylogColors()
    NoirCard(modifier) {
        SectionLabel(label)
        Spacer(Modifier.height(12.dp))
        Text(value, color = Color.White, fontSize = valueFontSize, fontWeight = FontWeight.Light)
    }
}
