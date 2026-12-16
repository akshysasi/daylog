package com.akshysasi.daylog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Text("Insights", color = Color.White, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(8.dp))
        Text("A quiet look at your consistency.", color = colors.muted, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(32.dp))

        if (entries == null || routines == null || completions == null) {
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

        Spacer(Modifier.height(32.dp))
        Text("A quiet moment, kept for you.", color = colors.faint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 16.dp))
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
