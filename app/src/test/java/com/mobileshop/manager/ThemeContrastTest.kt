package com.mobileshop.manager

import androidx.compose.ui.graphics.Color
import com.mobileshop.manager.ui.theme.DarkAccent
import com.mobileshop.manager.ui.theme.DarkBackground
import com.mobileshop.manager.ui.theme.DarkStatus
import com.mobileshop.manager.ui.theme.DarkSurface
import com.mobileshop.manager.ui.theme.DarkText
import com.mobileshop.manager.ui.theme.DarkTextSecondary
import com.mobileshop.manager.ui.theme.LightAccent
import com.mobileshop.manager.ui.theme.LightBackground
import com.mobileshop.manager.ui.theme.LightStatus
import com.mobileshop.manager.ui.theme.LightSurface
import com.mobileshop.manager.ui.theme.LightText
import com.mobileshop.manager.ui.theme.LightTextSecondary
import com.mobileshop.manager.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The design brief asks for readable text in both themes: 4.5:1 for normal text. */
class ThemeContrastTest {
    private fun lin(c: Float): Double { val v = c.toDouble(); return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4) }
    private fun lum(c: Color): Double = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    private fun ratio(a: Color, b: Color): Double { val x = lum(a); val y = lum(b); return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05) }
    private fun atLeast(min: Double, a: Color, b: Color, what: String) {
        val r = ratio(a, b)
        assertTrue("$what has contrast ${"%.2f".format(r)}, needs $min", r >= min)
    }

    @Test fun lightTextIsReadable() {
        atLeast(4.5, LightText, LightBackground, "text on background")
        atLeast(4.5, LightText, LightSurface, "text on surface")
        atLeast(4.5, LightTextSecondary, LightBackground, "secondary text on background")
        atLeast(4.5, LightTextSecondary, LightSurface, "secondary text on surface")
        atLeast(4.5, LightAccent, LightSurface, "accent on surface")
        atLeast(4.5, LightAccent, LightBackground, "accent on background")
        atLeast(4.5, Color.White, LightAccent, "white on accent")
    }

    @Test fun darkTextIsReadable() {
        atLeast(4.5, DarkText, DarkBackground, "text on background")
        atLeast(4.5, DarkText, DarkSurface, "text on surface")
        atLeast(4.5, DarkTextSecondary, DarkBackground, "secondary text on background")
        atLeast(4.5, DarkTextSecondary, DarkSurface, "secondary text on surface")
        atLeast(4.5, DarkAccent, DarkSurface, "accent on surface")
        atLeast(4.5, DarkAccent, DarkBackground, "accent on background")
        atLeast(4.5, Color(0xFF0B1730), DarkAccent, "dark text on accent")
    }

    @Test fun statusColoursAreReadableOnBothThemes() {
        listOf(LightStatus.success, LightStatus.warning, LightStatus.danger, LightStatus.info).forEach {
            atLeast(4.5, it, LightSurface, "light status colour on surface")
            atLeast(4.5, it, LightBackground, "light status colour on background")
        }
        listOf(DarkStatus.success, DarkStatus.warning, DarkStatus.danger, DarkStatus.info).forEach {
            atLeast(4.5, it, DarkSurface, "dark status colour on surface")
            atLeast(4.5, it, DarkBackground, "dark status colour on background")
        }
    }

    @Test fun themeModesAreTheThreeChoices() {
        assertEquals(listOf("System", "Light", "Dark"), ThemeMode.entries.map { it.name })
    }
}
