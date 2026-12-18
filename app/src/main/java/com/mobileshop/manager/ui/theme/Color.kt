package com.mobileshop.manager.ui.theme

import androidx.compose.ui.graphics.Color

/** Original brand colours. Kept as named tokens for logos, invoices and the website; screens use the theme. */
val BrandNavy = Color(0xFF0A1428)
val BrandGold = Color(0xFFD4AF37)

/** Light palette. */
val LightBackground = Color(0xFFF4F6FA)
val LightSurface = Color(0xFFFFFFFF)
val LightText = Color(0xFF17243A)
val LightTextSecondary = Color(0xFF5B687D)
val LightAccent = Color(0xFF2563EB)
val LightAccentContainer = Color(0xFFDCE7FF)
val LightOutline = Color(0xFFC9D2E0)
val LightSurfaceVariant = Color(0xFFEAEFF7)

/** Dark palette. */
val DarkBackground = Color(0xFF101725)
val DarkSurface = Color(0xFF1B2739)
val DarkText = Color(0xFFF5F7FB)
val DarkTextSecondary = Color(0xFFA6B3C6)
val DarkAccent = Color(0xFF78A7FF)
val DarkAccentContainer = Color(0xFF24407A)
val DarkOutline = Color(0xFF3A4A63)
val DarkSurfaceVariant = Color(0xFF243247)

/** Status colours, picked per theme so each reaches 4.5:1 on the surface it sits on. */
data class StatusColors(val success: Color, val warning: Color, val danger: Color, val info: Color)

val LightStatus = StatusColors(
    success = Color(0xFF16794C), warning = Color(0xFF8A5A00), danger = Color(0xFFB3261E), info = Color(0xFF1D4ED8)
)
val DarkStatus = StatusColors(
    success = Color(0xFF5BD6A0), warning = Color(0xFFFFC857), danger = Color(0xFFFF8A80), info = Color(0xFF8FB8FF)
)
