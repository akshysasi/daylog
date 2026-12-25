package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import com.akshysasi.daylog.R
import com.akshysasi.daylog.data.person.PersonOptions
import com.akshysasi.daylog.data.wisdom.WisdomCatalog
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DaylogViewModel,
    onOpenSettings: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenReflections: () -> Unit,
    onOpenGratitude: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenWisdom: () -> Unit,
    onOpenPerson: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenDreams: () -> Unit,
    onOpenVocabulary: () -> Unit,
    onOpenGoals: () -> Unit
) {
    val colors = daylogColors()
    val today = remember { LocalDate.now() }
    val todayIso = today.toString()
    val routines by viewModel.routines().collectAsState(initial = emptyList())
    val completions by viewModel.allCompletions().collectAsState(initial = emptyList())
    val entries by viewModel.journalHistory().collectAsState(initial = emptyList())
    val gratitudes by viewModel.gratitudeEntries().collectAsState(initial = emptyList())
    val goals by viewModel.goals().collectAsState(initial = emptyList())
    val music by viewModel.musicEntries().collectAsState(initial = emptyList())
    val dreams by viewModel.dreams().collectAsState(initial = emptyList())
    val vocabulary by viewModel.vocabularyEntries().collectAsState(initial = emptyList())
    val reflectionCount by viewModel.reflectionCount().collectAsState(initial = 0)
    val selections by viewModel.personSelections().collectAsState(initial = emptyList())
    val customPeople by viewModel.customPeople().collectAsState(initial = emptyList())

    val completedToday = completions.filter { it.completed && it.date == todayIso }.map { it.routineId }.distinct().size
    val diaryDone = entries.any { it.date == todayIso }
    val gratitudeDone = gratitudes.any { it.date == todayIso }
    val activeGoals = goals.count { it.status != "COMPLETED" }
    val wisdom = WisdomCatalog.forDate(today)
    val weekStartIso = remember(today) { mondayOfWeek(today).toString() }
    val personStatus = selections.firstOrNull { it.weekStartDate == weekStartIso }
        ?.let { PersonOptions.resolve(it.personKey, customPeople)?.name }
        ?: "Choose your person"
    val dateLabel = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    val greeting = when (LocalTime.now().hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.soho_logo),
                    contentDescription = "SOHO logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape)
                )
                Spacer(Modifier.padding(horizontal = 6.dp))
                Text("SOHO", color = colors.accent, fontSize = 15.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = colors.muted)
            }
        }
        Spacer(Modifier.height(28.dp))
        Text(dateLabel, color = colors.muted, fontSize = 14.sp, letterSpacing = 0.4.sp)
        Spacer(Modifier.height(10.dp))
        Text("$greeting.", color = Color.White, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(10.dp))
        Text("Where to, today?", color = colors.muted, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(28.dp))

        NoirCard(Modifier.fillMaxWidth()) {
            SectionLabel("TODAY")
            Spacer(Modifier.height(14.dp))
            SummaryRow("Diary", if (diaryDone) "Written" else "Not yet")
            SummaryRow("Gratitude", if (gratitudeDone) "Done" else "Not yet")
            SummaryRow("Routines", "$completedToday of ${routines.size}")
            if (routines.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { completedToday.toFloat() / routines.size },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = colors.accent,
                    trackColor = colors.border
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionLabel("ACTIVITIES")
        Spacer(Modifier.height(14.dp))

        val cards = listOf(
            ActivityCard(icon = Icons.AutoMirrored.Filled.MenuBook, title = "Diary Log", status = if (diaryDone) "Today written" else "Write today’s entry", onClick = onOpenDiary),
            ActivityCard(icon = Icons.Filled.Psychology, title = "Reflections", status = if (reflectionCount == 0) "Capture thoughts as they come." else "$reflectionCount saved", onClick = onOpenReflections),
            ActivityCard(icon = Icons.Filled.Favorite, title = "Gratitude Journal", status = if (gratitudeDone) "Done today" else "Not yet today", onClick = onOpenGratitude),
            ActivityCard(icon = Icons.Filled.CheckCircle, title = "Habit Tracker", status = "$completedToday of ${routines.size} today", onClick = onOpenHabits),
            ActivityCard(icon = Icons.Filled.Lightbulb, title = "Words of Wisdom", status = wisdom.author, onClick = onOpenWisdom),
            ActivityCard(icon = Icons.Filled.Person, title = "Person of the Week", status = personStatus, onClick = onOpenPerson),
            ActivityCard(icon = Icons.Filled.MusicNote, title = "Music Journal", status = "${music.size} saved", onClick = onOpenMusic),
            ActivityCard(icon = Icons.Filled.Bedtime, title = "Dreams Journal", status = "${dreams.size} recorded", onClick = onOpenDreams),
            ActivityCard(icon = Icons.Filled.Translate, title = "Vocabulary Journal", status = "${vocabulary.size} words saved", onClick = onOpenVocabulary),
            ActivityCard(icon = Icons.Filled.Flag, title = "Personal Goals", status = "$activeGoals active", onClick = onOpenGoals)
        )
        cards.chunked(2).forEach { rowCards ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowCards.forEach { card ->
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { ActivityCardUi(card) }
                }
                if (rowCards.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(18.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(20.dp))
        SectionLabel("TODAY’S WISDOM")
        Spacer(Modifier.height(12.dp))
        Surface(
            onClick = onOpenWisdom,
            color = colors.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("“${wisdom.text}”", color = Color.White.copy(alpha = 0.92f), fontSize = 16.sp, lineHeight = 24.sp, fontStyle = FontStyle.Italic)
                Spacer(Modifier.height(10.dp))
                Text("— ${wisdom.author}", color = colors.accent, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(32.dp))
        Text("A quiet moment, kept for you.", color = colors.faint, fontSize = 12.sp, fontStyle = FontStyle.Italic)
    }
}

private data class ActivityCard(
    val icon: ImageVector,
    val title: String,
    val status: String,
    val onClick: () -> Unit
)

@Composable
private fun ActivityCardUi(card: ActivityCard) {
    val colors = daylogColors()
    Surface(
        onClick = card.onClick,
        color = colors.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth().height(118.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Icon(card.icon, contentDescription = card.title, tint = colors.accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(12.dp))
            Text(card.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
            Spacer(Modifier.height(4.dp))
            Text(card.status, color = colors.muted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2)
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    val colors = daylogColors()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = colors.muted, fontSize = 14.sp)
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
