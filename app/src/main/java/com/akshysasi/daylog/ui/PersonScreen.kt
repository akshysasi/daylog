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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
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
import com.akshysasi.daylog.data.person.PersonCatalog
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun PersonScreen(viewModel: DaylogViewModel, onBack: () -> Unit) {
    val colors = daylogColors()
    val today = remember { LocalDate.now() }
    val currentMonday = remember(today) { mondayOfWeek(today) }
    var weekShift by rememberSaveable { mutableStateOf(0) }
    val weekStart = remember(currentMonday, weekShift) { currentMonday.plusWeeks(weekShift.toLong()) }
    val person = PersonCatalog.forWeekIndex(PersonCatalog.weekIndexFor(weekStart))

    val reflections by viewModel.personReflections().collectAsState(initial = emptyList())
    val existing = reflections.firstOrNull { it.personId == person.id && it.weekStartDate == weekStart.toString() }

    var reflectionText by remember(person.id, weekStart) { mutableStateOf("") }
    var loadedKey by remember { mutableStateOf("") }
    LaunchedEffect(existing?.id, person.id, weekStart) {
        val key = "${person.id}|$weekStart"
        if (loadedKey != key) {
            reflectionText = existing?.reflectionText.orEmpty()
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
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { weekShift-- }) {
                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous week", tint = colors.accent)
            }
            Text(
                "Week of ${formatFullDate(weekStart)}",
                color = colors.muted, fontSize = 13.sp
            )
            IconButton(onClick = { if (weekShift < 0) weekShift++ }, enabled = weekShift < 0) {
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = "Next week",
                    tint = if (weekShift < 0) colors.accent else colors.faint
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        Text(person.name, color = Color.White, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(8.dp))
        Text("${person.years} · ${person.category}", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(16.dp))
        Text(person.summary, color = Color.White.copy(alpha = 0.92f), fontSize = 16.sp, lineHeight = 25.sp)

        Spacer(Modifier.height(24.dp))
        SectionLabel("IMPORTANT CONTRIBUTIONS")
        Spacer(Modifier.height(10.dp))
        person.contributions.forEach { contribution ->
            Text("·  $contribution", color = colors.muted, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(bottom = 6.dp))
        }

        Spacer(Modifier.height(16.dp))
        SectionLabel("WAYS TO RESEARCH FURTHER")
        Spacer(Modifier.height(10.dp))
        person.researchTopics.forEachIndexed { index, topic ->
            Text("${index + 1}.  $topic", color = colors.muted, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(bottom = 6.dp))
        }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(20.dp))
        SectionLabel("YOUR REFLECTION")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = reflectionText,
            onValueChange = { reflectionText = it },
            modifier = Modifier.fillMaxWidth().height(130.dp),
            placeholder = { Text("What did you learn about ${person.name}?", color = colors.muted) },
            shape = RoundedCornerShape(18.dp),
            colors = daylogFieldColors()
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PrimaryButton(
                text = "Save reflection",
                enabled = reflectionText.isNotBlank(),
                onClick = { viewModel.savePersonReflection(person.id, weekStart.toString(), reflectionText) }
            )
        }

        if (reflections.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            HorizontalDivider(color = colors.border)
            Spacer(Modifier.height(20.dp))
            SectionLabel("REFLECTION HISTORY")
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                reflections.forEach { reflection ->
                    val reflectedPerson = PersonCatalog.byId(reflection.personId)
                    NoirCard(Modifier.fillMaxWidth()) {
                        Text(
                            reflectedPerson?.name ?: reflection.personId,
                            color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Week of ${parseJournalDate(reflection.weekStartDate)?.let { formatFullDate(it) } ?: reflection.weekStartDate}",
                            color = colors.muted, fontSize = 12.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            reflection.reflectionText,
                            color = Color.White.copy(alpha = 0.88f), fontSize = 14.sp, lineHeight = 20.sp, maxLines = 3
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                val monday = mondayOfWeek(today)
                                val targetMonday = parseJournalDate(reflection.weekStartDate)
                                if (targetMonday != null) {
                                    weekShift = ChronoUnit.WEEKS.between(monday, targetMonday).toInt()
                                }
                            }) { Text("View week", color = colors.accent, fontSize = 13.sp) }
                            TextButton(onClick = { viewModel.deletePersonReflection(reflection.id) }) {
                                Text("Delete", color = colors.danger, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}
