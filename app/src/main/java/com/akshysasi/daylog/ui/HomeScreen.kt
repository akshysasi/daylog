package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.Routine
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: DaylogViewModel,
    onOpenSettings: () -> Unit = {},
    onOpenGuided: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val colors = daylogColors()
    val todayDate = remember { LocalDate.now() }
    val today = todayDate.toString()
    val journal by viewModel.journalFor(today).collectAsState(initial = null)
    var entry by rememberSaveable(today) { mutableStateOf("") }
    var selectedMoodName by rememberSaveable(today) { mutableStateOf<String?>(null) }
    var emotionalScoreValue by rememberSaveable(today) { mutableStateOf(0) }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(journal) {
        journal?.let {
            if (it.text != entry) entry = it.text
            if (it.mood != selectedMoodName) selectedMoodName = it.mood
            val storedScore = it.emotionalScore ?: 0
            if (storedScore != emotionalScoreValue) emotionalScoreValue = storedScore
        }
    }
    val date = LocalDate.parse(today).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    val greeting = when (LocalTime.now().hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
                    }
                }
                Text("DAYLOG", color = colors.accent, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = colors.muted)
            }
        }
        Spacer(Modifier.height(40.dp))
        Text(date, color = colors.muted, fontSize = 14.sp, letterSpacing = 0.4.sp)
        Spacer(Modifier.height(10.dp))
        Text("$greeting.", color = Color.White, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(10.dp))
        Text("Make a little room for yourself.", color = colors.muted, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(36.dp))
        SectionLabel("JOURNAL")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = entry,
            onValueChange = { entry = it; saved = false },
            modifier = Modifier.fillMaxWidth().height(176.dp),
            placeholder = { Text("What is on your mind today?", color = Color(0xFF77777D)) },
            shape = RoundedCornerShape(18.dp),
            colors = daylogFieldColors()
        )
        Spacer(Modifier.height(14.dp))
        Text("MOOD · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        MoodPicker(selected = Mood.fromName(selectedMoodName), onSelected = { selectedMoodName = it?.name; saved = false })
        Spacer(Modifier.height(14.dp))
        Text("EMOTIONAL SCORE · OPTIONAL", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        ScorePicker(
            selected = emotionalScoreValue.takeIf { it > 0 },
            onSelected = { emotionalScoreValue = it ?: 0; saved = false }
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (saved) Text("Saved", color = colors.accent, fontSize = 13.sp, modifier = Modifier.padding(end = 14.dp))
            PrimaryButton(
                text = "Save entry",
                onClick = {
                    viewModel.saveJournal(
                        today, entry, Mood.fromName(selectedMoodName),
                        emotionalScore = emotionalScoreValue.takeIf { it > 0 }
                    ) { saved = true }
                }
            )
        }
        Spacer(Modifier.height(18.dp))
        HomeEntryRow(title = "Guided reflection", subtitle = "Answer a thoughtful prompt", onClick = onOpenGuided)
        Spacer(Modifier.height(8.dp))
        HomeEntryRow(title = "Goals", subtitle = "Track what matters to you", onClick = onOpenGoals)
        Spacer(Modifier.height(36.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(24.dp))
        RoutinesSection(viewModel)
        Spacer(Modifier.height(32.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(16.dp))
        Text(
            "A quiet moment, kept for you.",
            color = colors.faint, fontSize = 12.sp, fontStyle = FontStyle.Italic,
            modifier = Modifier.padding(bottom = 16.dp)
        )
    }

}

@Composable
private fun HomeEntryRow(title: String, subtitle: String, onClick: () -> Unit) {
    val colors = daylogColors()
    Surface(
        onClick = onClick,
        color = colors.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = colors.muted, fontSize = 12.sp)
            }
            Text("›", color = colors.muted, fontSize = 20.sp)
        }
    }
}
