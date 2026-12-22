package com.mobileshop.manager.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Remembers the chosen theme in a small preferences file. It holds no shop data. */
class ThemePrefs(context: Context) {
    private val prefs = context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)

    var mode: ThemeMode by mutableStateOf(read())
        private set

    /** Larger text for the shop counter: scales every font by 20 percent. */
    var largeText: Boolean by mutableStateOf(prefs.getBoolean(KEY_LARGE, false))
        private set

    fun enableLargeText(on: Boolean) {
        largeText = on
        prefs.edit().putBoolean(KEY_LARGE, on).apply()
    }

    fun set(value: ThemeMode) {
        mode = value
        prefs.edit().putString(KEY, value.name).apply()
    }

    private fun read(): ThemeMode =
        ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY, null) } ?: ThemeMode.System

    private companion object {
        const val KEY = "theme_mode"
        const val KEY_LARGE = "large_text"
    }
}

/** Provided once at the top of the app so Settings can read and change the theme without extra parameters. */
val LocalThemePrefs = androidx.compose.runtime.staticCompositionLocalOf<ThemePrefs?> { null }
