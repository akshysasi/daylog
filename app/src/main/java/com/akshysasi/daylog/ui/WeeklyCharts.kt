package com.akshysasi.daylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/**
 * Minimal Mon-Sun bar chart drawn from real values.
 * [values] must have 7 entries; [maxValue] scales the bars (values above it clamp).
 */
@Composable
fun WeekBars(values: List<Int>, maxValue: Int, todayIndex: Int, barHeight: Dp = 64.dp) {
    val colors = daylogColors()
    val initials = JournalCalendarUtils.weekdayInitials
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(barHeight), verticalAlignment = Alignment.Bottom) {
            values.take(7).forEachIndexed { index, value ->
                val fraction = if (maxValue <= 0) 0f else (value.toFloat() / maxValue).coerceIn(0f, 1f)
                val height = (6 + 52 * fraction).dp
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier.height(height).fillMaxWidth(fraction = 0.55f)
                            .background(
                                if (value > 0) colors.accent else colors.border,
                                RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                            )
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            initials.take(7).forEachIndexed { index, initial ->
                val isToday = index == todayIndex
                Text(
                    initial,
                    color = if (isToday) colors.accent else colors.muted,
                    fontSize = 11.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

fun weekDayIndex(today: LocalDate): Int = today.dayOfWeek.value - 1 // Monday = 0
