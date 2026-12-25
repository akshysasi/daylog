package com.akshysasi.daylog.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Future dates are never selectable in past-entry flows. */
private class PastOrTodayDates(private val today: LocalDate) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val date = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return !date.isAfter(today)
    }

    override fun isSelectableYear(year: Int): Boolean = year <= today.year
}

/** Shared calendar picker for “Add Past Entry” / “Add Past Gratitude” (today or earlier only). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastDatePickerDialog(
    title: String,
    onDismiss: () -> Unit,
    onDatePicked: (LocalDate) -> Unit
) {
    val colors = daylogColors()
    val today = LocalDate.now()
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = PastOrTodayDates(today)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = colors.surface),
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = dateState.selectedDateMillis
                    if (millis != null) {
                        onDatePicked(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    } else {
                        onDismiss()
                    }
                }
            ) { Text("Continue", color = colors.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.muted) }
        }
    ) {
        Text(
            title,
            color = Color.White, fontSize = 16.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
        DatePicker(
            state = dateState,
            colors = androidx.compose.material3.DatePickerDefaults.colors(
                containerColor = colors.surface,
                headlineContentColor = Color.White,
                titleContentColor = colors.muted,
                weekdayContentColor = colors.muted,
                subheadContentColor = Color.White,
                navigationContentColor = colors.accent,
                selectedDayContainerColor = colors.accent,
                selectedDayContentColor = colors.onAccent,
                todayDateBorderColor = colors.accent,
                todayContentColor = colors.accent,
                dayContentColor = Color.White,
                disabledDayContentColor = colors.faint,
                selectedYearContentColor = colors.onAccent,
                selectedYearContainerColor = colors.accent,
                yearContentColor = Color.White,
                currentYearContentColor = colors.accent,
                dividerColor = colors.border
            ),
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}
