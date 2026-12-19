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
import com.akshysasi.daylog.data.GratitudeEntry
import com.akshysasi.daylog.data.gratitude.GratitudePrompts
import com.akshysasi.daylog.data.guided.PromptSelector
import java.time.LocalDate

@Composable
fun GratitudeScreen(viewModel: DaylogViewModel, onBack: () -> Unit) {
    val colors = daylogColors()
    val today = remember { LocalDate.now() }
    val todayIso = today.toString()
    val entries by viewModel.gratitudeEntries().collectAsState(initial = emptyList())
    val todayEntry = entries.firstOrNull { it.date == todayIso }

    var promptOffset by rememberSaveable { mutableStateOf(0) }
    var responseText by rememberSaveable { mutableStateOf("") }
    var scoreValue by rememberSaveable { mutableStateOf(0) }
    var loadedForToday by remember(todayIso) { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var editText by remember { mutableStateOf("") }
    var editScoreValue by remember { mutableStateOf(0) }
    var deleteTarget by remember { mutableStateOf<GratitudeEntry?>(null) }

    LaunchedEffect(todayEntry) {
        if (!loadedForToday && todayEntry != null) {
            responseText = todayEntry.responseText
            scoreValue = todayEntry.emotionalScore ?: 0
            loadedForToday = true
        }
    }

    val recentPromptIds = remember(entries, today) {
        val weekAgo = today.minusDays(6).toString()
        entries.filter { it.date >= weekAgo && it.date <= todayIso }.map { it.promptId }
    }
    val orderedPrompts = PromptSelector.rotate(GratitudePrompts.ALL, { it.id }, recentPromptIds, today)
    val draftPrompt = orderedPrompts[Math.floorMod(promptOffset, orderedPrompts.size)]
    val activePromptId = todayEntry?.promptId ?: draftPrompt.id
    val activePromptText = todayEntry?.promptText ?: draftPrompt.text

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
        Spacer(Modifier.height(28.dp))

        SectionLabel("TODAY’S PROMPT")
        Spacer(Modifier.height(12.dp))
        Text(activePromptText, color = Color.White, fontSize = 24.sp, lineHeight = 33.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(
            value = responseText,
            onValueChange = { responseText = it },
            modifier = Modifier.fillMaxWidth().height(140.dp),
            placeholder = { Text("Write what you are grateful for…", color = colors.muted) },
            shape = RoundedCornerShape(18.dp),
            colors = daylogFieldColors()
        )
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (todayEntry == null) {
                TextButton(onClick = { promptOffset++ }) { Text("Another prompt", color = colors.muted) }
            } else {
                Spacer(Modifier.height(0.dp))
            }
            PrimaryButton(
                text = if (todayEntry == null) "Save gratitude" else "Save changes",
                enabled = responseText.isNotBlank(),
                onClick = {
                    viewModel.saveGratitude(
                        date = todayIso,
                        promptId = activePromptId,
                        promptText = activePromptText,
                        responseText = responseText,
                        emotionalScore = scoreValue.takeIf { it > 0 }
                    )
                    loadedForToday = true
                }
            )
        }
        Text(
            "Tip: write your diary entry first, then come here — Daylog compares the two scores in Insights.",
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
                            Text(entry.promptText, color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = editText, onValueChange = { editText = it },
                                modifier = Modifier.fillMaxWidth().height(110.dp),
                                shape = RoundedCornerShape(14.dp), colors = daylogFieldColors()
                            )
                            Spacer(Modifier.height(12.dp))
                            Text("EMOTIONAL SCORE · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Spacer(Modifier.height(8.dp))
                            ScorePicker(
                                selected = editScoreValue.takeIf { it > 0 },
                                onSelected = { editScoreValue = it ?: 0 }
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { editingId = null }) { Text("Cancel", color = colors.muted) }
                                TextButton(
                                    onClick = {
                                        viewModel.updateGratitude(entry.id, editText, editScoreValue.takeIf { it > 0 })
                                        editingId = null
                                    },
                                    enabled = editText.isNotBlank()
                                ) { Text("Save", color = if (editText.isNotBlank()) colors.accent else colors.muted) }
                            }
                        }
                    } else {
                        NoirCard(Modifier.fillMaxWidth()) {
                            Text(
                                formatJournalHeading(entry.date),
                                color = colors.accent, fontSize = 12.sp,
                                letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(entry.promptText, color = colors.muted, fontSize = 13.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                entry.responseText,
                                color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 22.sp,
                                maxLines = 4
                            )
                            entry.emotionalScore?.let { score ->
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "After gratitude: $score/10 · ${scoreLabel(score)}",
                                    color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    editingId = entry.id
                                    editText = entry.responseText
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
