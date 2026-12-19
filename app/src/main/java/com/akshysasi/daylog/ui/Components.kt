package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.akshysasi.daylog.data.Mood
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** Small silver section eyebrow label used across screens. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val colors = daylogColors()
    Text(
        text = text,
        color = colors.accent,
        fontSize = 11.sp,
        letterSpacing = 2.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}

/** Primary silver-on-ink button used for the main action of a screen. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = daylogColors()
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.background,
            disabledContainerColor = colors.surface,
            disabledContentColor = colors.muted
        )
    ) { Text(text) }
}

/** Charcoal card with a subtle hairline border, shared by history and statistics. */
@Composable
fun NoirCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = daylogColors()
    val shape = RoundedCornerShape(16.dp)
    if (onClick != null) {
        Surface(onClick = onClick, color = colors.surface, shape = shape, border = BorderStroke(1.dp, colors.border), modifier = modifier) {
            Column(Modifier.padding(16.dp), content = content)
        }
    } else {
        Surface(color = colors.surface, shape = shape, border = BorderStroke(1.dp, colors.border), modifier = modifier) {
            Column(Modifier.padding(16.dp), content = content)
        }
    }
}

/** Minimal centered empty state with an optional primary action. */
@Composable
fun EmptyState(title: String, subtitle: String, actionText: String? = null, onAction: (() -> Unit)? = null) {
    val colors = daylogColors()
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp)) {
        Text(title, color = Color.White, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(10.dp))
        Text(subtitle, color = colors.muted, fontSize = 15.sp, lineHeight = 22.sp)
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(24.dp))
            PrimaryButton(text = actionText, onClick = onAction, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Five optional mood pills; tapping the selected mood clears it. */
@Composable
fun MoodPicker(selected: Mood?, onSelected: (Mood?) -> Unit) {
    val colors = daylogColors()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Mood.entries.forEach { mood ->
            val isSelected = mood == selected
            Surface(
                onClick = { onSelected(if (isSelected) null else mood) },
                color = if (isSelected) colors.accent else colors.surface,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                modifier = Modifier.weight(1f).height(38.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        mood.label,
                        color = if (isSelected) colors.onAccent else colors.muted,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** 1–10 emotional score picker; tapping the selected value clears it (scores are optional). */
@Composable
fun ScorePicker(selected: Int?, onSelected: (Int?) -> Unit) {
    val colors = daylogColors()
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (1..10).forEach { value ->
                val isSelected = selected == value
                Surface(
                    onClick = { onSelected(if (isSelected) null else value) },
                    color = if (isSelected) colors.accent else colors.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            value.toString(),
                            color = if (isSelected) colors.onAccent else colors.muted,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            selected?.let { scoreLabel(it) } ?: "1–2 Very low · 3–4 Low · 5–6 Neutral · 7–8 Good · 9–10 Excellent",
            color = colors.faint, fontSize = 11.sp
        )
    }
}

fun scoreLabel(score: Int): String = when (score) {
    in 1..2 -> "Very low"
    in 3..4 -> "Low"
    in 5..6 -> "Neutral"
    in 7..8 -> "Good"
    else -> "Excellent"
}

/** Small "dot + label" mood marker for history cards and the detail screen. */
@Composable
fun MoodMarker(moodName: String?) {
    val colors = daylogColors()
    val mood = Mood.fromName(moodName) ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).background(colors.accent, CircleShape))
        Text(mood.label, color = colors.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Monday of the Monday-Sunday week containing [date]. */
fun mondayOfWeek(date: LocalDate): LocalDate =
    date.minusDays((date.dayOfWeek.value - 1).toLong())

fun parseJournalDate(iso: String): LocalDate? = try {
    LocalDate.parse(iso)
} catch (e: DateTimeParseException) {
    null
}

/** e.g. Wednesday, 16 December 2026 */
fun formatFullDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault()))

/** e.g. DECEMBER 16, 2026 (falls back to the raw value if unparsable). */
fun formatJournalHeading(iso: String): String {
    val date = parseJournalDate(iso) ?: return iso
    return date.format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault())).uppercase(Locale.getDefault())
}
