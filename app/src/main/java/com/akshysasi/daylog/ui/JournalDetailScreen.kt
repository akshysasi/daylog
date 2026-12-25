package com.akshysasi.daylog.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import kotlinx.coroutines.delay

@Composable
fun JournalDetailScreen(viewModel: DaylogViewModel, date: String, onBack: () -> Unit, createIfMissing: Boolean = false) {
    val colors = daylogColors()
    val entry by viewModel.journalFor(date).collectAsState(initial = null)
    var editing by remember(date) { mutableStateOf(false) }
    var editedText by remember(date) { mutableStateOf("") }
    var editedMoodName by remember(date) { mutableStateOf<String?>(null) }
    var editedScoreValue by remember(date) { mutableStateOf(0) }
    var showDeleteConfirmation by remember(date) { mutableStateOf(false) }
    var loadSettled by remember(date) { mutableStateOf(false) }

    LaunchedEffect(date) { delay(600); loadSettled = true }
    BackHandler(enabled = editing) { editing = false }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (editing) editing = false else onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("All entries", color = colors.accent, fontSize = 14.sp)
        }
        Spacer(Modifier.height(8.dp))

        val current = entry
        when {
            current == null && !loadSettled -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            current == null && createIfMissing -> {
                Text(formatJournalHeading(date), color = colors.accent, fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                parseJournalDate(date)?.let { full ->
                    Text(formatFullDate(full), color = colors.muted, fontSize = 14.sp)
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    placeholder = { Text("What is on your mind today?", color = colors.muted) },
                    shape = RoundedCornerShape(18.dp),
                    colors = daylogFieldColors()
                )
                Spacer(Modifier.height(14.dp))
                Text("MOOD · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(8.dp))
                MoodPicker(
                    selected = com.akshysasi.daylog.data.Mood.fromName(editedMoodName),
                    onSelected = { editedMoodName = it?.name }
                )
                Spacer(Modifier.height(14.dp))
                Text("EMOTIONAL SCORE · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(8.dp))
                ScorePicker(
                    selected = editedScoreValue.takeIf { it > 0 },
                    onSelected = { editedScoreValue = it ?: 0 }
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    PrimaryButton(
                        text = "Save entry",
                        onClick = {
                            viewModel.saveJournal(
                                date, editedText,
                                com.akshysasi.daylog.data.Mood.fromName(editedMoodName),
                                emotionalScore = editedScoreValue.takeIf { it > 0 },
                                feedbackMessage = "Diary entry saved."
                            ) {
                                editedText = ""
                                editedMoodName = null
                                editedScoreValue = 0
                            }
                        },
                        enabled = editedText.isNotBlank()
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
            current == null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("This entry could not be found.", color = colors.muted, fontSize = 15.sp)
            }
            editing -> {
                Text(formatJournalHeading(date), color = colors.accent, fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                Text("MOOD · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(8.dp))
                MoodPicker(
                    selected = com.akshysasi.daylog.data.Mood.fromName(editedMoodName),
                    onSelected = { editedMoodName = it?.name }
                )
                Spacer(Modifier.height(14.dp))
                Text("EMOTIONAL SCORE · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(8.dp))
                ScorePicker(
                    selected = editedScoreValue.takeIf { it > 0 },
                    onSelected = { editedScoreValue = it ?: 0 }
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    placeholder = { Text("What is on your mind today?", color = colors.muted) },
                    shape = RoundedCornerShape(18.dp),
                    colors = daylogFieldColors()
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { editing = false }) { Text("Cancel", color = colors.muted) }
                    TextButton(
                        onClick = {
                            if (editedText.isNotBlank()) {
                                viewModel.saveJournal(
                                    date, editedText,
                                    com.akshysasi.daylog.data.Mood.fromName(editedMoodName),
                                    emotionalScore = editedScoreValue.takeIf { it > 0 },
                                    feedbackMessage = "Changes saved"
                                )
                                editing = false
                            }
                        },
                        enabled = editedText.isNotBlank()
                    ) { Text("Save changes", color = if (editedText.isNotBlank()) colors.accent else colors.muted) }
                }
                Spacer(Modifier.height(16.dp))
            }
            else -> {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Text(formatJournalHeading(date), color = colors.accent, fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    parseJournalDate(date)?.let { full ->
                        Text(formatFullDate(full), color = colors.muted, fontSize = 14.sp)
                    }
                    if (current.mood != null) {
                        Spacer(Modifier.height(10.dp))
                        MoodMarker(current.mood)
                    }
                    current.emotionalScore?.let { score ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Emotional score: $score/10 · ${scoreLabel(score)}",
                            color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    SelectionContainer {
                        Text(current.text, color = Color.White.copy(alpha = 0.92f), fontSize = 17.sp, lineHeight = 28.sp)
                    }
                    Spacer(Modifier.height(32.dp))
                }
                HorizontalDivider(color = colors.border)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { editedText = current.text; editedMoodName = current.mood; editedScoreValue = current.emotionalScore ?: 0; editing = true }) { Text("Edit", color = colors.accent) }
                    TextButton(onClick = { showDeleteConfirmation = true }) { Text("Delete", color = colors.danger) }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete entry?", color = Color.White) },
            text = { Text("This journal entry from ${formatJournalHeading(date)} will be permanently removed from this device.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirmation = false; viewModel.deleteJournal(date); onBack() }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancel", color = colors.accent) }
            }
        )
    }
}
