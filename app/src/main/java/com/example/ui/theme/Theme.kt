package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ZpwExtendedColors(
    val primaryBackground: Color = ObsidianBlack,
    val bottomBarBackground: Color = BottomBarBlack,
    val secondarySurface: Color = CharcoalSurface,
    val elevatedSurface: Color = ElevatedCharcoal,
    val hairlineBorder: Color = HairlineSlate,
    val emerald: Color = EmeraldPrimary,
    val emeraldGlow: Color = EmeraldVibrant,
    val gold: Color = AccentGold,
    val goldMuted: Color = AccentGoldMuted,
    val primaryText: Color = PureWhite,
    val secondaryText: Color = SecondaryGray,
    val mutedText: Color = MutedGray
)

val LocalZpwColors = staticCompositionLocalOf { ZpwExtendedColors() }

private val ZpwDarkExtendedColors = ZpwExtendedColors()

private val ZpwLightExtendedColors = ZpwExtendedColors(
    primaryBackground = Color(0xFFF6F8F7),
    bottomBarBackground = Color(0xFFFFFFFF),
    secondarySurface = Color(0xFFFFFFFF),
    elevatedSurface = Color(0xFFEAF0EC),
    hairlineBorder = Color(0xFFD0DCD5),
    emerald = Color(0xFF007A57),
    emeraldGlow = Color(0xFF009B70),
    gold = Color(0xFFB38600),
    goldMuted = Color(0xFFD1A419),
    primaryText = Color(0xFF0F1A16),
    secondaryText = Color(0xFF3E524A),
    mutedText = Color(0xFF667A71)
)

private val ZpwDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhite,
    primaryContainer = EmeraldDeep,
    onPrimaryContainer = PureWhite,
    secondary = AccentGold,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElevatedCharcoal,
    onSecondaryContainer = PureWhite,
    tertiary = EmeraldVibrant,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = PureWhite,
    surface = CharcoalSurface,
    onSurface = PureWhite,
    surfaceVariant = ElevatedCharcoal,
    onSurfaceVariant = SecondaryGray,
    outline = HairlineSlate,
    outlineVariant = HairlineSlate,
    error = SemanticError,
    onError = PureWhite
)

private val ZpwLightColorScheme = lightColorScheme(
    primary = Color(0xFF007A57),
    onPrimary = PureWhite,
    primaryContainer = Color(0xFFC2F0DF),
    onPrimaryContainer = Color(0xFF002116),
    secondary = Color(0xFFB38600),
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFFEAF0EC),
    onSecondaryContainer = Color(0xFF0F1A16),
    tertiary = Color(0xFF009B70),
    onTertiary = PureWhite,
    background = Color(0xFFF6F8F7),
    onBackground = Color(0xFF0F1A16),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1A16),
    surfaceVariant = Color(0xFFEAF0EC),
    onSurfaceVariant = Color(0xFF3E524A),
    outline = Color(0xFFD0DCD5),
    outlineVariant = Color(0xFFD0DCD5),
    error = SemanticError,
    onError = PureWhite
)

@Composable
fun ZindapakwatchTheme(
    themeMode: String = "dark",
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode.lowercase()) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val extendedColors = if (useDark) ZpwDarkExtendedColors else ZpwLightExtendedColors
    val colorScheme = if (useDark) ZpwDarkColorScheme else ZpwLightColorScheme
    CompositionLocalProvider(LocalZpwColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZpwTypography,
            shapes = ZpwShapes,
            content = content
        )
    }
}

object ZpwTheme {
    val colors: ZpwExtendedColors
        @Composable get() = LocalZpwColors.current
}
