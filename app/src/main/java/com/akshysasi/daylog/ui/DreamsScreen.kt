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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.data.DreamEntry
import java.time.LocalDate

@Composable
fun DreamsScreen(viewModel: DaylogViewModel, onBack: () -> Unit) {
    val colors = daylogColors()
    val dreams by viewModel.dreams().collectAsState(initial = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<DreamEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<DreamEntry?>(null) }

    val filtered = dreams.filter { dream ->
        query.isBlank() || listOf(dream.title, dream.description, dream.emotions, dream.tags, dream.interpretation)
            .any { it.contains(query.trim(), ignoreCase = true) }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Dreams Journal", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(8.dp))
        Text("Caught before they fade. Just as you remember them.", color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search dreams, tags, feelings…", color = colors.muted) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search dreams", tint = colors.muted) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = colors.muted)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = daylogFieldColors()
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PrimaryButton(
                text = if (showForm) "Close form" else "Record a dream",
                onClick = {
                    editingEntry = null
                    showForm = !showForm
                }
            )
        }

        if (showForm) {
            Spacer(Modifier.height(18.dp))
            DreamForm(
                existing = editingEntry,
                onCancel = { showForm = false; editingEntry = null },
                onSave = { entry ->
                    viewModel.saveDream(entry) {
                        showForm = false
                        editingEntry = null
                    }
                }
            )
        }

        Spacer(Modifier.height(20.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(20.dp))
        SectionLabel("DREAM HISTORY")
        Spacer(Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            Text(
                if (dreams.isEmpty()) "No dreams recorded yet. The next one you remember is enough."
                else "No dreams match your search.",
                color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filtered.forEach { dream ->
                    NoirCard(Modifier.fillMaxWidth()) {
                        Text(
                            formatJournalHeading(dream.date),
                            color = colors.accent, fontSize = 12.sp,
                            letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(dream.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text(dream.description, color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 22.sp)
                        if (dream.emotions.isNotBlank() || dream.tags.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                buildList {
                                    if (dream.emotions.isNotBlank()) add(dream.emotions)
                                    if (dream.tags.isNotBlank()) add(dream.tags)
                                }.joinToString(" · "),
                                color = colors.muted, fontSize = 12.sp
                            )
                        }
                        if (dream.interpretation.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text("MY INTERPRETATION", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(dream.interpretation, color = Color.White.copy(alpha = 0.88f), fontSize = 14.sp, lineHeight = 20.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { editingEntry = dream; showForm = true }) {
                                Text("Edit", color = colors.accent, fontSize = 13.sp)
                            }
                            TextButton(onClick = { deleteTarget = dream }) {
                                Text("Delete", color = colors.danger, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }

    deleteTarget?.let { dream ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete this dream?", color = Color.White) },
            text = { Text("“${dream.title}” will be permanently removed from your dreams journal.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteDream(dream.id); deleteTarget = null }) {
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
private fun DreamForm(existing: DreamEntry?, onCancel: () -> Unit, onSave: (DreamEntry) -> Unit) {
    val colors = daylogColors()
    val todayIso = remember { LocalDate.now().toString() }
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing?.id) { mutableStateOf(existing?.description ?: "") }
    var dateText by remember(existing?.id) { mutableStateOf(existing?.date ?: todayIso) }
    var emotions by remember(existing?.id) { mutableStateOf(existing?.emotions ?: "") }
    var tags by remember(existing?.id) { mutableStateOf(existing?.tags ?: "") }
    var interpretation by remember(existing?.id) { mutableStateOf(existing?.interpretation ?: "") }
    val dateValid = parseJournalDate(dateText.trim()) != null

    NoirCard(Modifier.fillMaxWidth()) {
        Text(if (existing == null) "RECORD A DREAM" else "EDIT DREAM", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(14.dp))
        DreamField("Dream title", title, { title = it }, "Give the dream a name")
        Spacer(Modifier.height(10.dp))
        DreamField("Date (YYYY-MM-DD)", dateText, { dateText = it }, todayIso)
        if (!dateValid) {
            Spacer(Modifier.height(4.dp))
            Text("Use a date like 2026-12-19.", color = colors.danger, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        Text("WHAT HAPPENED?", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = description, onValueChange = { description = it },
            modifier = Modifier.fillMaxWidth().height(130.dp),
            placeholder = { Text("Write the dream while it is still with you…", color = colors.muted) },
            shape = RoundedCornerShape(14.dp), colors = daylogFieldColors()
        )
        Spacer(Modifier.height(10.dp))
        DreamField("Emotions · optional, comma separated", emotions, { emotions = it }, "e.g. calm, curious")
        Spacer(Modifier.height(10.dp))
        DreamField("Tags · optional, comma separated", tags, { tags = it }, "e.g. flying, childhood home")
        Spacer(Modifier.height(10.dp))
        Text("MY INTERPRETATION · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = interpretation, onValueChange = { interpretation = it },
            modifier = Modifier.fillMaxWidth().height(80.dp),
            placeholder = { Text("In your own words, if you wish…", color = colors.muted) },
            shape = RoundedCornerShape(14.dp), colors = daylogFieldColors()
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Cancel", color = colors.muted) }
            PrimaryButton(
                text = if (existing == null) "Save dream" else "Save changes",
                enabled = title.isNotBlank() && description.isNotBlank() && dateValid,
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        DreamEntry(
                            id = existing?.id ?: 0L,
                            title = title.trim(), description = description.trim(), date = dateText.trim(),
                            emotions = emotions.trim(), tags = tags.trim(), interpretation = interpretation.trim(),
                            createdAt = existing?.createdAt ?: now, updatedAt = now
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun DreamField(label: String, value: String, onChange: (String) -> Unit, placeholder: String) {
    val colors = daylogColors()
    Column {
        Text(label.uppercase(), color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = value, onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(placeholder, color = colors.muted) },
            shape = RoundedCornerShape(14.dp), colors = daylogFieldColors()
        )
    }
}
