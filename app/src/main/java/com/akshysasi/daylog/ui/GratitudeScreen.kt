package com.akshysasi.daylog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.data.GratitudeEntry
import com.akshysasi.daylog.data.gratitude.GratitudeItems
import java.time.LocalDate

/** Reusable gratitude editor for a specific date (today's inline editor mirrors this shape). */
@Composable
fun GratitudeEditorCard(
    date: LocalDate,
    initialItems: List<String>,
    initialScore: Int?,
    saveLabel: String,
    onSave: (List<String>, Int?) -> Unit
) {
    val colors = daylogColors()
    val items = remember(date) { mutableStateListOf("", "", "").apply { clear(); addAll(if (initialItems.isEmpty()) listOf("", "", "") else initialItems) } }
    var scoreValue by remember(date) { mutableStateOf(initialScore ?: 0) }

    Column {
        Text(formatFullDate(date), color = colors.muted, fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))
        Text(
            "What are you grateful for today?",
            color = Color.White, fontSize = 24.sp, lineHeight = 33.sp, fontWeight = FontWeight.Light
        )
        Spacer(Modifier.height(18.dp))
        GratitudeItemsEditor(items = items)
        Spacer(Modifier.height(16.dp))
        Text(
            "HOW DO YOU FEEL NOW, AFTER WRITING?",
            color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp
        )
        Spacer(Modifier.height(8.dp))
        ScorePicker(
            selected = scoreValue.takeIf { it > 0 },
            onSelected = { scoreValue = it ?: 0 }
        )
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PrimaryButton(
                text = saveLabel,
                enabled = items.any { it.isNotBlank() },
                onClick = { onSave(items.toList(), scoreValue.takeIf { it > 0 }) }
            )
        }
    }
}

@Composable
fun GratitudePastEntryScreen(
    viewModel: DaylogViewModel,
    dateIso: String,
    onBack: () -> Unit,
    onOpenExisting: (String) -> Unit
) {
    val colors = daylogColors()
    val date = remember(dateIso) { parseJournalDate(dateIso) ?: LocalDate.now() }
    val entries by viewModel.gratitudeEntries().collectAsState(initial = emptyList())
    val existing = entries.firstOrNull { it.date == dateIso }
    var showExistingDialog by remember(dateIso) { mutableStateOf(false) }

    LaunchedEffect(existing?.id) {
        if (existing != null) showExistingDialog = true
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Gratitude Journal", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(20.dp))
        if (existing != null) {
            Text("A gratitude entry already exists for ${formatFullDate(date)}.", color = colors.muted, fontSize = 15.sp, lineHeight = 22.sp)
        } else {
            GratitudeEditorCard(
                date = date,
                initialItems = emptyList(),
                initialScore = null,
                saveLabel = "Save gratitude",
                onSave = { items, score ->
                    viewModel.saveGratitude(dateIso, items, score) { onBack() }
                }
            )
        }
        Spacer(Modifier.height(32.dp))
    }

    if (showExistingDialog && existing != null) {
        AlertDialog(
            onDismissRequest = { showExistingDialog = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Gratitude already exists", color = Color.White) },
            text = {
                Text(
                    "There is already a gratitude entry for ${formatFullDate(date)}. Open it to edit, or choose another date.",
                    color = colors.muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showExistingDialog = false
                    onOpenExisting(dateIso)
                }) { Text("Open existing entry", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showExistingDialog = false; onBack() }) {
                    Text("Choose another date", color = colors.muted)
                }
            }
        )
    }
}

