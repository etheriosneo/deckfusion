package com.deckfusion.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

enum class ThemePreset {
    STEAMOS_DARK,
    CYBERPUNK_NEON,
    SLEEK_MINIMALIST,
    RETRO_CONSOLE
}

@Immutable
data class DeckColors(
    val background: Color,
    val surface: Color,
    val primary: Color,
    val accent: Color,
    val cardBackground: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val backgroundGradient: List<Color>,
    val accentGradient: List<Color>
)

val SteamOSColors = DeckColors(
    background = Color(0xFF101216),
    surface = Color(0xFF1b2838),
    primary = Color(0xFF1a9fff),
    accent = Color(0xFF2a475e),
    cardBackground = Color(0xFF172030),
    textPrimary = Color(0xFFc7d5e0),
    textSecondary = Color(0xFF66c0f4),
    backgroundGradient = listOf(Color(0xFF0F141C), Color(0xFF1A2230)),
    accentGradient = listOf(Color(0xFF1a9fff), Color(0xFF007acc))
)

val CyberpunkColors = DeckColors(
    background = Color(0xFF030303),
    surface = Color(0xFF14001a),
    primary = Color(0xFFff0055),
    accent = Color(0xFF00f0ff),
    cardBackground = Color(0xFF1e0029),
    textPrimary = Color(0xFFf0f0f0),
    textSecondary = Color(0xFFffea00),
    backgroundGradient = listOf(Color(0xFF08000C), Color(0xFF1C0028)),
    accentGradient = listOf(Color(0xFFff0055), Color(0xFF00f0ff))
)

val MinimalistColors = DeckColors(
    background = Color(0xFF121212),
    surface = Color(0xFF1e1e1e),
    primary = Color(0xFFffffff),
    accent = Color(0xFF757575),
    cardBackground = Color(0xFF252525),
    textPrimary = Color(0xFFe0e0e0),
    textSecondary = Color(0xFF9e9e9e),
    backgroundGradient = listOf(Color(0xFF121212), Color(0xFF1F1F1F)),
    accentGradient = listOf(Color(0xFF757575), Color(0xFFe0e0e0))
)

val RetroColors = DeckColors(
    background = Color(0xFF8b8b8b),
    surface = Color(0xFFc0c0c0),
    primary = Color(0xFF000080),
    accent = Color(0xFF808080),
    cardBackground = Color(0xFFd4d0c8),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xFF555555),
    backgroundGradient = listOf(Color(0xFF6c6c6c), Color(0xFF8f8f8f)),
    accentGradient = listOf(Color(0xFF000080), Color(0xFF808080))
)

val LocalDeckColors = staticCompositionLocalOf { SteamOSColors }

@Composable
fun DeckFusionTheme(
    themePreset: ThemePreset = ThemePreset.STEAMOS_DARK,
    content: @Composable () -> Unit
) {
    val deckColors = when (themePreset) {
        ThemePreset.STEAMOS_DARK -> SteamOSColors
        ThemePreset.CYBERPUNK_NEON -> CyberpunkColors
        ThemePreset.SLEEK_MINIMALIST -> MinimalistColors
        ThemePreset.RETRO_CONSOLE -> RetroColors
    }

    val colorScheme = darkColorScheme(
        background = deckColors.background,
        surface = deckColors.surface,
        primary = deckColors.primary,
        secondary = deckColors.accent
    )

    CompositionLocalProvider(LocalDeckColors provides deckColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
