package com.akshysasi.daylog.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

internal val Ink = Color(0xFF0B0B0C)
internal val Panel = Color(0xFF171719)
internal val Hairline = Color(0xFF2B2B30)
internal val Silver = Color(0xFFC7C7CC)
internal val Muted = Color(0xFF8E8E94)
internal val Faint = Color(0xFF66666B)
internal val Danger = Color(0xFFD99A9A)

@Composable
fun DaylogTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Panel,
            primary = Silver,
            onPrimary = Ink,
            onBackground = Color.White,
            onSurface = Color.White,
            onSurfaceVariant = Muted,
            outline = Hairline
        )
    ) {
        Surface(color = Ink, modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Composable
internal fun daylogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Ink,
    unfocusedContainerColor = Ink,
    focusedBorderColor = Silver,
    unfocusedBorderColor = Hairline,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = Silver
)
