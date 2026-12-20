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
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.ReflectionResponse
import com.akshysasi.daylog.data.guided.PromptSelector
import java.time.LocalDate

@Composable
fun GuidedJournalScreen(viewModel: DaylogViewModel, onBack: () -> Unit) {
    val colors = daylogColors()
    val today = remember { LocalDate.now() }
    val todayIso = today.toString()
    val responses by viewModel.reflectionsForDate(todayIso).collectAsState(initial = emptyList())
    val allReflections by viewModel.allReflections().collectAsState(initial = emptyList())
    val entry by viewModel.journalFor(todayIso).collectAsState(initial = null)

    var offset by rememberSaveable { mutableStateOf(0) }
    var editorText by rememberSaveable { mutableStateOf("") }
    var moodName by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var editText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ReflectionResponse?>(null) }

    LaunchedEffect(entry) {
        entry?.let { if (moodName == null && it.mood != null) moodName = it.mood }
    }

    val recentPromptIds = remember(allReflections, today) {
        val weekAgo = today.minusDays(6).toString()
        allReflections.filter { it.date >= weekAgo && it.date <= todayIso }.map { it.promptId }
    }
    val prompt = PromptSelector.promptAt(recentPromptIds, today, offset)

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Guided Reflection", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(8.dp))
        Text(formatFullDate(today), color = colors.muted, fontSize = 14.sp)
        Spacer(Modifier.height(28.dp))

        SectionLabel(prompt.category.uppercase())
        Spacer(Modifier.height(12.dp))
        Text(prompt.text, color = Color.White, fontSize = 26.sp, lineHeight = 36.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = editorText,
            onValueChange = { editorText = it },
            modifier = Modifier.fillMaxWidth().height(150.dp),
            placeholder = { Text("Write your reflection…", color = colors.muted) },
            shape = RoundedCornerShape(18.dp),
            colors = daylogFieldColors()
        )
        Spacer(Modifier.height(14.dp))
        Text("MOOD · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        MoodPicker(selected = Mood.fromName(moodName), onSelected = { moodName = it?.name })
        if (entry == null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Your mood is saved with today's journal entry when one exists.",
                color = colors.faint, fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { offset++; editorText = "" }) { Text("Another prompt", color = colors.muted) }
            PrimaryButton(
                text = "Save reflection",
                enabled = editorText.isNotBlank(),
                onClick = {
                    viewModel.saveReflection(todayIso, prompt.id, editorText) {
                        viewModel.applyMoodIfEntryExists(todayIso, Mood.fromName(moodName))
                        editorText = ""
                        offset++
                    }
                }
            )
        }

        Spacer(Modifier.height(32.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(20.dp))
        SectionLabel("TODAY’S REFLECTIONS")
        Spacer(Modifier.height(12.dp))
        if (responses.isEmpty()) {
            Text("No reflections saved today yet.", color = colors.muted, fontSize = 14.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                responses.forEach { response ->
                    if (editingId == response.id) {
                        NoirCard(Modifier.fillMaxWidth()) {
                            Text(response.promptText, color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = editText,
                                onValueChange = { editText = it },
                                modifier = Modifier.fillMaxWidth().height(110.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = daylogFieldColors()
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { editingId = null }) { Text("Cancel", color = colors.muted) }
                                TextButton(
                                    onClick = {
                                        viewModel.updateReflection(response.id, editText) { editingId = null }
                                    },
                                    enabled = editText.isNotBlank()
                                ) { Text("Save", color = if (editText.isNotBlank()) colors.accent else colors.muted) }
                            }
                        }
                    } else {
                        NoirCard(Modifier.fillMaxWidth()) {
                            Text(response.promptText, color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(8.dp))
                            Text(response.responseText, color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 22.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { editingId = response.id; editText = response.responseText }) {
                                    Text("Edit", color = colors.accent, fontSize = 13.sp)
                                }
                                TextButton(onClick = { deleteTarget = response }) {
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

    deleteTarget?.let { response ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete this reflection?", color = Color.White) },
            text = { Text("“${response.promptText}” and your answer will be permanently removed.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteReflection(response.id); deleteTarget = null }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = colors.accent) }
            }
        )
    }
}
