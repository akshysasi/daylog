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
fun JournalDetailScreen(viewModel: DaylogViewModel, date: String, onBack: () -> Unit) {
    val entry by viewModel.journalFor(date).collectAsState(initial = null)
    var editing by remember(date) { mutableStateOf(false) }
    var editedText by remember(date) { mutableStateOf("") }
    var showDeleteConfirmation by remember(date) { mutableStateOf(false) }
    var loadSettled by remember(date) { mutableStateOf(false) }

    LaunchedEffect(date) { delay(600); loadSettled = true }
    BackHandler(enabled = editing) { editing = false }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (editing) editing = false else onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Silver)
            }
            Text("All entries", color = Silver, fontSize = 14.sp)
        }
        Spacer(Modifier.height(8.dp))

        val current = entry
        when {
            current == null && !loadSettled -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Silver)
            }
            current == null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("This entry could not be found.", color = Muted, fontSize = 15.sp)
            }
            editing -> {
                Text(formatJournalHeading(date), color = Silver, fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    placeholder = { Text("What is on your mind today?", color = Muted) },
                    shape = RoundedCornerShape(18.dp),
                    colors = daylogFieldColors()
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { editing = false }) { Text("Cancel", color = Muted) }
                    TextButton(
                        onClick = {
                            if (editedText.isNotBlank()) {
                                viewModel.saveJournal(date, editedText)
                                editing = false
                            }
                        },
                        enabled = editedText.isNotBlank()
                    ) { Text("Save changes", color = if (editedText.isNotBlank()) Silver else Muted) }
                }
                Spacer(Modifier.height(16.dp))
            }
            else -> {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Text(formatJournalHeading(date), color = Silver, fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    parseJournalDate(date)?.let { full ->
                        Text(formatFullDate(full), color = Muted, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(24.dp))
                    SelectionContainer {
                        Text(current.text, color = Color.White.copy(alpha = 0.92f), fontSize = 17.sp, lineHeight = 28.sp)
                    }
                    Spacer(Modifier.height(32.dp))
                }
                HorizontalDivider(color = Hairline)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { editedText = current.text; editing = true }) { Text("Edit", color = Silver) }
                    TextButton(onClick = { showDeleteConfirmation = true }) { Text("Delete", color = Danger) }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            containerColor = Panel,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete entry?", color = Color.White) },
            text = { Text("This journal entry from ${formatJournalHeading(date)} will be permanently removed from this device.", color = Muted) },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirmation = false; viewModel.deleteJournal(date); onBack() }) {
                    Text("Delete", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancel", color = Silver) }
            }
        )
    }
}
