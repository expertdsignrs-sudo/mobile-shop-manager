package com.mobileshop.manager.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Spacing scale in dp. */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
}

/** Corner radii: small 12, medium 18, large 26. */
object Radius {
    val small = RoundedCornerShape(12.dp)
    val medium = RoundedCornerShape(18.dp)
    val large = RoundedCornerShape(26.dp)
}

/** Glass values for the active theme. */
data class GlassStyle(
    val fill: Color,
    val fillStrong: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val shadow: Color,
    val backdropTop: Color,
    val backdropBottom: Color,
    val glowA: Color,
    val glowB: Color,
    val glowC: Color,
    val sheenTop: Color,
    val sheenBottom: Color,
    val dark: Boolean
)

val LightGlass = GlassStyle(
    fill = Color(0xFFFFFFFF).copy(alpha = 0.50f),
    fillStrong = Color(0xFFFFFFFF).copy(alpha = 0.86f),
    borderTop = Color.White.copy(alpha = 0.70f),
    borderBottom = Color.White.copy(alpha = 0.10f),
    shadow = Color(0xFF17243A).copy(alpha = 0.08f),
    backdropTop = Color(0xFFE6EEFF),
    backdropBottom = LightBackground,
    glowA = Color(0xFF7AA7FF).copy(alpha = 0.55f),
    glowB = Color(0xFFC9A6FF).copy(alpha = 0.40f),
    glowC = Color(0xFF7FE3D6).copy(alpha = 0.40f),
    sheenTop = Color.White.copy(alpha = 0.40f),
    sheenBottom = Color.White.copy(alpha = 0.05f),
    dark = false
)

val DarkGlass = GlassStyle(
    fill = Color(0xFF1B2739).copy(alpha = 0.45f),
    fillStrong = Color(0xFF1B2739).copy(alpha = 0.90f),
    borderTop = Color.White.copy(alpha = 0.22f),
    borderBottom = Color.White.copy(alpha = 0.04f),
    shadow = Color.Black.copy(alpha = 0.40f),
    backdropTop = Color(0xFF1A2B4D),
    backdropBottom = DarkBackground,
    glowA = Color(0xFF3D6BFF).copy(alpha = 0.50f),
    glowB = Color(0xFF8A4DFF).copy(alpha = 0.34f),
    glowC = Color(0xFF14B8A6).copy(alpha = 0.30f),
    sheenTop = Color.White.copy(alpha = 0.14f),
    sheenBottom = Color.White.copy(alpha = 0.02f),
    dark = true
)

val LocalGlass = staticCompositionLocalOf { DarkGlass }
val LocalStatusColors = staticCompositionLocalOf { DarkStatus }

/** Border for glass surfaces: a light edge on top fading to almost nothing at the bottom. */
@Composable
fun glassBorder(): BorderStroke {
    val g = LocalGlass.current
    return BorderStroke(1.dp, Brush.verticalGradient(listOf(g.borderTop, g.borderBottom)))
}

/** Container colours for a card on a glass surface. Screens call this instead of picking a colour. */
@Composable
fun glassCardColors(strong: Boolean = false): CardColors {
    val g = LocalGlass.current
    return CardDefaults.cardColors(
        containerColor = if (strong) g.fillStrong else g.fill,
        contentColor = MaterialTheme.colorScheme.onSurface
    )
}

val Success: Color @Composable get() = LocalStatusColors.current.success
val Warning: Color @Composable get() = LocalStatusColors.current.warning
val Danger: Color @Composable get() = LocalStatusColors.current.danger
val Info: Color @Composable get() = LocalStatusColors.current.info
