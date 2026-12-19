package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.akshysasi.daylog.data.PersonReflection
import com.akshysasi.daylog.data.person.PersonOption
import com.akshysasi.daylog.data.person.PersonOptions
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val reflectionStarters = listOf(
    "What makes this person admirable?",
    "What did I learn from their life?",
    "What challenges did they overcome?",
    "Which of their qualities would I like to develop?",
    "What is one idea I want to remember?",
    "How could I apply something I learned from them?"
)

@Composable
fun PersonScreen(viewModel: DaylogViewModel, onBack: () -> Unit) {
    val colors = daylogColors()
    val today = remember { LocalDate.now() }
    val currentMonday = remember(today) { mondayOfWeek(today) }

    var weekShift by rememberSaveable { mutableStateOf(0) }
    var tab by rememberSaveable { mutableStateOf("week") } // week | browse | add
    var browseQuery by rememberSaveable { mutableStateOf("") }
    var browseSelectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSelectionKey by remember { mutableStateOf<String?>(null) }
    var deleteReflectionTarget by remember { mutableStateOf<PersonReflection?>(null) }

    val weekStart = remember(currentMonday, weekShift) { currentMonday.plusWeeks(weekShift.toLong()) }
    val weekStartIso = weekStart.toString()

    val selections by viewModel.personSelections().collectAsState(initial = emptyList())
    val customPeople by viewModel.customPeople().collectAsState(initial = emptyList())
    val reflections by viewModel.personReflections().collectAsState(initial = emptyList())

    val allOptions = remember(customPeople) { PersonOptions.all(customPeople) }
    val selectionForWeek = selections.firstOrNull { it.weekStartDate == weekStartIso }
    val selectedOption = selectionForWeek?.let { PersonOptions.resolve(it.personKey, customPeople) }
    val browsedOption = browseSelectedKey?.let { key -> allOptions.firstOrNull { it.key == key } }
    val existingReflection = if (selectedOption != null) {
        reflections.firstOrNull { it.personId == selectedOption.key && it.weekStartDate == weekStartIso }
    } else null

    var reflectionText by remember(selectedOption?.key, weekStartIso) { mutableStateOf("") }
    var loadedKey by remember { mutableStateOf("") }
    LaunchedEffect(existingReflection?.id, selectedOption?.key, weekStartIso) {
        val key = "${selectedOption?.key}|$weekStartIso"
        if (loadedKey != key) {
            reflectionText = existingReflection?.reflectionText.orEmpty()
            loadedKey = key
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Person of the Week", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f))
            if (tab != "week") {
                TextButton(onClick = { tab = "week" }) { Text("This week", color = colors.accent, fontSize = 13.sp) }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { weekShift--; tab = "week" }) {
                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous week", tint = colors.accent)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (weekShift == 0) "This week" else "Week of ${formatFullDate(weekStart)}",
                    color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                )
                if (weekShift == 0) {
                    Text("Week of ${formatFullDate(weekStart)}", color = colors.muted, fontSize = 12.sp)
                }
            }
            IconButton(onClick = { if (weekShift < 0) { weekShift++; tab = "week" } }, enabled = weekShift < 0) {
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = "Next week",
                    tint = if (weekShift < 0) colors.accent else colors.faint
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        when (tab) {
            "browse" -> {
                Text("Choose who to study ${if (weekShift == 0) "this week" else "in the week of ${formatFullDate(weekStart)}"}.", color = colors.muted, fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = browseQuery,
                    onValueChange = { browseQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search people by name…", color = colors.muted) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search people", tint = colors.muted) },
                    trailingIcon = {
                        if (browseQuery.isNotEmpty()) {
                            IconButton(onClick = { browseQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = colors.muted)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = daylogFieldColors()
                )
                Spacer(Modifier.height(16.dp))

                if (browsedOption != null) {
                    PersonProfileContent(browsedOption)
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton(
                        text = "Select as Person of the Week",
                        onClick = {
                            if (selectionForWeek != null && selectionForWeek.personKey != browsedOption.key) {
                                pendingSelectionKey = browsedOption.key
                            } else {
                                viewModel.setPersonSelection(browsedOption.key, weekStartIso)
                                tab = "week"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(20.dp))
                    HorizontalDivider(color = colors.border)
                    Spacer(Modifier.height(20.dp))
                }

                SectionLabel("ALL PEOPLE")
                Spacer(Modifier.height(12.dp))
                val results = PersonOptions.search(allOptions, browseQuery)
                if (results.isEmpty()) {
                    Text("No people match your search.", color = colors.muted, fontSize = 14.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        results.forEach { option ->
                            Surface(
                                onClick = { browseSelectedKey = option.key },
                                color = colors.surface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(option.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                        if (option.isCustom) {
                                            Text("CUSTOM", color = colors.faint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(option.subtitle, color = colors.muted, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                PrimaryButton(
                    text = "Add a custom person",
                    onClick = { tab = "add" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            "add" -> {
                CustomPersonForm(
                    onCancel = { tab = "browse" },
                    onSave = { fields ->
                        viewModel.createCustomPerson(
                            name = fields.name,
                            biography = fields.biography,
                            field = fields.field,
                            contributions = fields.contributions,
                            admiration = fields.admiration,
                            researchTopics = fields.researchTopics,
                            imageUrl = fields.imageUrl
                        ) { newId ->
                            browseSelectedKey = "custom:$newId"
                            tab = "browse"
                        }
                    }
                )
            }
            else -> {
                if (selectedOption == null) {
                    NoirCard(Modifier.fillMaxWidth()) {
                        Text("No person selected for this week.", color = Color.White, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Light)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Choose someone you genuinely want to learn from. Daylog will never pick for you.",
                            color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(18.dp))
                        PrimaryButton(
                            text = "Choose Your Person",
                            onClick = { tab = "browse" },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    PersonProfileContent(selectedOption)
                    Spacer(Modifier.height(20.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { tab = "browse" }) { Text("Change selection", color = colors.accent) }
                        selectionForWeek?.let { selection ->
                            Text(
                                "Selected ${formatFullDate(parseJournalDate(selection.weekStartDate) ?: weekStart)}",
                                color = colors.faint, fontSize = 11.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SectionLabel("YOUR REFLECTION")
                    Spacer(Modifier.height(8.dp))
                    Text("Start from a question, if you like:", color = colors.faint, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    reflectionStarters.forEach { starter ->
                        TextButton(
                            onClick = {
                                reflectionText = if (reflectionText.isBlank()) "$starter\n" else reflectionText.trimEnd() + "\n\n$starter\n"
                            },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                        ) { Text(starter, color = colors.muted, fontSize = 13.sp) }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reflectionText,
                        onValueChange = { reflectionText = it },
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        placeholder = { Text("What did you learn from ${selectedOption.name}?", color = colors.muted) },
                        shape = RoundedCornerShape(18.dp),
                        colors = daylogFieldColors()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        PrimaryButton(
                            text = "Save reflection",
                            enabled = reflectionText.isNotBlank(),
                            onClick = { viewModel.savePersonReflection(selectedOption.key, weekStartIso, reflectionText) }
                        )
                    }
                    existingReflection?.let { reflection ->
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { deleteReflectionTarget = reflection }) {
                                Text("Delete reflection", color = colors.danger, fontSize = 13.sp)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(28.dp))
                HorizontalDivider(color = colors.border)
                Spacer(Modifier.height(20.dp))
                SectionLabel("PERSON HISTORY")
                Spacer(Modifier.height(12.dp))
                val historyEntries = buildHistoryEntries(selections, reflections, customPeople)
                if (historyEntries.isEmpty()) {
                    Text("Nothing studied yet. Your first chosen person will appear here.", color = colors.muted, fontSize = 14.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        historyEntries.forEach { history ->
                            NoirCard(Modifier.fillMaxWidth(), onClick = {
                                val targetMonday = parseJournalDate(history.weekStartDate)
                                if (targetMonday != null) {
                                    weekShift = ChronoUnit.WEEKS.between(currentMonday, mondayOfWeek(targetMonday)).toInt()
                                    tab = "week"
                                }
                            }) {
                                Text(history.personName, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Week of ${parseJournalDate(history.weekStartDate)?.let { formatFullDate(it) } ?: history.weekStartDate}",
                                    color = colors.muted, fontSize = 12.sp
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    when {
                                        history.hasReflection -> "Reflection saved"
                                        history.hasSelection -> "Selected · no reflection yet"
                                        else -> "Reflection without a recorded selection"
                                    },
                                    color = colors.accent, fontSize = 12.sp
                                )
                                if (!history.reflectionPreview.isNullOrBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        history.reflectionPreview,
                                        color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, lineHeight = 19.sp, maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }

    if (pendingSelectionKey != null) {
        val newOption = allOptions.firstOrNull { it.key == pendingSelectionKey }
        val currentOption = selectedOption
        AlertDialog(
            onDismissRequest = { pendingSelectionKey = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Change this week's person?", color = Color.White) },
            text = {
                Text(
                    "${currentOption?.name ?: "The current selection"} will be replaced by ${newOption?.name ?: "the new selection"} for this week. " +
                        "Previous reflections stay saved in history.",
                    color = colors.muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val key = pendingSelectionKey
                    pendingSelectionKey = null
                    if (key != null) {
                        viewModel.setPersonSelection(key, weekStartIso)
                        tab = "week"
                    }
                }) { Text("Change selection", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingSelectionKey = null }) { Text("Cancel", color = colors.muted) }
            }
        )
    }

    deleteReflectionTarget?.let { reflection ->
        AlertDialog(
            onDismissRequest = { deleteReflectionTarget = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete this reflection?", color = Color.White) },
            text = { Text("Your reflection will be permanently removed. The week's selection itself is kept.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePersonReflection(reflection.id)
                    deleteReflectionTarget = null
                }) { Text("Delete", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { deleteReflectionTarget = null }) { Text("Cancel", color = colors.accent) }
            }
        )
    }
}

private data class HistoryEntry(
    val weekStartDate: String,
    val personName: String,
    val hasSelection: Boolean,
    val hasReflection: Boolean,
    val reflectionPreview: String?
)

private fun buildHistoryEntries(
    selections: List<com.akshysasi.daylog.data.PersonSelection>,
    reflections: List<PersonReflection>,
    customPeople: List<com.akshysasi.daylog.data.CustomPerson>
): List<HistoryEntry> {
    val byWeek = mutableMapOf<String, HistoryEntry>()
    selections.forEach { selection ->
        val option = PersonOptions.resolve(selection.personKey, customPeople)
        val reflection = reflections.firstOrNull { it.personId == selection.personKey && it.weekStartDate == selection.weekStartDate }
        byWeek[selection.weekStartDate] = HistoryEntry(
            weekStartDate = selection.weekStartDate,
            personName = option?.name ?: selection.personKey,
            hasSelection = true,
            hasReflection = reflection != null,
            reflectionPreview = reflection?.reflectionText
        )
    }
    reflections.forEach { reflection ->
        val key = reflection.weekStartDate
        if (key !in byWeek) {
            val option = PersonOptions.resolve(reflection.personId, customPeople)
            byWeek[key] = HistoryEntry(
                weekStartDate = key,
                personName = option?.name ?: reflection.personId,
                hasSelection = false,
                hasReflection = true,
                reflectionPreview = reflection.reflectionText
            )
        }
    }
    return byWeek.values.sortedByDescending { it.weekStartDate }
}

@Composable
private fun PersonProfileContent(option: PersonOption) {
    val colors = daylogColors()
    Column {
        Text(option.name, color = Color.White, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(8.dp))
        Text(option.subtitle, color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (option.isCustom) {
            Spacer(Modifier.height(6.dp))
            Text("Added by you", color = colors.faint, fontSize = 12.sp)
        }
        if (option.summary.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            Text(option.summary, color = Color.White.copy(alpha = 0.92f), fontSize = 16.sp, lineHeight = 25.sp)
        }
        if (!option.admiration.isNullOrBlank()) {
            Spacer(Modifier.height(16.dp))
            NoirCard(Modifier.fillMaxWidth()) {
                Text("WHY I ADMIRE THEM", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(8.dp))
                Text(option.admiration, color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, lineHeight = 21.sp)
            }
        }
        if (option.contributions.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            SectionLabel("IMPORTANT CONTRIBUTIONS")
            Spacer(Modifier.height(10.dp))
            option.contributions.forEach { contribution ->
                Text("·  $contribution", color = colors.muted, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
        }
        if (option.researchTopics.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionLabel("WAYS TO RESEARCH FURTHER")
            Spacer(Modifier.height(10.dp))
            option.researchTopics.forEachIndexed { index, topic ->
                Text("${index + 1}.  $topic", color = colors.muted, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
        }
        if (!option.imageUrl.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text("Image: ${option.imageUrl}", color = colors.faint, fontSize = 11.sp, maxLines = 1)
        }
    }
}

private data class CustomPersonFields(
    val name: String,
    val biography: String,
    val field: String,
    val contributions: String,
    val admiration: String,
    val researchTopics: String,
    val imageUrl: String?
)

@Composable
private fun CustomPersonForm(onCancel: () -> Unit, onSave: (CustomPersonFields) -> Unit) {
    val colors = daylogColors()
    var name by remember { mutableStateOf("") }
    var biography by remember { mutableStateOf("") }
    var field by remember { mutableStateOf("") }
    var contributions by remember { mutableStateOf("") }
    var admiration by remember { mutableStateOf("") }
    var researchTopics by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf("") }

    Column {
        Text("Add someone you admire. Everything stays on this device.", color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(18.dp))
        PersonField("Full name", name, { name = it }, "e.g. Kalpana Chawla")
        Spacer(Modifier.height(12.dp))
        PersonField("Field or profession", field, { field = it }, "e.g. Astronaut, poet, scientist")
        Spacer(Modifier.height(12.dp))
        PersonField("Short biography", biography, { biography = it }, "A few sentences about their life", multiline = true)
        Spacer(Modifier.height(12.dp))
        PersonField("Important contributions · one per line", contributions, { contributions = it }, "One contribution per line", multiline = true)
        Spacer(Modifier.height(12.dp))
        PersonField("Why do you admire this person?", admiration, { admiration = it }, "In your own words", multiline = true)
        Spacer(Modifier.height(12.dp))
        PersonField("Suggested research topics · one per line", researchTopics, { researchTopics = it }, "One topic per line", multiline = true)
        Spacer(Modifier.height(12.dp))
        PersonField("Image URL · optional", imageUrl, { imageUrl = it }, "https://…")
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Cancel", color = colors.muted) }
            PrimaryButton(
                text = "Save person",
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        CustomPersonFields(
                            name = name, biography = biography, field = field,
                            contributions = contributions, admiration = admiration,
                            researchTopics = researchTopics, imageUrl = imageUrl.trim().ifBlank { null }
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun PersonField(label: String, value: String, onChange: (String) -> Unit, placeholder: String, multiline: Boolean = false) {
    val colors = daylogColors()
    Column {
        Text(label.uppercase(), color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().height(if (multiline) 92.dp else 52.dp),
            placeholder = { Text(placeholder, color = colors.muted) },
            shape = RoundedCornerShape(14.dp),
            colors = daylogFieldColors()
        )
    }
}
