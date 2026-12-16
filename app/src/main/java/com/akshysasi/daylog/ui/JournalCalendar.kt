package com.akshysasi.daylog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun JournalCalendar(
    entryDates: Set<LocalDate>,
    displayedMonth: YearMonth,
    today: LocalDate,
    onMonthChange: (YearMonth) -> Unit,
    onDateTap: (LocalDate) -> Unit
) {
    val colors = daylogColors()
    val grid = JournalCalendarUtils.monthGrid(displayedMonth)
    val canGoNext = displayedMonth < YearMonth.from(today)

    NoirCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonthChange(displayedMonth.minusMonths(1)) }) {
                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month", tint = colors.accent)
            }
            Text(
                displayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onMonthChange(displayedMonth.plusMonths(1)) }, enabled = canGoNext) {
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = "Next month",
                    tint = if (canGoNext) colors.accent else colors.faint
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            JournalCalendarUtils.weekdayInitials.forEach { initial ->
                Text(
                    initial,
                    color = colors.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Column {
            grid.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { cell ->
                        Box(Modifier.weight(1f).height(52.dp), contentAlignment = Alignment.Center) {
                            if (cell != null) {
                                CalendarDayCell(
                                    date = cell,
                                    isToday = cell == today,
                                    hasEntry = cell in entryDates,
                                    onTap = { onDateTap(cell) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(date: LocalDate, isToday: Boolean, hasEntry: Boolean, onTap: () -> Unit) {
    val colors = daylogColors()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onTap() }.padding(vertical = 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(34.dp)
                .background(if (isToday) colors.accent.copy(alpha = 0.18f) else Color.Transparent, CircleShape)
        ) {
            Text(
                date.dayOfMonth.toString(),
                color = if (isToday) colors.accent else Color.White.copy(alpha = 0.9f),
                fontSize = 15.sp,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
            )
        }
        Spacer(Modifier.height(4.dp))
        if (hasEntry) {
            Box(Modifier.size(5.dp).background(colors.accent, CircleShape))
        } else {
            Spacer(Modifier.height(5.dp))
        }
    }
}
