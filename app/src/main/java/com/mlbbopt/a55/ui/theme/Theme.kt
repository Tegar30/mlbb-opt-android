package com.mlbbopt.a55.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0D1117)
val SurfaceDark = Color(0xFF161B22)
val SurfaceVariantDark = Color(0xFF21262D)
val CyanAccent = Color(0xFF00E5FF)
val EmeraldGreen = Color(0xFF22C55E)
val AmberWarn = Color(0xFFF59E0B)
val CoralRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF0F6FC)
val TextMuted = Color(0xFF8B949E)

private val DarkScheme = darkColorScheme(
    primary = CyanAccent,
    onPrimary = BgDark,
    secondary = EmeraldGreen,
    onSecondary = BgDark,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextMuted,
    error = CoralRed,
    onError = TextPrimary
)

@Composable
fun MlbbOptTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
