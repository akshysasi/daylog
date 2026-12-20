package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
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
import com.akshysasi.daylog.data.Goal
import com.akshysasi.daylog.data.GoalCategory
import com.akshysasi.daylog.data.GoalProgressCalculator
import com.akshysasi.daylog.data.GoalProgressType
import com.akshysasi.daylog.data.GoalStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun goalCreatedDate(goal: Goal): LocalDate =
    Instant.ofEpochMilli(goal.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
fun GoalsScreen(viewModel: DaylogViewModel, onOpenGoal: (Long) -> Unit, onCreateGoal: () -> Unit, onBack: () -> Unit) {
    val colors = daylogColors()
    val goals by viewModel.goals().collectAsState(initial = null)
    val links by viewModel.goalLinks().collectAsState(initial = emptyList())
    val routines by viewModel.routines().collectAsState(initial = emptyList())
    val completions by viewModel.allCompletions().collectAsState(initial = emptyList())

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Goals", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Small intentions, kept visible.",
            color = colors.muted, fontSize = 15.sp,
            modifier = Modifier.padding(start = 48.dp)
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(text = "New goal", onClick = onCreateGoal, modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(28.dp))
        when {
            goals == null -> Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            goals!!.isEmpty() -> Text(
                "No goals yet. Start with one meaningful intention.",
                color = colors.muted, fontSize = 15.sp, lineHeight = 22.sp
            )
            else -> {
                val active = goals!!.filter { it.status != GoalStatus.COMPLETED.name }
                val completed = goals!!.filter { it.status == GoalStatus.COMPLETED.name }
                if (active.isNotEmpty()) {
                    SectionLabel("ACTIVE")
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        active.forEach { goal ->
                            GoalCard(goal, links, routines, completions) { onOpenGoal(goal.id) }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
                if (completed.isNotEmpty()) {
                    SectionLabel("COMPLETED")
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        completed.forEach { goal ->
                            GoalCard(goal, links, routines, completions) { onOpenGoal(goal.id) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun GoalCard(
    goal: Goal,
    links: List<com.akshysasi.daylog.data.GoalRoutineLink>,
    routines: List<com.akshysasi.daylog.data.Routine>,
    completions: List<com.akshysasi.daylog.data.RoutineCompletion>,
    onClick: () -> Unit
) {
    val colors = daylogColors()
    val linkedIds = links.filter { it.goalId == goal.id }.map { it.routineId }.toSet()
    val progress = GoalProgressCalculator.calculate(goal, linkedIds, completions, goalCreatedDate(goal))
    NoirCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(goal.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    GoalCategory.fromName(goal.category)?.label ?: goal.category,
                    color = colors.muted, fontSize = 12.sp
                )
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = colors.muted)
        }
        Spacer(Modifier.height(12.dp))
        if (progress.percent != null) {
            LinearProgressIndicator(
                progress = { progress.percent / 100f },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = colors.accent,
                trackColor = colors.border
            )
            Spacer(Modifier.height(8.dp))
        }
        Text(
            progressLabel(progress.currentValue, progress.targetValue, progress.percent, progress.isRoutineLinked, linkedIds.size),
            color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
        )
    }
}

private fun progressLabel(current: Int, target: Int?, percent: Int?, routineLinked: Boolean, linkedCount: Int): String {
    val base = when {
        target != null && percent != null -> "$current / $target · $percent%"
        target != null -> "$current / $target"
        else -> "$current"
    }
    return if (routineLinked) "$base · routine-linked" else "$base · manual"
}

@Composable
fun GoalDetailScreen(viewModel: DaylogViewModel, goalId: Long, onBack: () -> Unit, onDeleted: () -> Unit) {
    val colors = daylogColors()
    val goals by viewModel.goals().collectAsState(initial = null)
    val links by viewModel.goalLinks().collectAsState(initial = emptyList())
    val routines by viewModel.routines().collectAsState(initial = emptyList())
    val completions by viewModel.allCompletions().collectAsState(initial = emptyList())
    var editing by remember(goalId) { mutableStateOf(false) }
    var showDelete by remember(goalId) { mutableStateOf(false) }
    var showLinkPicker by remember(goalId) { mutableStateOf(false) }

    val goal = goals?.firstOrNull { it.id == goalId }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (editing) editing = false else onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text(
                if (editing) "Edit goal" else "Goal",
                color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light
            )
        }
        Spacer(Modifier.height(20.dp))

        when {
            goals == null -> Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            goal == null -> Text("This goal could not be found.", color = colors.muted, fontSize = 15.sp)
            editing -> {
                val initialLinks = links.filter { it.goalId == goal.id }.map { it.routineId }.toSet()
                GoalForm(
                    viewModel = viewModel,
                    existing = goal,
                    initialLinkedIds = initialLinks,
                    onCancel = { editing = false },
                    onSaved = { editing = false }
                )
            }
            else -> {
                val linkedIds = links.filter { it.goalId == goal.id }.map { it.routineId }.toSet()
                val linkedRoutines = routines.filter { it.id in linkedIds }
                val progress = GoalProgressCalculator.calculate(goal, linkedIds, completions, goalCreatedDate(goal))
                val isCompleted = goal.status == GoalStatus.COMPLETED.name

                Text(goal.title, color = Color.White, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Light)
                Spacer(Modifier.height(8.dp))
                Text(
                    (GoalCategory.fromName(goal.category)?.label ?: goal.category) +
                        if (isCompleted) " · Completed" else " · Active",
                    color = colors.muted, fontSize = 13.sp
                )
                if (goal.description.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    Text(goal.description, color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 22.sp)
                }
                Spacer(Modifier.height(20.dp))

                NoirCard(Modifier.fillMaxWidth()) {
                    if (progress.percent != null) {
                        Text("${progress.percent}%", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${progress.currentValue} of ${progress.targetValue}",
                            color = colors.muted, fontSize = 13.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { progress.percent / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = colors.accent,
                            trackColor = colors.border
                        )
                    } else {
                        Text("${progress.currentValue}", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (progress.isRoutineLinked) "completions counted so far" else "progress so far (no target set)",
                            color = colors.muted, fontSize = 13.sp
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (progress.isRoutineLinked) "Calculated automatically from linked routines" else "Entered manually by you",
                        color = colors.faint, fontSize = 12.sp
                    )
                    if (!progress.isRoutineLinked) {
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { viewModel.setManualProgress(goal.id, progress.currentValue - 1) },
                                enabled = progress.currentValue > 0
                            ) { Text("− 1", color = colors.accent) }
                            Text("Progress", color = colors.muted, fontSize = 13.sp)
                            TextButton(onClick = { viewModel.setManualProgress(goal.id, progress.currentValue + 1) }) {
                                Text("+ 1", color = colors.accent)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                DetailMetaRow("Created", formatFullDate(goalCreatedDate(goal)))
                goal.targetDate?.let { target ->
                    DetailMetaRow("Target date", parseJournalDate(target)?.let { formatFullDate(it) } ?: target)
                }
                if (progress.isRoutineLinked) {
                    Spacer(Modifier.height(8.dp))
                    DetailMetaRow("Type", "Routine-linked")
                } else {
                    Spacer(Modifier.height(8.dp))
                    DetailMetaRow("Type", "Manual progress")
                }

                if (progress.isRoutineLinked) {
                    Spacer(Modifier.height(24.dp))
                    SectionLabel("LINKED ROUTINES")
                    Spacer(Modifier.height(12.dp))
                    if (linkedRoutines.isEmpty()) {
                        Text("No routines linked yet.", color = colors.muted, fontSize = 14.sp)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            linkedRoutines.forEach { routine ->
                                Surface(
                                    color = colors.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(routine.title, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                                        TextButton(onClick = { viewModel.unlinkRoutineFromGoal(goal.id, routine.id) }) {
                                            Text("Unlink", color = colors.danger, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { showLinkPicker = true }) { Text("Link a routine", color = colors.accent) }
                }

                Spacer(Modifier.height(28.dp))
                HorizontalDivider(color = colors.border)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { editing = true }) { Text("Edit", color = colors.accent) }
                    if (isCompleted) {
                        TextButton(onClick = { viewModel.setGoalCompleted(goal.id, false) }) {
                            Text("Reopen", color = colors.accent)
                        }
                    } else {
                        TextButton(onClick = { viewModel.setGoalCompleted(goal.id, true) }) {
                            Text("Mark completed", color = colors.accent)
                        }
                    }
                    TextButton(onClick = { showDelete = true }) { Text("Delete", color = colors.danger) }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showDelete && goal != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete this goal?", color = Color.White) },
            text = { Text("“${goal.title}” will be permanently removed. Linked routines themselves are kept.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteGoal(goal.id); showDelete = false; onDeleted() }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancel", color = colors.accent) }
            }
        )
    }

    if (showLinkPicker && goal != null) {
        val linkedIds = links.filter { it.goalId == goal.id }.map { it.routineId }.toSet()
        val candidates = routines.filter { it.id !in linkedIds }
        AlertDialog(
            onDismissRequest = { showLinkPicker = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Link a routine", color = Color.White) },
            text = {
                if (candidates.isEmpty()) {
                    Text("No unlinked routines available.", color = colors.muted)
                } else {
                    Column {
                        candidates.forEach { routine ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    viewModel.linkRoutineToGoal(goal.id, routine.id)
                                    showLinkPicker = false
                                }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(routine.title, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = colors.muted)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showLinkPicker = false }) { Text("Cancel", color = colors.muted) }
            }
        )
    }
}

@Composable
private fun DetailMetaRow(label: String, value: String) {
    val colors = daylogColors()
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = colors.muted, fontSize = 14.sp)
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalForm(
    viewModel: DaylogViewModel,
    existing: Goal?,
    initialLinkedIds: Set<Long>,
    onCancel: () -> Unit,
    onSaved: () -> Unit
) {
    val colors = daylogColors()
    val routines by viewModel.routines().collectAsState(initial = emptyList())

    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing?.id) { mutableStateOf(existing?.description ?: "") }
    var category by remember(existing?.id) {
        mutableStateOf(GoalCategory.fromName(existing?.category) ?: GoalCategory.PERSONAL)
    }
    var targetDate by remember(existing?.id) { mutableStateOf(existing?.targetDate) }
    var progressType by remember(existing?.id) {
        mutableStateOf(
            if (existing?.progressType == GoalProgressType.ROUTINE.name) GoalProgressType.ROUTINE else GoalProgressType.MANUAL
        )
    }
    var targetText by remember(existing?.id) {
        mutableStateOf(existing?.manualTarget?.toString() ?: "")
    }
    var linkedIds by remember(existing?.id) { mutableStateOf(initialLinkedIds) }
    var pickingDate by remember { mutableStateOf(false) }

    Column {
        Text("TITLE", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = title, onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("e.g. Read 12 books", color = colors.muted) },
            shape = RoundedCornerShape(14.dp), colors = daylogFieldColors()
        )
        Spacer(Modifier.height(18.dp))
        Text("DESCRIPTION · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = description, onValueChange = { description = it },
            modifier = Modifier.fillMaxWidth().height(96.dp),
            placeholder = { Text("Why does this goal matter?", color = colors.muted) },
            shape = RoundedCornerShape(14.dp), colors = daylogFieldColors()
        )
        Spacer(Modifier.height(18.dp))
        Text("CATEGORY", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoalCategory.entries.forEach { option ->
                val selected = category == option
                Surface(
                    onClick = { category = option },
                    color = if (selected) colors.accent else colors.surface,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                    modifier = Modifier.height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            option.label,
                            color = if (selected) colors.onAccent else colors.muted,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 14.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("PROGRESS TYPE", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(6.dp))
        if (existing != null) {
            Text(
                if (progressType == GoalProgressType.ROUTINE) "Routine-linked (calculated from routines)" else "Manual progress",
                color = colors.muted, fontSize = 13.sp
            )
        } else {
            ProgressTypeRow("Manual progress", "You update the count yourself", progressType == GoalProgressType.MANUAL) {
                progressType = GoalProgressType.MANUAL
            }
            ProgressTypeRow("Routine-linked", "Counted from linked routine completions", progressType == GoalProgressType.ROUTINE) {
                progressType = GoalProgressType.ROUTINE
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            if (progressType == GoalProgressType.ROUTINE) "TARGET CHECK-INS · OPTIONAL" else "TARGET · OPTIONAL",
            color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = targetText,
            onValueChange = { targetText = it.filter { c -> c.isDigit() }.take(6) },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(if (progressType == GoalProgressType.ROUTINE) "e.g. 30" else "e.g. 12", color = colors.muted) },
            shape = RoundedCornerShape(14.dp), colors = daylogFieldColors()
        )

        Spacer(Modifier.height(18.dp))
        Text("TARGET DATE · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { pickingDate = true }) {
                Text(
                    targetDate?.let { parseJournalDate(it)?.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())) ?: it } ?: "Choose date",
                    color = colors.accent, fontSize = 14.sp
                )
            }
            if (targetDate != null) {
                TextButton(onClick = { targetDate = null }) { Text("Clear", color = colors.muted, fontSize = 13.sp) }
            }
        }

        if (progressType == GoalProgressType.ROUTINE) {
            Spacer(Modifier.height(18.dp))
            Text("LINKED ROUTINES", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(8.dp))
            if (routines.isEmpty()) {
                Text("Create a routine on Home first, then link it here.", color = colors.muted, fontSize = 13.sp)
            } else {
                routines.forEach { routine ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            linkedIds = if (routine.id in linkedIds) linkedIds - routine.id else linkedIds + routine.id
                        }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = routine.id in linkedIds,
                            onCheckedChange = { checked ->
                                linkedIds = if (checked) linkedIds + routine.id else linkedIds - routine.id
                            },
                            colors = CheckboxDefaults.colors(checkedColor = colors.accent, uncheckedColor = colors.muted, checkmarkColor = colors.onAccent)
                        )
                        Text(routine.title, color = Color.White, fontSize = 15.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) { Text("Cancel", color = colors.muted) }
            Spacer(Modifier.height(0.dp))
            PrimaryButton(
                text = if (existing == null) "Create goal" else "Save changes",
                enabled = title.isNotBlank(),
                onClick = {
                    val target = targetText.toIntOrNull()?.takeIf { it > 0 }
                    if (existing == null) {
                        viewModel.createGoal(title, description, category, targetDate, progressType, target, linkedIds, onSaved = onSaved)
                    } else {
                        viewModel.updateGoal(
                            existing.copy(
                                title = title,
                                description = description.trim(),
                                category = category.name,
                                targetDate = targetDate,
                                manualTarget = target
                            ),
                            if (progressType == GoalProgressType.ROUTINE) linkedIds else emptySet(),
                            onSaved = onSaved
                        )
                    }
                }
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (pickingDate) {
        val initial = targetDate?.let { parseJournalDate(it) } ?: LocalDate.now()
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { millis ->
                        targetDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    pickingDate = false
                }) { Text("Set date", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = false }) { Text("Cancel", color = colors.muted) }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}

@Composable
private fun ProgressTypeRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val colors = daylogColors()
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = colors.accent, unselectedColor = colors.muted)
        )
        Column(Modifier.padding(start = 8.dp)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun GoalCreateScreen(viewModel: DaylogViewModel, onBack: () -> Unit) {
    val colors = daylogColors()
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("New goal", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(20.dp))
        GoalForm(viewModel = viewModel, existing = null, initialLinkedIds = emptySet(), onCancel = onBack, onSaved = onBack)
    }
}
