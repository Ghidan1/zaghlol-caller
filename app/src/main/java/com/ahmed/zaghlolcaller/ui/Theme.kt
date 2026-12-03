package com.ahmed.zaghlolcaller.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Zaghlol dark theme — same slate/teal identity as Zaghlol Remote v2.0.4:
 * deep slate-navy background, teal accent for primary actions only,
 * soft red only as error *text*, never as fills.
 */
val TealAccent = Color(0xFF14B8A6)
val TealDarkText = Color(0xFF042F2E)
val CardSurface = Color(0xFF1A2233)
val DpadSurface = Color(0xFF232E45)
val ButtonBorder = Color(0xFF2C3A52)
val SafeGreen = Color(0xFF22C55E)
val SpamRed = Color(0xFFF87171)
val MutedText = Color(0xFF94A3B8)

private val DarkColors = darkColorScheme(
    primary = TealAccent,
    onPrimary = TealDarkText,
    primaryContainer = Color(0xFF0F766E),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = MutedText,
    onSecondary = Color(0xFF0F172A),
    background = Color(0xFF0F1420),
    onBackground = Color(0xFFF1F5F9),
    surface = CardSurface,
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = DpadSurface,
    onSurfaceVariant = MutedText,
    outline = ButtonBorder,
    error = SpamRed,
    onError = Color(0xFF450A0A),
)

@Composable
fun ZaghlolCallerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
