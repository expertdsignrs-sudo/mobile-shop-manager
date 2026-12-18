package com.mobileshop.manager.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.ui.theme.LocalGlass
import com.mobileshop.manager.ui.theme.Radius
import com.mobileshop.manager.ui.theme.glassBorder

/**
 * What every screen sits on: a vertical tint plus a few large, soft colour glows. Glass is translucent,
 * so these glows are what you see through cards and bars; without them glass just looks like a flat box.
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val g = LocalGlass.current
    Box(
        modifier
            .background(Brush.verticalGradient(listOf(g.backdropTop, g.backdropBottom, g.backdropBottom)))
            .drawBehind {
                val w = size.width
                val h = size.height
                fun glow(color: Color, cx: Float, cy: Float, r: Float) =
                    drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center = Offset(cx, cy), radius = r), radius = r, center = Offset(cx, cy))
                glow(g.glowA, w * 0.95f, h * 0.10f, w * 0.85f)
                glow(g.glowB, w * 0.05f, h * 0.42f, w * 0.80f)
                glow(g.glowC, w * 0.80f, h * 0.78f, w * 0.90f)
            }
    ) { content() }
}

/**
 * Records everything drawn by the screen content so floating glass (the bottom bar) can draw a blurred
 * copy of what is behind it. Works from Android 12; older phones get the plain translucent glass.
 */
class BackdropState {
    val layer: GraphicsLayer
    var origin: Offset by mutableStateOf(Offset.Zero)
    constructor(layer: GraphicsLayer) { this.layer = layer }
}

@Composable
fun rememberBackdropState(): BackdropState = BackdropState(rememberGraphicsLayer())

/** Marks the content that glass surfaces should blur. */
fun Modifier.backdropSource(state: BackdropState): Modifier =
    this
        .onGloballyPositioned { state.origin = it.positionInWindow() }
        .drawWithContent {
            state.layer.record { this@drawWithContent.drawContent() }
            drawLayer(state.layer)
        }

private val blurSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** A translucent panel with a bright top edge, an inner sheen and a soft shadow. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = Radius.large,
    strong: Boolean = false,
    elevated: Boolean = false,
    backdrop: BackdropState? = null,
    content: @Composable () -> Unit
) {
    val g = LocalGlass.current
    var pos by remember { mutableStateOf(Offset.Zero) }
    val base = if (elevated) modifier.shadow(16.dp, shape, ambientColor = g.shadow, spotColor = g.shadow) else modifier
    Box(
        base
            .clip(shape)
            .onGloballyPositioned { pos = it.positionInWindow() }
    ) {
        if (backdrop != null) {
            Box(
                Modifier
                    .matchParentSize()
                    .then(if (blurSupported) Modifier.graphicsLayer { renderEffect = BlurEffect(36f, 36f, TileMode.Clamp) } else Modifier)
                    .drawBehind {
                        translate(left = backdrop.origin.x - pos.x, top = backdrop.origin.y - pos.y) { drawLayer(backdrop.layer) }
                    }
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .background(if (strong && backdrop == null) g.fillStrong else g.fill)
                .background(Brush.verticalGradient(listOf(g.sheenTop, Color.Transparent, g.sheenBottom)))
                .border(glassBorder(), shape)
        )
        content()
    }
}

/** One option of a bottom bar. */
data class GlassNavItem(val route: String, val label: String, val icon: ImageVector)

/** Floating navigation bar: a rounded glass pill that hovers above the content. */
@Composable
fun GlassBottomBar(items: List<GlassNavItem>, selectedRoute: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier, backdrop: BackdropState? = null) {
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), strong = true, elevated = true, backdrop = backdrop) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = item.route == selectedRoute
                    val scheme = MaterialTheme.colorScheme
                    val bg by animateColorAsState(if (selected) scheme.primary.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent, tween(200), label = "navBg")
                    val fg by animateColorAsState(if (selected) scheme.primary else scheme.onSurfaceVariant, tween(200), label = "navFg")
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(bg)
                            .clickable(role = Role.Tab) { onSelect(item.route) }
                            .semantics { this.selected = selected; contentDescription = item.label }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(item.icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
                        Text(item.label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Two to four mutually exclusive choices, shown as a glass track with a sliding highlight. */
@Composable
fun <T> GlassSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    GlassPanel(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { (value, label) ->
                val on = value == selected
                val bg by animateColorAsState(if (on) scheme.primary else androidx.compose.ui.graphics.Color.Transparent, tween(150), label = "segBg")
                val fg by animateColorAsState(if (on) scheme.onPrimary else scheme.onSurface, tween(150), label = "segFg")
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .clickable(role = Role.RadioButton) { onSelect(value) }
                        .semantics { this.selected = on },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
                }
            }
        }
    }
}

/** Space the floating bar covers at the bottom of a top-level screen. Lists add it so the last row can scroll clear of the bar. */
val LocalBarClearance = androidx.compose.runtime.compositionLocalOf { 0.dp }

/** A tappable glass tile with an icon and a short label, used for shortcuts on the dashboard. */
@Composable
fun GlassAction(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    GlassPanel(modifier, shape = Radius.medium) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(26.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurface, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}
