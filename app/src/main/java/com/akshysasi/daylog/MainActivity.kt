package com.akshysasi.daylog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Ink = Color(0xFF0B0B0C)
private val Panel = Color(0xFF171719)
private val Silver = Color(0xFFC7C7CC)

class MainActivity : ComponentActivity() {
    private val daylogViewModel: DaylogViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DaylogApp(daylogViewModel) }
    }
}

@Composable private fun DaylogApp(viewModel: DaylogViewModel) {
    val today = LocalDate.now().toString()
    val journal by viewModel.journalFor(today).collectAsState(initial = null)
    val routines by viewModel.routines().collectAsState(initial = emptyList())
    val completions by viewModel.completionsFor(today).collectAsState(initial = emptyList())
    var entry by remember(today) { mutableStateOf("") }
    var newRoutine by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(journal) { journal?.let { entry = it.text } }
    val completedIds = completions.filter { it.completed }.map { it.routineId }.toSet()
    val date = LocalDate.parse(today).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    val greeting = when (LocalTime.now().hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }

    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Silver, onBackground = Color.White, onSurface = Color.White)) {
        Surface(color = Ink, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp)) {
                Text("DAYLOG", color = Silver, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(36.dp))
                Text(date, color = Silver, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Text("$greeting.", fontSize = 34.sp, fontWeight = FontWeight.Light)
                Text("Make a little room for yourself.", color = Color(0xFF88888E), fontSize = 15.sp)
                Spacer(Modifier.height(34.dp))
                Text("JOURNAL", color = Silver, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = entry, onValueChange = { entry = it; saved = false }, modifier = Modifier.fillMaxWidth().height(180.dp), placeholder = { Text("What is on your mind today?", color = Color(0xFF77777D)) }, shape = RoundedCornerShape(18.dp), colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color(0xFF303034), focusedBorderColor = Silver, cursorColor = Silver))
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (saved) Text("Saved", color = Silver, modifier = Modifier.padding(end = 12.dp, top = 12.dp))
                    Button(onClick = { viewModel.saveJournal(today, entry) { saved = true } }) { Text("Save entry") }
                }
                Spacer(Modifier.height(26.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TODAY’S ROUTINES", color = Silver, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text("${completedIds.size} / ${routines.size}", color = Color(0xFF88888E), fontSize = 12.sp)
                }
                Spacer(Modifier.height(10.dp))
                routines.forEach { routine ->
                    val checked = routine.id in completedIds
                    Surface(onClick = { viewModel.setRoutineCompletion(routine.id, today, !checked) }, color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(routine.title, color = if (checked) Color(0xFF77777D) else Color.White, modifier = Modifier.weight(1f).padding(top = 14.dp))
                            Checkbox(checked = checked, onCheckedChange = { value -> viewModel.setRoutineCompletion(routine.id, today, value) }, colors = CheckboxDefaults.colors(checkedColor = Silver, checkmarkColor = Ink))
                        }
                    }
                }
                if (routines.isEmpty()) Text("Start with one small ritual.", color = Color(0xFF88888E), modifier = Modifier.padding(vertical = 12.dp))
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(newRoutine, { newRoutine = it }, modifier = Modifier.weight(1f), placeholder = { Text("Add a routine") }, singleLine = true)
                    Button(onClick = { viewModel.addRoutine(newRoutine); newRoutine = "" }) { Text("Add") }
                }
                Spacer(Modifier.height(24.dp))
                Text("A quiet moment, kept for you.", color = Color(0xFF66666B), fontSize = 12.sp, modifier = Modifier.padding(bottom = 16.dp))
            }
        }
    }
}

