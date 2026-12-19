package com.akshysasi.daylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

@Composable
fun HabitTrackerScreen(viewModel: DaylogViewModel, onBack: () -> Unit) {
    val colors = daylogColors()
    val routines by viewModel.routines().collectAsState(initial = emptyList())
    val completions by viewModel.allCompletions().collectAsState(initial = emptyList())
    val today = remember { LocalDate.now() }
    val last7Days = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Habit Tracker", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(20.dp))
        RoutinesSection(viewModel)

        if (routines.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            HorizontalDivider(color = colors.border)
            Spacer(Modifier.height(20.dp))
            SectionLabel("LAST 7 DAYS")
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                routines.forEach { routine ->
                    val doneDates = completions
                        .filter { it.routineId == routine.id && it.completed }
                        .map { it.date }
                        .toSet()
                    NoirCard(Modifier.fillMaxWidth()) {
                        Text(routine.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            last7Days.forEach { day ->
                                val done = day.toString() in doneDates
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        Modifier.size(18.dp)
                                            .background(if (done) colors.accent else Color.Transparent, CircleShape)
                                            .border(1.dp, if (done) colors.accent else colors.border, CircleShape)
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        dayOfWeekInitial(day),
                                        color = if (day == today) colors.accent else colors.muted,
                                        fontSize = 10.sp,
                                        fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

private fun dayOfWeekInitial(date: LocalDate): String = when (date.dayOfWeek) {
    java.time.DayOfWeek.MONDAY -> "M"
    java.time.DayOfWeek.TUESDAY -> "T"
    java.time.DayOfWeek.WEDNESDAY -> "W"
    java.time.DayOfWeek.THURSDAY -> "T"
    java.time.DayOfWeek.FRIDAY -> "F"
    java.time.DayOfWeek.SATURDAY -> "S"
    java.time.DayOfWeek.SUNDAY -> "S"
}
