package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.search.JournalSearchUtils
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalSearchScreen(viewModel: DaylogViewModel, onOpenEntry: (String) -> Unit, onBack: () -> Unit) {
    val colors = daylogColors()
    var queryText by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by rememberSaveable { mutableStateOf("") }
    var moodName by rememberSaveable { mutableStateOf<String?>(null) }
    var fromDate by remember { mutableStateOf<LocalDate?>(null) }
    var toDate by remember { mutableStateOf<LocalDate?>(null) }
    var oldestFirst by rememberSaveable { mutableStateOf(false) }
    var pickingFor by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(queryText) {
        delay(250)
        debouncedQuery = queryText.trim()
    }

    val resultsFlow = remember(debouncedQuery, moodName, fromDate, toDate) {
        viewModel.searchJournal(debouncedQuery, fromDate, toDate, Mood.fromName(moodName))
    }
    val results by resultsFlow.collectAsState(initial = null)
    val dateRangeInvalid = fromDate != null && toDate != null && fromDate!!.isAfter(toDate)
    val hasFilters = moodName != null || fromDate != null || toDate != null

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Search", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = queryText,
            onValueChange = { queryText = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search entries, dates or moods", color = colors.muted) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search", tint = colors.muted) },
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
        Spacer(Modifier.height(14.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(label = "All moods", selected = moodName == null, onClick = { moodName = null })
            Mood.entries.forEach { mood ->
                FilterChip(label = mood.label, selected = moodName == mood.name, onClick = { moodName = mood.name })
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { pickingFor = "from" }) {
                Text("From: ${fromDate?.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())) ?: "Any date"}", color = colors.accent, fontSize = 13.sp)
            }
            TextButton(onClick = { pickingFor = "to" }) {
                Text("To: ${toDate?.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())) ?: "Any date"}", color = colors.accent, fontSize = 13.sp)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { oldestFirst = !oldestFirst }) {
                Text(if (oldestFirst) "Oldest first" else "Newest first", color = colors.muted, fontSize = 13.sp)
            }
        }
        if (hasFilters) {
            Row {
                TextButton(onClick = {
                    moodName = null; fromDate = null; toDate = null
                }) { Text("Clear filters", color = colors.muted, fontSize = 13.sp) }
            }
        }
        if (dateRangeInvalid) {
            Text("The “From” date is after the “To” date, so nothing can match.", color = colors.muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(8.dp))

        when {
            results == null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            debouncedQuery.isEmpty() && !hasFilters -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Search your journal", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Try a word or phrase, a date like 2026-12, or a mood.",
                        color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp
                    )
                }
            }
            results!!.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("No entries match your search.", color = colors.muted, fontSize = 15.sp)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)
            ) {
                val ordered = if (oldestFirst) results!!.reversed() else results!!
                items(ordered, key = { it.date }) { entry ->
                    SearchResultCard(entry = entry, query = debouncedQuery, onClick = { onOpenEntry(entry.date) })
                }
            }
        }
    }

    pickingFor?.let { target ->
        val initial = (if (target == "from") fromDate else toDate) ?: LocalDate.now()
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingFor = null },
            confirmButton = {
                TextButton(onClick = {
                    val millis = dateState.selectedDateMillis
                    if (millis != null) {
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        if (target == "from") fromDate = picked else toDate = picked
                    }
                    pickingFor = null
                }) { Text("Set date", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pickingFor = null }) { Text("Cancel", color = colors.muted) }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = daylogColors()
    Surface(
        onClick = onClick,
        color = if (selected) colors.accent else colors.surface,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
        modifier = Modifier.height(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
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

@Composable
private fun SearchResultCard(entry: JournalEntry, query: String, onClick: () -> Unit) {
    val colors = daylogColors()
    val snippet = JournalSearchUtils.makeSnippet(entry.text, query)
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
        if (entry.mood != null) {
            Spacer(Modifier.height(8.dp))
            MoodMarker(entry.mood)
        }
        Spacer(Modifier.height(8.dp))
        if (snippet.text.isEmpty()) {
            Text("Empty entry", color = colors.muted, fontSize = 15.sp)
        } else {
            Text(
                text = buildAnnotatedString {
                    if (snippet.matchStart >= 0 && snippet.matchLength > 0) {
                        append(snippet.text.substring(0, snippet.matchStart))
                        withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.SemiBold)) {
                            append(snippet.text.substring(snippet.matchStart, minOf(snippet.text.length, snippet.matchStart + snippet.matchLength)))
                        }
                        if (snippet.matchStart + snippet.matchLength < snippet.text.length) {
                            append(snippet.text.substring(snippet.matchStart + snippet.matchLength))
                        }
                    } else {
                        append(snippet.text)
                    }
                },
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
