package com.mobileshop.manager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ShopColors = darkColorScheme(
    primary = Gold,
    onPrimary = Navy950,
    primaryContainer = Navy600,
    onPrimaryContainer = GoldLight,
    secondary = GoldLight,
    onSecondary = Navy950,
    secondaryContainer = Navy700,
    onSecondaryContainer = GoldLight,
    tertiary = Info,
    background = Navy900,
    onBackground = TextPrimary,
    surface = Navy800,
    onSurface = TextPrimary,
    surfaceVariant = Navy700,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Navy950,
    surfaceContainerLow = Navy900,
    surfaceContainer = Navy800,
    surfaceContainerHigh = Navy700,
    surfaceContainerHighest = Navy600,
    outline = OutlineNavy,
    outlineVariant = Navy600,
    error = Danger,
    onError = Navy950
)

/** The app is always dark navy and gold, regardless of the phone's theme setting. */
@Composable
fun ShopTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ShopColors, typography = AppTypography, content = content)
}
