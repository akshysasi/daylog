package com.akshysasi.daylog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    Text(
        text = text,
        color = Silver,
        fontSize = 11.sp,
        letterSpacing = 2.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}

/** Primary silver-on-ink button used for the main action of a screen. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Silver,
            contentColor = Ink,
            disabledContainerColor = Panel,
            disabledContentColor = Muted
        )
    ) { Text(text) }
}

/** Charcoal card with a subtle hairline border, shared by history and statistics. */
@Composable
fun NoirCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    if (onClick != null) {
        Surface(onClick = onClick, color = Panel, shape = shape, border = BorderStroke(1.dp, Hairline), modifier = modifier) {
            Column(Modifier.padding(16.dp), content = content)
        }
    } else {
        Surface(color = Panel, shape = shape, border = BorderStroke(1.dp, Hairline), modifier = modifier) {
            Column(Modifier.padding(16.dp), content = content)
        }
    }
}

/** Minimal centered empty state with an optional primary action. */
@Composable
fun EmptyState(title: String, subtitle: String, actionText: String? = null, onAction: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp)) {
        Text(title, color = Color.White, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(10.dp))
        Text(subtitle, color = Muted, fontSize = 15.sp, lineHeight = 22.sp)
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(24.dp))
            PrimaryButton(text = actionText, onClick = onAction, modifier = Modifier.fillMaxWidth())
        }
    }
}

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