@Composable
fun GratitudeScreen(
    viewModel: DaylogViewModel,
    onBack: () -> Unit,
    onAddPastGratitude: (String) -> Unit = {},
    onOpenExistingGratitude: (String) -> Unit = {}
) {
    val colors = daylogColors()
    val today = remember { LocalDate.now() }
    val todayIso = today.toString()
    val entries by viewModel.gratitudeEntries().collectAsState(initial = emptyList())
    val todayEntry = entries.firstOrNull { it.date == todayIso }

    val todayItems = remember(todayIso) { mutableStateListOf("", "", "") }
    var scoreValue by remember(todayIso) { mutableStateOf(0) }
    var loadedForToday by remember(todayIso) { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    val editItems = remember { mutableStateListOf<String>() }
    var editScoreValue by remember { mutableStateOf(0) }
    var deleteTarget by remember { mutableStateOf<GratitudeEntry?>(null) }
    var showPastPicker by remember { mutableStateOf(false) }
    var existingGratitudeDate by remember { mutableStateOf<LocalDate?>(null) }

    LaunchedEffect(todayEntry) {
        if (!loadedForToday && todayEntry != null) {
            val decoded = GratitudeItems.decode(todayEntry.responseText)
            todayItems.clear()
            todayItems.addAll(if (decoded.isEmpty()) listOf("", "", "") else decoded)
            scoreValue = todayEntry.emotionalScore ?: 0
            loadedForToday = true
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Gratitude Journal", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(8.dp))
        Text(formatFullDate(today), color = colors.muted, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        Text(
            if (todayEntry == null) "Not yet today — a moment of appreciation is waiting."
            else "Done for today. Thank you for noticing.",
            color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { showPastPicker = true }) {
                Text("Add Past Gratitude", color = colors.accent, fontSize = 14.sp)
                Text("  +", color = colors.muted, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(16.dp))

        Text(
            "What are you grateful for today?",
            color = Color.White, fontSize = 24.sp, lineHeight = 33.sp, fontWeight = FontWeight.Light
        )
        Spacer(Modifier.height(18.dp))
        GratitudeItemsEditor(items = todayItems)
        Spacer(Modifier.height(16.dp))
        Text(
            "HOW DO YOU FEEL NOW, AFTER WRITING?",
            color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp
        )
        Spacer(Modifier.height(8.dp))
        ScorePicker(
            selected = scoreValue.takeIf { it > 0 },
            onSelected = { scoreValue = it ?: 0 }
        )
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton(
                text = if (todayEntry == null) "Save gratitude" else "Save changes",
                enabled = todayItems.any { it.isNotBlank() },
                onClick = {
                    viewModel.saveGratitude(
                        date = todayIso,
                        items = todayItems.toList(),
                        emotionalScore = scoreValue.takeIf { it > 0 }
                    ) { loadedForToday = true }
                }
            )
        }
        Text(
            "Tip: write your diary entry first, then come here — SOHO compares the two scores in Insights.",
            color = colors.faint, fontSize = 12.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(top = 10.dp)
        )

        Spacer(Modifier.height(32.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(20.dp))
        SectionLabel("PREVIOUS GRATITUDE")
        Spacer(Modifier.height(12.dp))
        val history = entries.filter { it.date != todayIso }
        if (entries.isEmpty()) {
            Text("No gratitude entries yet.", color = colors.muted, fontSize = 14.sp)
        } else if (history.isEmpty()) {
            Text("Today’s entry will live here in your history.", color = colors.muted, fontSize = 14.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                history.forEach { entry ->
                    if (editingId == entry.id) {
                        NoirCard(Modifier.fillMaxWidth()) {
                            Text(
                                formatJournalHeading(entry.date),
                                color = colors.accent, fontSize = 12.sp,
                                letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(14.dp))
                            GratitudeItemsEditor(items = editItems)
                            Spacer(Modifier.height(14.dp))
                            Text("EMOTIONAL SCORE · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Spacer(Modifier.height(8.dp))
                            ScorePicker(
                                selected = editScoreValue.takeIf { it > 0 },
                                onSelected = { editScoreValue = it ?: 0 }
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { editingId = null }) { Text("Cancel", color = colors.muted) }
                                PrimaryButton(
                                    text = "Save changes",
                                    enabled = editItems.any { it.isNotBlank() },
                                    onClick = {
                                        viewModel.updateGratitude(
                                            entry.id, editItems.toList(), editScoreValue.takeIf { it > 0 }
                                        ) { editingId = null }
                                    }
                                )
                            }
                        }
                    } else {
                        NoirCard(Modifier.fillMaxWidth()) {
                            Text(
                                formatJournalHeading(entry.date),
                                color = colors.accent, fontSize = 12.sp,
                                letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(10.dp))
                            GratitudeItems.displayLines(entry.responseText).forEach { line ->
                                Text(
                                    line,
                                    color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 22.sp,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                            entry.emotionalScore?.let { score ->
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "After gratitude: $score/10 · ${scoreLabel(score)}",
                                    color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    editingId = entry.id
                                    editItems.clear()
                                    val decoded = GratitudeItems.decode(entry.responseText)
                                    editItems.addAll(if (decoded.isEmpty()) listOf("") else decoded)
                                    editScoreValue = entry.emotionalScore ?: 0
                                }) { Text("Edit", color = colors.accent, fontSize = 13.sp) }
                                TextButton(onClick = { deleteTarget = entry }) {
                                    Text("Delete", color = colors.danger, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }

    if (showPastPicker) {
        PastDatePickerDialog(
            title = "Add past gratitude",
            onDismiss = { showPastPicker = false },
            onDatePicked = { picked ->
                showPastPicker = false
                val exists = entries.any { it.date == picked.toString() }
                if (exists) existingGratitudeDate = picked else onAddPastGratitude(picked.toString())
            }
        )
    }

    existingGratitudeDate?.let { date ->
        AlertDialog(
            onDismissRequest = { existingGratitudeDate = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Gratitude already exists", color = Color.White) },
            text = {
                Text(
                    "There is already a gratitude entry for ${formatFullDate(date)}. Open it to edit, or choose another date.",
                    color = colors.muted
                )
            },
            confirmButton = {
                TextButton(onClick = { existingGratitudeDate = null; onOpenExistingGratitude(date.toString()) }) {
                    Text("Open existing entry", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { existingGratitudeDate = null; showPastPicker = true }) {
                    Text("Choose another date", color = colors.muted)
                }
            }
        )
    }

    deleteTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete this gratitude entry?", color = Color.White) },
            text = { Text("Your gratitude entry for ${formatJournalHeading(entry.date)} will be permanently removed.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteGratitude(entry.id); deleteTarget = null }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = colors.accent) }
            }
        )
    }
}

@Composable
private fun GratitudeItemsEditor(items: MutableList<String>) {
    val colors = daylogColors()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEachIndexed { index, item ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Text("•", color = colors.accent, fontSize = 18.sp, modifier = Modifier.padding(top = 14.dp))
                Text(
                    GratitudeItems.PREFIX,
                    color = Color.White, fontSize = 15.sp,
                    modifier = Modifier.padding(start = 8.dp, top = 16.dp)
                )
                OutlinedTextField(
                    value = item,
                    onValueChange = { items[index] = it },
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                    placeholder = { Text("…", color = colors.muted) },
                    shape = RoundedCornerShape(14.dp),
                    colors = daylogFieldColors()
                )
                if (items.size > 1) {
                    IconButton(onClick = { items.removeAt(index) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove item", tint = colors.muted)
                    }
                }
            }
        }
        TextButton(
            onClick = { if (items.size < 10) items.add("") },
            enabled = items.size < 10
        ) { Text("+ Add another", color = colors.accent, fontSize = 13.sp) }
    }
}
