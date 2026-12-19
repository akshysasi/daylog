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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.data.wisdom.WisdomCatalog
import com.akshysasi.daylog.data.wisdom.WisdomEntry
import java.time.LocalDate

@Composable
fun WisdomScreen(viewModel: DaylogViewModel, onBack: () -> Unit) {
    val colors = daylogColors()
    val today = remember { LocalDate.now() }
    val bookmarks by viewModel.wisdomBookmarks().collectAsState(initial = emptyList())

    var offset by rememberSaveable { mutableStateOf(0) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var reflecting by remember { mutableStateOf(false) }
    var reflectionText by remember { mutableStateOf("") }

    val current = selectedId?.let { WisdomCatalog.byId(it) } ?: WisdomCatalog.forDate(today, offset)
    val bookmark = bookmarks.firstOrNull { it.wisdomId == current.id }
    val isFavourite = bookmark?.isFavourite == true

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Words of Wisdom", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(8.dp))
        Text(formatFullDate(today), color = colors.muted, fontSize = 14.sp)
        Spacer(Modifier.height(28.dp))

        SectionLabel(if (current.kind == WisdomCatalog.KIND_QUOTE) "TODAY’S WISDOM" else "A TEACHING TO SIT WITH")
        Spacer(Modifier.height(14.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Text("“${current.text}”", color = Color.White, fontSize = 22.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light, fontStyle = FontStyle.Italic)
            Spacer(Modifier.height(14.dp))
            Text("— ${current.author}", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Text(current.explanation, color = colors.muted, fontSize = 13.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { selectedId = null; offset++; reflecting = false }) {
                Text("Another wisdom", color = colors.muted)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        reflecting = !reflecting
                        reflectionText = bookmark?.reflectionText.orEmpty()
                    }
                ) { Text("Reflect", color = colors.accent) }
                IconButton(onClick = { viewModel.setWisdomFavourite(current.id, !isFavourite) }) {
                    Icon(
                        if (isFavourite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (isFavourite) "Remove from favourites" else "Save to favourites",
                        tint = if (isFavourite) colors.accent else colors.muted
                    )
                }
            }
        }

        if (reflecting) {
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = reflectionText,
                onValueChange = { reflectionText = it },
                modifier = Modifier.fillMaxWidth().height(110.dp),
                placeholder = { Text("What does this bring up for you?", color = colors.muted) },
                shape = RoundedCornerShape(16.dp),
                colors = daylogFieldColors()
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { reflecting = false }) { Text("Cancel", color = colors.muted) }
                PrimaryButton(
                    text = "Save reflection",
                    onClick = {
                        viewModel.saveWisdomReflection(current.id, reflectionText)
                        reflecting = false
                    }
                )
            }
        } else if (!bookmark?.reflectionText.isNullOrBlank()) {
            Spacer(Modifier.height(16.dp))
            Text("YOUR REFLECTION", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(8.dp))
            Text(bookmark!!.reflectionText!!, color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 22.sp)
        }

        Spacer(Modifier.height(28.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(20.dp))
        SectionLabel("FAVOURITES")
        Spacer(Modifier.height(12.dp))
        val favourites = bookmarks.filter { it.isFavourite }.mapNotNull { b -> WisdomCatalog.byId(b.wisdomId) }
        if (favourites.isEmpty()) {
            Text("Nothing saved yet — tap the star on any wisdom.", color = colors.muted, fontSize = 14.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                favourites.forEach { entry ->
                    WisdomListCard(entry, selected = entry.id == current.id) { selectedId = entry.id; reflecting = false }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionLabel("BROWSE ALL")
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WisdomCatalog.ALL.forEach { entry ->
                WisdomListCard(entry, selected = entry.id == current.id) { selectedId = entry.id; reflecting = false }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun WisdomListCard(entry: WisdomEntry, selected: Boolean, onClick: () -> Unit) {
    val colors = daylogColors()
    Surface(
        onClick = onClick,
        color = colors.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (selected) colors.accent.copy(alpha = 0.55f) else colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(entry.text, color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 21.sp, maxLines = 2)
            Spacer(Modifier.height(8.dp))
            Text("— ${entry.author}", color = colors.muted, fontSize = 12.sp)
        }
    }
}
