package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.data.Routine
import java.time.LocalDate

/**
 * Today's routines: list with completion toggles, streaks, inline rename,
 * delete and add. Shared by the diary screen and the Habit Tracker.
 */
@Composable
fun RoutinesSection(viewModel: DaylogViewModel) {
    val colors = daylogColors()
    val todayDate = remember { LocalDate.now() }
    val today = todayDate.toString()
    val routines by viewModel.routines().collectAsState(initial = emptyList())
    val allCompletions by viewModel.allCompletions().collectAsState(initial = emptyList())
    var newRoutine by rememberSaveable { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var editingTitle by remember { mutableStateOf("") }
    var routineToDelete by remember { mutableStateOf<Routine?>(null) }
    val completedIds = allCompletions
        .filter { it.completed && it.date == today }
        .map { it.routineId }
        .toSet()
    val streaksByRoutine = remember(allCompletions, routines, todayDate) {
        routines.associate { routine ->
            routine.id to StreakCalculator.calculate(
                allCompletions.filter { it.routineId == routine.id && it.completed }.mapNotNull { parseJournalDate(it.date) },
                todayDate
            )
        }
    }

    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("TODAY’S ROUTINES")
            Text("${completedIds.size} / ${routines.size}", color = colors.muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            routines.forEach { routine ->
                val checked = routine.id in completedIds
                if (editingId == routine.id) {
                    Surface(color = colors.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            SectionLabel("EDIT ROUTINE")
                            streaksByRoutine[routine.id]?.takeIf { it.totalCompletedDays > 0 }?.let { streaks ->
                                Spacer(Modifier.height(12.dp))
                                Text("Current streak: ${streaks.currentStreak} days", color = colors.accent, fontSize = 13.sp)
                                Spacer(Modifier.height(4.dp))
                                Text("Longest streak: ${streaks.longestStreak} days", color = colors.muted, fontSize = 13.sp)
                                Spacer(Modifier.height(4.dp))
                                Text("Total completed: ${streaks.totalCompletedDays} days", color = colors.muted, fontSize = 13.sp)
                            }
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = editingTitle,
                                onValueChange = { editingTitle = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Routine title", color = colors.muted) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = daylogFieldColors()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { editingId = null }) { Text("Cancel", color = colors.muted) }
                                TextButton(
                                    onClick = {
                                        val cleanTitle = editingTitle.trim()
                                        if (cleanTitle.isNotEmpty()) { viewModel.renameRoutine(routine.id, cleanTitle); editingId = null }
                                    },
                                    enabled = editingTitle.isNotBlank()
                                ) { Text("Save", color = if (editingTitle.isNotBlank()) colors.accent else colors.muted) }
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = { viewModel.setRoutineCompletion(routine.id, today, !checked) },
                        color = colors.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    routine.title,
                                    color = if (checked) colors.muted else Color.White,
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { value -> viewModel.setRoutineCompletion(routine.id, today, value) },
                                    colors = CheckboxDefaults.colors(checkedColor = colors.accent, uncheckedColor = colors.muted, checkmarkColor = colors.background)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { editingId = routine.id; editingTitle = routine.title },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                                ) { Text("Edit", color = colors.accent, fontSize = 13.sp) }
                                TextButton(
                                    onClick = { routineToDelete = routine },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                                ) { Text("Delete", color = colors.muted, fontSize = 13.sp) }
                                streaksByRoutine[routine.id]?.takeIf { it.currentStreak > 0 }?.let { streaks ->
                                    Text(
                                        "${streaks.currentStreak}-day streak",
                                        color = colors.accent,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(start = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (routines.isEmpty()) Text(
            "No routines yet. Start with one small ritual.",
            color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                newRoutine,
                { newRoutine = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Add a routine", color = colors.muted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = daylogFieldColors()
            )
            PrimaryButton(
                text = "Add",
                onClick = { viewModel.addRoutine(newRoutine); newRoutine = "" },
                enabled = newRoutine.isNotBlank()
            )
        }

    }

    routineToDelete?.let { routine ->
        AlertDialog(
            onDismissRequest = { routineToDelete = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete routine?", color = Color.White) },
            text = { Text("“${routine.title}” and its completion history will be permanently removed from this device.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteRoutine(routine.id); if (editingId == routine.id) editingId = null; routineToDelete = null }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { routineToDelete = null }) { Text("Cancel", color = colors.accent) }
            }
        )
    }
}
