package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.data.JournalEntry
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun JournalScreen(
    viewModel: DaylogViewModel,
    onOpenEntry: (String) -> Unit,
    onWriteFirstEntry: () -> Unit,
    onWriteEntryForDate: (String) -> Unit,
    onOpenSearch: () -> Unit = {}
) {
    val colors = daylogColors()
    val entries by viewModel.journalHistory().collectAsState(initial = null)
    var mode by rememberSaveable { mutableStateOf("calendar") }
    var displayedMonthName by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var writePromptDate by remember { mutableStateOf<LocalDate?>(null) }
    var showPastPicker by remember { mutableStateOf(false) }
    var existingEntryDate by remember { mutableStateOf<LocalDate?>(null) }
    val today = remember { LocalDate.now() }
    val displayedMonth = remember(displayedMonthName) {
        runCatching { YearMonth.parse(displayedMonthName) }.getOrElse { YearMonth.from(today) }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(32.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column {
                Text("Journal", color = Color.White, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Light)
                Spacer(Modifier.height(8.dp))
                Text("Every entry, kept in order.", color = colors.muted, fontSize = 15.sp, lineHeight = 22.sp)
            }
            Row(verticalAlignment = Alignment.Top) {
                IconButton(onClick = { showPastPicker = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Add past entry", tint = colors.muted)
                }
                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Filled.Search, contentDescription = "Search journal", tint = colors.muted)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        JournalViewToggle(
            mode = mode,
            onModeChange = { mode = it }
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { showPastPicker = true }) {
                Text("Add Past Entry", color = colors.accent, fontSize = 14.sp)
                Text("  +", color = colors.muted, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(6.dp))

        when {
            entries == null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            mode == "calendar" -> {
                val entryDates = remember(entries) { JournalCalendarUtils.entryDatesInMonth(entries!!, displayedMonth) }
                val monthLabel = displayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    JournalCalendar(
                        entryDates = entryDates,
                        displayedMonth = displayedMonth,
                        today = today,
                        onMonthChange = { displayedMonthName = it.toString() },
                        onDateTap = { date ->
                            if (date in entryDates) onOpenEntry(date.toString()) else writePromptDate = date
                        }
                    )
                    Spacer(Modifier.height(24.dp))
                    SectionLabel("ENTRIES IN ${monthLabel.uppercase(Locale.getDefault())}")
                    Spacer(Modifier.height(12.dp))
                    val monthEntries = entries!!.filter { it.date.startsWith(displayedMonth.toString()) }
                    if (monthEntries.isEmpty()) {
                        Text(
                            "No entries in $monthLabel yet. Tap a date to write one.",
                            color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            monthEntries.forEach { entry ->
                                JournalEntryCard(entry = entry, onClick = { onOpenEntry(entry.date) })
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
            entries!!.isEmpty() -> EmptyState(
                title = "No entries yet.",
                subtitle = "Your thoughts deserve a place here.",
                actionText = "Write your first entry",
                onAction = onWriteFirstEntry
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(entries!!, key = { it.date }) { entry ->
                    JournalEntryCard(entry = entry, onClick = { onOpenEntry(entry.date) })
                }
            }
        }
    }

    if (showPastPicker) {
        PastDatePickerDialog(
            title = "Add past entry",
            onDismiss = { showPastPicker = false },
            onDatePicked = { picked ->
                showPastPicker = false
                val exists = entries.orEmpty().any { it.date == picked.toString() }
                if (exists) existingEntryDate = picked else onWriteEntryForDate(picked.toString())
            }
        )
    }

    existingEntryDate?.let { date ->
        AlertDialog(
            onDismissRequest = { existingEntryDate = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Entry already exists", color = Color.White) },
            text = {
                Text(
                    "There is already a journal entry for ${formatFullDate(date)}. Open it to edit, or choose another date.",
                    color = colors.muted
                )
            },
            confirmButton = {
                TextButton(onClick = { existingEntryDate = null; onOpenEntry(date.toString()) }) {
                    Text("Open existing entry", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { existingEntryDate = null; showPastPicker = true }) {
                    Text("Choose another date", color = colors.muted)
                }
            }
        )
    }

    writePromptDate?.let { date ->
        AlertDialog(
            onDismissRequest = { writePromptDate = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Write an entry?", color = Color.White) },
            text = { Text("No entry saved for ${formatFullDate(date)} yet.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { writePromptDate = null; onWriteEntryForDate(date.toString()) }) {
                    Text("Write entry", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { writePromptDate = null }) { Text("Cancel", color = colors.accent) }
            }
        )
    }
}

@Composable
private fun JournalViewToggle(mode: String, onModeChange: (String) -> Unit) {
    val colors = daylogColors()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("calendar" to "Calendar", "list" to "History").forEach { (value, label) ->
            val selected = mode == value
            Surface(
                onClick = { onModeChange(value) },
                color = if (selected) colors.accent else colors.surface,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                modifier = Modifier.weight(1f).height(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        label,
                        color = if (selected) colors.onAccent else colors.muted,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun JournalEntryCard(entry: JournalEntry, onClick: () -> Unit) {
    val colors = daylogColors()
    val preview = entry.text.trim()
    NoirCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                formatJournalHeading(entry.date),
                color = colors.accent,
                fontSize = 12.sp,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text("›", color = colors.muted, fontSize = 20.sp)
        }
        Spacer(Modifier.height(8.dp))
        if (preview.isEmpty()) {
            Text("Empty entry", color = colors.muted, fontSize = 15.sp, fontStyle = FontStyle.Italic)
        } else {
            Text(
                preview,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (entry.mood != null) {
            Spacer(Modifier.height(10.dp))
            MoodMarker(entry.mood)
        }
    }
}
