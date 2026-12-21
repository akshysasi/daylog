package com.akshysasi.daylog.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.data.ReflectionEntry
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatThoughtDateTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM yyyy · h:mm a", Locale.getDefault()))

@Composable
fun ReflectionsScreen(
    viewModel: DaylogViewModel,
    onBack: () -> Unit,
    onOpenReflection: (Long) -> Unit,
    onNewReflection: () -> Unit
) {
    val colors = daylogColors()
    var queryText by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(queryText) {
        delay(250)
        debouncedQuery = queryText.trim()
    }

    val allReflections by viewModel.reflections().collectAsState(initial = null)
    val searchFlow = remember(debouncedQuery) { viewModel.searchReflections(debouncedQuery) }
    val searchResults by searchFlow.collectAsState(initial = null)
    val isSearching = debouncedQuery.isNotEmpty()
    val shown = if (isSearching) searchResults else allReflections

    Column(
        Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Reflections", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "A space for thoughts worth keeping.",
            color = colors.muted, fontSize = 14.sp,
            modifier = Modifier.padding(start = 48.dp)
        )
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = queryText,
            onValueChange = { queryText = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search reflections…", color = colors.muted) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search reflections", tint = colors.muted) },
            trailingIcon = {
                if (queryText.isNotEmpty()) {
                    IconButton(onClick = { queryText = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = colors.muted)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = daylogFieldColors()
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton(text = "Write a Reflection", onClick = onNewReflection, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))

        when {
            shown == null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            shown.isEmpty() -> {
                Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.Center) {
                    if (isSearching) {
                        Text("No reflections match your search.", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Light)
                    } else {
                        Text("No reflections yet.", color = Color.White, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Light)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Whenever a thought stays with you, you can leave it here.",
                            color = colors.muted, fontSize = 15.sp, lineHeight = 22.sp
                        )
                        Spacer(Modifier.height(24.dp))
                        PrimaryButton(text = "Write a Reflection", onClick = onNewReflection, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)
            ) {
                items(shown, key = { it.id }) { reflection ->
                    ReflectionCard(reflection = reflection, onClick = { onOpenReflection(reflection.id) })
                }
            }
        }
    }
}

@Composable
private fun ReflectionCard(reflection: ReflectionEntry, onClick: () -> Unit) {
    val colors = daylogColors()
    NoirCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        reflection.title?.takeIf { it.isNotBlank() }?.let { title ->
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
        }
        Text(
            reflection.content,
            color = Color.White.copy(alpha = 0.88f), fontSize = 15.sp, lineHeight = 22.sp,
            maxLines = 3, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        Text(formatThoughtDateTime(reflection.createdAt), color = colors.muted, fontSize = 12.sp)
    }
}

@Composable
fun ReflectionDetailScreen(viewModel: DaylogViewModel, reflectionId: Long, onBack: () -> Unit, onEdit: () -> Unit) {
    val colors = daylogColors()
    val reflection by viewModel.reflectionById(reflectionId).collectAsState(initial = null)
    var loadSettled by remember(reflectionId) { mutableStateOf(false) }
    var showDelete by remember(reflectionId) { mutableStateOf(false) }
    LaunchedEffect(reflectionId) { delay(600); loadSettled = true }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Reflection", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(24.dp))

        val current = reflection
        when {
            current == null && !loadSettled -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            current == null -> Text("This reflection could not be found.", color = colors.muted, fontSize = 15.sp)
            else -> {
                current.title?.takeIf { it.isNotBlank() }?.let { title ->
                    Text(title, color = Color.White, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.height(16.dp))
                }
                SelectionContainer {
                    Text(
                        current.content,
                        color = Color.White.copy(alpha = 0.94f), fontSize = 17.sp, lineHeight = 27.sp
                    )
                }
                Spacer(Modifier.height(28.dp))
                Text("Created ${formatThoughtDateTime(current.createdAt)}", color = colors.muted, fontSize = 13.sp)
                if (current.updatedAt > current.createdAt) {
                    Spacer(Modifier.height(4.dp))
                    Text("Last edited ${formatThoughtDateTime(current.updatedAt)}", color = colors.faint, fontSize = 12.sp)
                }
                Spacer(Modifier.height(28.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onEdit) { Text("Edit", color = colors.accent) }
                    TextButton(onClick = { showDelete = true }) { Text("Delete", color = colors.danger) }
                }
            }
        }
    }

    if (showDelete && reflection != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete this reflection?", color = Color.White) },
            text = { Text("This reflection will be permanently removed.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteThought(reflection!!.id)
                    showDelete = false
                    onBack()
                }) { Text("Delete", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancel", color = colors.accent) }
            }
        )
    }
}

@Composable
fun ReflectionEditorScreen(
    viewModel: DaylogViewModel,
    reflectionId: Long? = null,
    onBack: () -> Unit
) {
    val colors = daylogColors()
    val existing by viewModel.reflectionById(reflectionId ?: -1L).collectAsState(initial = null)

    var title by rememberSaveable(reflectionId) { mutableStateOf("") }
    var content by rememberSaveable(reflectionId) { mutableStateOf("") }
    var loaded by remember(reflectionId) { mutableStateOf(reflectionId == null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(existing) {
        val entry = existing
        if (entry != null && !loaded) {
            title = entry.title.orEmpty()
            content = entry.content
            loaded = true
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = !saving) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text(
                if (reflectionId == null) "New Reflection" else "Edit Reflection",
                color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Some thoughts deserve a place of their own.",
            color = colors.muted, fontSize = 14.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
        )
        Spacer(Modifier.height(28.dp))

        Text("TITLE · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Give this thought a title...", color = colors.muted) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = daylogFieldColors()
        )
        Spacer(Modifier.height(20.dp))
        Text("REFLECTION", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            modifier = Modifier.fillMaxWidth().height(240.dp),
            placeholder = { Text("What's on your mind?", color = colors.muted) },
            shape = RoundedCornerShape(18.dp),
            colors = daylogFieldColors()
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, enabled = !saving) { Text("Cancel", color = colors.muted) }
            PrimaryButton(
                text = if (saving) "Saving…" else if (reflectionId == null) "Save Reflection" else "Save changes",
                enabled = content.isNotBlank() && !saving,
                onClick = {
                    if (saving) return@PrimaryButton
                    saving = true
                    val currentExisting = existing
                    if (reflectionId == null || currentExisting == null) {
                        viewModel.createThought(title.ifBlank { null }, content, onSaved = onBack, onFinished = { saving = false })
                    } else {
                        viewModel.updateThought(currentExisting, title.ifBlank { null }, content, onSaved = onBack, onFinished = { saving = false })
                    }
                }
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}
