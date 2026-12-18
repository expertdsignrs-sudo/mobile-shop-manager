package com.mobileshop.manager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val LightScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = Color.White,
    primaryContainer = LightAccentContainer,
    onPrimaryContainer = Color(0xFF0B2A6B),
    secondary = LightTextSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightText,
    tertiary = Color(0xFF1D4ED8),
    background = LightBackground,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = Color(0xFFF1F4F9),
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFE2E8F2),
    outline = LightOutline,
    outlineVariant = Color(0xFFDDE4EF),
    error = LightStatus.danger,
    onError = Color.White
)

private val DarkScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = Color(0xFF0B1730),
    primaryContainer = DarkAccentContainer,
    onPrimaryContainer = Color(0xFFDCE7FF),
    secondary = DarkTextSecondary,
    onSecondary = Color(0xFF0B1730),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkText,
    tertiary = DarkStatus.info,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = Color(0xFF0B111D),
    surfaceContainerLow = DarkBackground,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF2C3C55),
    outline = DarkOutline,
    outlineVariant = Color(0xFF2C3C55),
    error = DarkStatus.danger,
    onError = Color(0xFF0B1730)
)

private val GlassShapes = Shapes(
    extraSmall = Radius.small,
    small = Radius.small,
    medium = Radius.medium,
    large = Radius.large,
    extraLarge = Radius.large
)

/** Which theme the user chose in Settings. */
enum class ThemeMode { System, Light, Dark }

/** True when the dark palette applies for the chosen mode. Read once at the top, not inside screens. */
@Composable
fun isDarkFor(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

@Composable
fun ShopTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalGlass provides (if (darkTheme) DarkGlass else LightGlass),
        LocalStatusColors provides (if (darkTheme) DarkStatus else LightStatus)
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = AppTypography,
            shapes = GlassShapes,
            content = content
        )
    }
}
