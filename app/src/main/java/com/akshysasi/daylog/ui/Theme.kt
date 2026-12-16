package com.akshysasi.daylog.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

data class DaylogColors(
    val background: Color,
    val surface: Color,
    val border: Color,
    val accent: Color,
    val onAccent: Color,
    val muted: Color,
    val faint: Color,
    val danger: Color = Color(0xFFD99A9A)
)

private val NoirColors = DaylogColors(
    background = Color(0xFF0B0B0C),
    surface = Color(0xFF171719),
    border = Color(0xFF2B2B30),
    accent = Color(0xFFC7C7CC),
    onAccent = Color(0xFF0B0B0C),
    muted = Color(0xFF8E8E94),
    faint = Color(0xFF66666B)
)

private val MidnightBlueColors = DaylogColors(
    background = Color(0xFF0A0D14),
    surface = Color(0xFF141A26),
    border = Color(0xFF26314A),
    accent = Color(0xFF9DB8E8),
    onAccent = Color(0xFF0A0D14),
    muted = Color(0xFF8B98B4),
    faint = Color(0xFF5F6E8C)
)

private val ForestColors = DaylogColors(
    background = Color(0xFF0B100C),
    surface = Color(0xFF151D16),
    border = Color(0xFF2A3A2C),
    accent = Color(0xFFAAC7A2),
    onAccent = Color(0xFF0B100C),
    muted = Color(0xFF93A892),
    faint = Color(0xFF647661)
)

private val WarmColors = DaylogColors(
    background = Color(0xFF100D0B),
    surface = Color(0xFF1C1815),
    border = Color(0xFF3A3129),
    accent = Color(0xFFD8C3A5),
    onAccent = Color(0xFF100D0B),
    muted = Color(0xFFA99E8E),
    faint = Color(0xFF776D5F)
)

fun colorsFor(choice: DaylogThemeChoice): DaylogColors = when (choice) {
    DaylogThemeChoice.NOIR -> NoirColors
    DaylogThemeChoice.MIDNIGHT_BLUE -> MidnightBlueColors
    DaylogThemeChoice.FOREST -> ForestColors
    DaylogThemeChoice.WARM -> WarmColors
}

val LocalDaylogColors = staticCompositionLocalOf { NoirColors }

@Composable
fun daylogColors(): DaylogColors = LocalDaylogColors.current

@Composable
fun DaylogTheme(choice: DaylogThemeChoice = DaylogThemeChoice.NOIR, content: @Composable () -> Unit) {
    val colors = colorsFor(choice)
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = colors.background,
            surface = colors.surface,
            primary = colors.accent,
            onPrimary = colors.onAccent,
            onBackground = Color.White,
            onSurface = Color.White,
            onSurfaceVariant = colors.muted,
            outline = colors.border
        )
    ) {
        Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
            androidx.compose.runtime.CompositionLocalProvider(LocalDaylogColors provides colors, content = content)
        }
    }
}

@Composable
internal fun daylogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = daylogColors().background,
    unfocusedContainerColor = daylogColors().background,
    focusedBorderColor = daylogColors().accent,
    unfocusedBorderColor = daylogColors().border,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = daylogColors().accent
)
