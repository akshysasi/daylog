package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.data.VocabularyEntry

@Composable
fun VocabularyScreen(viewModel: DaylogViewModel, onBack: () -> Unit) {
    val colors = daylogColors()
    val entries by viewModel.vocabularyEntries().collectAsState(initial = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf("all") } // all | favourites | recent | review
    var showForm by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<VocabularyEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<VocabularyEntry?>(null) }
    var reviewIndex by rememberSaveable { mutableStateOf(0) }
    var reviewRevealed by remember { mutableStateOf(false) }

    val filtered = when (mode) {
        "favourites" -> entries.filter { it.favourite }
        "recent" -> entries.sortedByDescending { it.createdAt }
        else -> entries
    }.filter { entry ->
        query.isBlank() || listOf(entry.word, entry.definition, entry.notes, entry.exampleSentence ?: "")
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
            Text("Vocabulary Journal", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(8.dp))
        Text("Words worth keeping, in English and Malayalam.", color = colors.muted, fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search words or meanings…", color = colors.muted) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search vocabulary", tint = colors.muted) },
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "All words", "favourites" to "Favourites", "recent" to "Recent").forEach { (value, label) ->
                val selected = mode == value
                Surface(
                    onClick = { mode = value },
                    color = if (selected) colors.accent else colors.surface,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                    modifier = Modifier.height(36.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            color = if (selected) colors.onAccent else colors.muted,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { mode = "review"; reviewIndex = 0; reviewRevealed = false },
                enabled = entries.isNotEmpty()
            ) { Text("Review words", color = colors.accent, fontSize = 14.sp) }
            Spacer(Modifier.weight(1f))
            PrimaryButton(
                text = if (showForm) "Close form" else "Add a word",
                onClick = {
                    editingEntry = null
                    showForm = !showForm
                }
            )
        }

        if (showForm) {
            Spacer(Modifier.height(18.dp))
            VocabularyForm(
                viewModel = viewModel,
                existing = editingEntry,
                onCancel = { showForm = false; editingEntry = null },
                onSaved = { showForm = false; editingEntry = null }
            )
        }

        Spacer(Modifier.height(20.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(20.dp))

        if (mode == "review") {
            SectionLabel("WORD REVIEW")
            Spacer(Modifier.height(12.dp))
            if (filtered.isEmpty()) {
                Text("Add a few words first, then review them here.", color = colors.muted, fontSize = 14.sp)
            } else {
                val index = reviewIndex.coerceIn(0, filtered.lastIndex)
                val entry = filtered[index]
                NoirCard(Modifier.fillMaxWidth()) {
                    Text(entry.word, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light)
                    entry.pronunciation?.takeIf { it.isNotBlank() }?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, color = colors.muted, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                    if (reviewRevealed) {
                        Text(entry.definition, color = Color.White.copy(alpha = 0.92f), fontSize = 16.sp, lineHeight = 23.sp)
                        entry.exampleSentence?.takeIf { it.isNotBlank() }?.let {
                            Spacer(Modifier.height(10.dp))
                            Text("“$it”", color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp, fontStyle = FontStyle.Italic)
                        }
                    } else {
                        Text("Tap “Show meaning” when you are ready.", color = colors.faint, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1} / ${filtered.size}", color = colors.muted, fontSize = 13.sp)
                        Row {
                            TextButton(
                                onClick = { reviewIndex = maxOf(0, index - 1); reviewRevealed = false },
                                enabled = index > 0
                            ) { Text("Previous", color = colors.muted) }
                            if (!reviewRevealed) {
                                TextButton(onClick = { reviewRevealed = true }) { Text("Show meaning", color = colors.accent) }
                            } else {
                                TextButton(
                                    onClick = { reviewIndex = minOf(filtered.lastIndex, index + 1); reviewRevealed = false },
                                    enabled = index < filtered.lastIndex
                                ) { Text("Next", color = colors.accent) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            SectionLabel("ALL WORDS")
            Spacer(Modifier.height(12.dp))
        } else {
            SectionLabel(when (mode) { "favourites" -> "FAVOURITE WORDS"; "recent" -> "RECENTLY ADDED"; else -> "ALL WORDS" })
            Spacer(Modifier.height(12.dp))
        }

        if (filtered.isEmpty()) {
            if (mode != "review") {
                Text(
                    if (entries.isEmpty()) "No words saved yet. The first interesting word is enough."
                    else "No words match your filter.",
                    color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filtered.forEach { entry ->
                    NoirCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.word, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(3.dp))
                                val meta = buildList {
                                    entry.pronunciation?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    add(entry.language)
                                }
                                Text(meta.joinToString(" · "), color = colors.muted, fontSize = 12.sp)
                            }
                            IconButton(onClick = {
                                viewModel.saveVocabulary(entry.copy(favourite = !entry.favourite, updatedAt = System.currentTimeMillis()))
                            }) {
                                Icon(
                                    if (entry.favourite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = if (entry.favourite) "Unfavourite" else "Favourite",
                                    tint = if (entry.favourite) colors.accent else colors.muted
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(entry.definition, color = Color.White.copy(alpha = 0.92f), fontSize = 15.sp, lineHeight = 22.sp)
                        entry.exampleSentence?.takeIf { it.isNotBlank() }?.let {
                            Spacer(Modifier.height(8.dp))
                            Text("“$it”", color = colors.muted, fontSize = 13.sp, lineHeight = 19.sp, fontStyle = FontStyle.Italic)
                        }
                        if (entry.notes.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(entry.notes, color = colors.faint, fontSize = 13.sp, lineHeight = 19.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { editingEntry = entry; showForm = true }) {
                                Text("Edit", color = colors.accent, fontSize = 13.sp)
                            }
                            TextButton(onClick = { deleteTarget = entry }) {
                                Text("Delete", color = colors.danger, fontSize = 13.sp)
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
            title = { Text("Delete this word?", color = Color.White) },
            text = { Text("“${entry.word}” will be permanently removed from your vocabulary journal.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteVocabulary(entry.id); deleteTarget = null }) {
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
private fun VocabularyForm(
    viewModel: DaylogViewModel,
    existing: VocabularyEntry?,
    onCancel: () -> Unit,
    onSaved: () -> Unit
) {
    val colors = daylogColors()
    var word by remember(existing?.id) { mutableStateOf(existing?.word ?: "") }
    var definition by remember(existing?.id) { mutableStateOf(existing?.definition ?: "") }
    var example by remember(existing?.id) { mutableStateOf(existing?.exampleSentence ?: "") }
    var language by remember(existing?.id) { mutableStateOf(existing?.language ?: "English") }
    var pronunciation by remember(existing?.id) { mutableStateOf(existing?.pronunciation ?: "") }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: "") }
    var favourite by remember(existing?.id) { mutableStateOf(existing?.favourite ?: false) }
    var lookupBusy by remember { mutableStateOf(false) }
    var lookupNote by remember { mutableStateOf<String?>(null) }

    NoirCard(Modifier.fillMaxWidth()) {
        Text(if (existing == null) "NEW WORD" else "EDIT WORD", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(14.dp))
        VocabField("Word", word, { word = it }, "e.g. serendipity")
        Spacer(Modifier.height(10.dp))
        Text("LANGUAGE", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("English", "Malayalam").forEach { option ->
                val selected = language == option
                Surface(
                    onClick = { language = option },
                    color = if (selected) colors.accent else colors.surface,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                    modifier = Modifier.height(38.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Text(
                            option,
                            color = if (selected) colors.onAccent else colors.muted,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (language == "English") {
                TextButton(
                    onClick = {
                        if (word.isNotBlank()) {
                            lookupBusy = true
                            lookupNote = null
                            viewModel.lookupWord(word) { result ->
                                lookupBusy = false
                                if (result != null) {
                                    definition = result.definition
                                    if (result.example != null) example = result.example
                                    if (result.pronunciation != null) pronunciation = result.pronunciation
                                    lookupNote = "Definition found — please review it before saving."
                                } else {
                                    lookupNote = "No result found (you may be offline). Please write the definition yourself."
                                }
                            }
                        }
                    },
                    enabled = word.isNotBlank() && !lookupBusy
                ) { Text(if (lookupBusy) "Looking up…" else "Look up", color = colors.accent, fontSize = 13.sp) }
            }
        }
        lookupNote?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = colors.muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text("DEFINITION", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = definition, onValueChange = { definition = it },
            modifier = Modifier.fillMaxWidth().height(96.dp),
            placeholder = { Text("What it means…", color = colors.muted) },
            shape = RoundedCornerShape(14.dp), colors = daylogFieldColors()
        )
        Spacer(Modifier.height(10.dp))
        VocabField("Example sentence · optional", example, { example = it }, "e.g. A happy serendipity…")
        Spacer(Modifier.height(10.dp))
        VocabField("Pronunciation · optional", pronunciation, { pronunciation = it }, "e.g. /ˌser.ənˈdɪp.ə.ti/")
        Spacer(Modifier.height(10.dp))
        VocabField("Personal notes · optional", notes, { notes = it }, "Why this word stayed with you")
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = favourite,
                onCheckedChange = { favourite = it },
                colors = CheckboxDefaults.colors(checkedColor = colors.accent, uncheckedColor = colors.muted, checkmarkColor = colors.onAccent)
            )
            Text("Favourite", color = Color.White, fontSize = 14.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Cancel", color = colors.muted) }
            PrimaryButton(
                text = if (existing == null) "Save word" else "Save changes",
                enabled = word.isNotBlank() && definition.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    viewModel.saveVocabulary(
                        VocabularyEntry(
                            id = existing?.id ?: 0L,
                            word = word.trim(), definition = definition.trim(),
                            exampleSentence = example.trim().ifBlank { null },
                            language = language,
                            pronunciation = pronunciation.trim().ifBlank { null },
                            notes = notes.trim(), favourite = favourite,
                            createdAt = existing?.createdAt ?: now, updatedAt = now
                        ),
                        onSaved = onSaved
                    )
                }
            )
        }
    }
}

@Composable
private fun VocabField(label: String, value: String, onChange: (String) -> Unit, placeholder: String) {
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
