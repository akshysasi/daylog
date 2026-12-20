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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import com.akshysasi.daylog.data.MusicEntry
import java.time.LocalDate

@Composable
fun MusicScreen(
    viewModel: DaylogViewModel,
    onBack: () -> Unit,
    sharedText: String? = null,
    onSharedConsumed: () -> Unit = {}
) {
    val colors = daylogColors()
    val entries by viewModel.musicEntries().collectAsState(initial = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var favouritesOnly by rememberSaveable { mutableStateOf(false) }
    var showForm by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<MusicEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<MusicEntry?>(null) }
    var sharedInitial by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sharedText) {
        if (!sharedText.isNullOrBlank()) {
            sharedInitial = sharedText
            editingEntry = null
            showForm = true
            onSharedConsumed()
        }
    }

    val filtered = entries.filter { entry ->
        (!favouritesOnly || entry.favourite) &&
            (query.isBlank() || listOfNotNull(entry.title, entry.artist, entry.album, entry.feeling, entry.notes)
                .any { it.contains(query.trim(), ignoreCase = true) })
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Music Journal", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Songs tied to moments. Add them by hand, or share a song to Daylog from your music app.",
            color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp
        )
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search songs, artists, feelings…", color = colors.muted) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search music", tint = colors.muted) },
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
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { favouritesOnly = !favouritesOnly }) {
                Text(if (favouritesOnly) "Favourites only ✓" else "Favourites only", color = if (favouritesOnly) colors.accent else colors.muted, fontSize = 13.sp)
            }
            Spacer(Modifier.weight(1f))
            PrimaryButton(
                text = if (showForm) "Close form" else "Add a song",
                onClick = {
                    editingEntry = null
                    sharedInitial = null
                    showForm = !showForm
                }
            )
        }

        if (showForm) {
            Spacer(Modifier.height(18.dp))
            MusicForm(
                viewModel = viewModel,
                existing = editingEntry,
                sharedText = sharedInitial,
                onDone = {
                    showForm = false
                    editingEntry = null
                    sharedInitial = null
                }
            )
        }

        Spacer(Modifier.height(20.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(20.dp))
        SectionLabel("SAVED SONGS")
        Spacer(Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            Text(
                if (entries.isEmpty()) "No songs saved yet. The first one is waiting in some memory."
                else "No songs match your filter.",
                color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filtered.forEach { entry ->
                    NoirCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(3.dp))
                                Text(entry.artist, color = colors.muted, fontSize = 13.sp)
                                entry.album?.takeIf { it.isNotBlank() }?.let {
                                    Spacer(Modifier.height(2.dp))
                                    Text(it, color = colors.faint, fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = {
                                viewModel.saveMusic(entry.copy(favourite = !entry.favourite, updatedAt = System.currentTimeMillis()))
                            }) {
                                Icon(
                                    if (entry.favourite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = if (entry.favourite) "Unfavourite" else "Favourite",
                                    tint = if (entry.favourite) colors.accent else colors.muted
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        val meta = buildList {
                            parseJournalDate(entry.date)?.let { add(formatFullDate(it)) }
                            entry.feeling?.takeIf { it.isNotBlank() }?.let { add(it) }
                            entry.emotionalScore?.let { add("Score $it/10") }
                        }
                        if (meta.isNotEmpty()) {
                            Text(meta.joinToString(" · "), color = colors.accent, fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                        }
                        if (entry.notes.isNotBlank()) {
                            Text(entry.notes, color = Color.White.copy(alpha = 0.88f), fontSize = 14.sp, lineHeight = 20.sp, maxLines = 3)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { editingEntry = entry; sharedInitial = null; showForm = true }) {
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
            title = { Text("Delete this song?", color = Color.White) },
            text = { Text("“${entry.title}” by ${entry.artist} will be permanently removed from your music journal.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteMusic(entry.id); deleteTarget = null }) {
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
private fun MusicForm(
    viewModel: DaylogViewModel,
    existing: MusicEntry?,
    sharedText: String?,
    onDone: () -> Unit
) {
    val colors = daylogColors()
    val todayIso = remember { LocalDate.now().toString() }
    var title by remember(existing?.id, sharedText) { mutableStateOf(existing?.title ?: "") }
    var artist by remember(existing?.id, sharedText) { mutableStateOf(existing?.artist ?: "") }
    var album by remember(existing?.id, sharedText) { mutableStateOf(existing?.album ?: "") }
    var artworkUrl by remember(existing?.id, sharedText) { mutableStateOf(existing?.artworkUrl ?: "") }
    var dateText by remember(existing?.id, sharedText) { mutableStateOf(existing?.date ?: todayIso) }
    var feeling by remember(existing?.id, sharedText) { mutableStateOf(existing?.feeling ?: "") }
    var notes by remember(existing?.id, sharedText) { mutableStateOf(existing?.notes ?: "") }
    var scoreValue by remember(existing?.id, sharedText) { mutableStateOf(existing?.emotionalScore ?: 0) }
    var favourite by remember(existing?.id, sharedText) { mutableStateOf(existing?.favourite ?: false) }

    LaunchedEffect(sharedText) {
        if (!sharedText.isNullOrBlank() && existing == null) {
            val firstLine = sharedText.lineSequence().firstOrNull()?.trim().orEmpty()
            val parts = firstLine.split(" - ", limit = 2)
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                title = parts[0].trim()
                artist = parts[1].trim()
            } else if (firstLine.isNotBlank()) {
                title = firstLine
            }
            notes = sharedText.trim()
        }
    }

    val dateValid = parseJournalDate(dateText.trim()) != null
    NoirCard(Modifier.fillMaxWidth()) {
        Text(if (existing == null) "NEW SONG" else "EDIT SONG", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(14.dp))
        FormField("Song title", title, { title = it }, "Song title")
        Spacer(Modifier.height(10.dp))
        FormField("Artist", artist, { artist = it }, "Artist")
        Spacer(Modifier.height(10.dp))
        FormField("Album · optional", album, { album = it }, "Album")
        Spacer(Modifier.height(10.dp))
        FormField("Date listened (YYYY-MM-DD)", dateText, { dateText = it }, todayIso)
        if (!dateValid) {
            Spacer(Modifier.height(4.dp))
            Text("Use a date like 2026-12-19.", color = colors.danger, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        FormField("Feeling · optional", feeling, { feeling = it }, "e.g. Nostalgic, hopeful")
        Spacer(Modifier.height(10.dp))
        FormField("Artwork URL · optional", artworkUrl, { artworkUrl = it }, "https://…")
        Spacer(Modifier.height(10.dp))
        Text("PERSONAL NOTES", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = notes, onValueChange = { notes = it },
            modifier = Modifier.fillMaxWidth().height(96.dp),
            placeholder = { Text("What does this song mean to you?", color = colors.muted) },
            shape = RoundedCornerShape(14.dp), colors = daylogFieldColors()
        )
        Spacer(Modifier.height(14.dp))
        Text("EMOTIONAL SCORE · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        ScorePicker(selected = scoreValue.takeIf { it > 0 }, onSelected = { scoreValue = it ?: 0 })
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
            TextButton(onClick = onDone) { Text("Cancel", color = colors.muted) }
            PrimaryButton(
                text = if (existing == null) "Save song" else "Save changes",
                enabled = title.isNotBlank() && artist.isNotBlank() && dateValid,
                onClick = {
                    val now = System.currentTimeMillis()
                    viewModel.saveMusic(
                        MusicEntry(
                            id = existing?.id ?: 0L,
                            title = title.trim(), artist = artist.trim(),
                            album = album.trim().ifBlank { null },
                            artworkUrl = artworkUrl.trim().ifBlank { null },
                            date = dateText.trim(),
                            emotionalScore = scoreValue.takeIf { it > 0 },
                            feeling = feeling.trim().ifBlank { null },
                            notes = notes.trim(),
                            favourite = favourite,
                            createdAt = existing?.createdAt ?: now,
                            updatedAt = now
                        ),
                        onSaved = onDone
                    )
                }
            )
        }
    }
}

@Composable
private fun FormField(label: String, value: String, onChange: (String) -> Unit, placeholder: String) {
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
