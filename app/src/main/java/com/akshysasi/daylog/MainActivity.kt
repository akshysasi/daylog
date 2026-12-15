package com.akshysasi.daylog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.data.Routine
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Ink = Color(0xFF0B0B0C)
private val Panel = Color(0xFF171719)
private val Hairline = Color(0xFF2B2B30)
private val Silver = Color(0xFFC7C7CC)
private val Muted = Color(0xFF8E8E94)
private val Faint = Color(0xFF66666B)
private val Danger = Color(0xFFD99A9A)

class MainActivity : ComponentActivity() {
    private val daylogViewModel: DaylogViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DaylogApp(daylogViewModel) }
    }
}

@Composable
private fun daylogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Ink,
    unfocusedContainerColor = Ink,
    focusedBorderColor = Silver,
    unfocusedBorderColor = Hairline,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = Silver
)

@Composable private fun DaylogApp(viewModel: DaylogViewModel) {
    val today = LocalDate.now().toString()
    val journal by viewModel.journalFor(today).collectAsState(initial = null)
    val routines by viewModel.routines().collectAsState(initial = emptyList())
    val completions by viewModel.completionsFor(today).collectAsState(initial = emptyList())
    var entry by remember(today) { mutableStateOf("") }
    var newRoutine by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var editingTitle by remember { mutableStateOf("") }
    var routineToDelete by remember { mutableStateOf<Routine?>(null) }
    LaunchedEffect(journal) { journal?.let { entry = it.text } }
    val completedIds = completions.filter { it.completed }.map { it.routineId }.toSet()
    val date = LocalDate.parse(today).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    val greeting = when (LocalTime.now().hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }

    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Silver, onPrimary = Ink, onBackground = Color.White, onSurface = Color.White, onSurfaceVariant = Muted, outline = Hairline)) {
        Surface(color = Ink, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp)) {
                Text("DAYLOG", color = Silver, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(40.dp))
                Text(date, color = Muted, fontSize = 14.sp, letterSpacing = 0.4.sp)
                Spacer(Modifier.height(10.dp))
                Text("$greeting.", color = Color.White, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Light)
                Spacer(Modifier.height(10.dp))
                Text("Make a little room for yourself.", color = Muted, fontSize = 15.sp, lineHeight = 22.sp)
                Spacer(Modifier.height(36.dp))
                Text("JOURNAL", color = Silver, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = entry, onValueChange = { entry = it; saved = false }, modifier = Modifier.fillMaxWidth().height(176.dp), placeholder = { Text("What is on your mind today?", color = Color(0xFF77777D)) }, shape = RoundedCornerShape(18.dp), colors = daylogFieldColors())
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    if (saved) Text("Saved", color = Silver, fontSize = 13.sp, modifier = Modifier.padding(end = 14.dp))
                    Button(onClick = { viewModel.saveJournal(today, entry) { saved = true } }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Silver, contentColor = Ink, disabledContainerColor = Panel, disabledContentColor = Muted)) { Text("Save entry") }
                }
                Spacer(Modifier.height(36.dp))
                HorizontalDivider(color = Hairline)
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("TODAY’S ROUTINES", color = Silver, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text("${completedIds.size} / ${routines.size}", color = Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    routines.forEach { routine ->
                        val checked = routine.id in completedIds
                        if (editingId == routine.id) {
                            Surface(color = Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Silver.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("EDIT ROUTINE", color = Silver, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedTextField(value = editingTitle, onValueChange = { editingTitle = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Routine title", color = Muted) }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = daylogFieldColors())
                                    Spacer(Modifier.height(8.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { editingId = null }) { Text("Cancel", color = Muted) }
                                        TextButton(onClick = { val cleanTitle = editingTitle.trim(); if (cleanTitle.isNotEmpty()) { viewModel.renameRoutine(routine.id, cleanTitle); editingId = null } }, enabled = editingTitle.isNotBlank()) { Text("Save", color = if (editingTitle.isNotBlank()) Silver else Muted) }
                                    }
                                }
                            }
                        } else {
                            Surface(onClick = { viewModel.setRoutineCompletion(routine.id, today, !checked) }, color = Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Hairline), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(routine.title, color = if (checked) Muted else Color.White, fontSize = 16.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                        Checkbox(checked = checked, onCheckedChange = { value -> viewModel.setRoutineCompletion(routine.id, today, value) }, colors = CheckboxDefaults.colors(checkedColor = Silver, uncheckedColor = Muted, checkmarkColor = Ink))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { editingId = routine.id; editingTitle = routine.title }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) { Text("Edit", color = Silver, fontSize = 13.sp) }
                                        TextButton(onClick = { routineToDelete = routine }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) { Text("Delete", color = Muted, fontSize = 13.sp) }
                                    }
                                }
                            }
                        }
                    }
                }
                if (routines.isEmpty()) Text("No routines yet. Start with one small ritual.", color = Muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(vertical = 12.dp))
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newRoutine, { newRoutine = it }, modifier = Modifier.weight(1f), placeholder = { Text("Add a routine", color = Muted) }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = daylogFieldColors())
                    Button(onClick = { viewModel.addRoutine(newRoutine); newRoutine = "" }, enabled = newRoutine.isNotBlank(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Silver, contentColor = Ink, disabledContainerColor = Panel, disabledContentColor = Muted)) { Text("Add") }
                }
                Spacer(Modifier.height(32.dp))
                HorizontalDivider(color = Hairline)
                Spacer(Modifier.height(16.dp))
                Text("A quiet moment, kept for you.", color = Faint, fontSize = 12.sp, fontStyle = FontStyle.Italic, modifier = Modifier.padding(bottom = 16.dp))
            }
            routineToDelete?.let { routine ->
                AlertDialog(
                    onDismissRequest = { routineToDelete = null },
                    containerColor = Panel,
                    shape = RoundedCornerShape(20.dp),
                    title = { Text("Delete routine?", color = Color.White) },
                    text = { Text("“${routine.title}” and its completion history will be permanently removed from this device.", color = Muted) },
                    confirmButton = {
                        TextButton(onClick = { viewModel.deleteRoutine(routine.id); if (editingId == routine.id) editingId = null; routineToDelete = null }) { Text("Delete", color = Danger) }
                    },
                    dismissButton = {
                        TextButton(onClick = { routineToDelete = null }) { Text("Cancel", color = Silver) }
                    }
                )
            }
        }
    }
}
