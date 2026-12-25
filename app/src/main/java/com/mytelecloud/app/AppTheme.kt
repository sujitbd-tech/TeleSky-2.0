package com.mytelecloud.app

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

/**
 * Persists and exposes the user's chosen App Style (Classic / Glass / Neumorphic / Vibrant)
 * and Accent Color, so the whole app can react to them without a restart.
 *
 * [accentState] / [styleState] are the live, observable values other composables (and the
 * [CloudGreen] / [BackupBlue] brand-color properties) read from. [init] must be called once
 * per process (MainActivity does this on every composition) to seed them from SharedPreferences;
 * after that, [setAccent] / [setStyle] keep the saved value and the live state in sync.
 */
object AppTheme {
    private const val PREFS = "my_tele_cloud_preferences"
    private const val KEY_STYLE = "app_theme_style"
    private const val KEY_ACCENT = "app_theme_accent"

    const val DEFAULT_ACCENT = "#4388D8"
    const val DEFAULT_STYLE = "classic"

    val accents = listOf("#4388D8", "#C5DE78", "#9362C8", "#FF6EC7", "#16C7C5", "#FFA51F", "#E55353")
    val styles = listOf("classic", "glass", "neumorphic", "vibrant")

    val accentState = mutableStateOf(parseHex(DEFAULT_ACCENT))
    val styleState = mutableStateOf(DEFAULT_STYLE)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        accentState.value = parseHex(accentHex(context))
        styleState.value = style(context)
    }

    fun accentHex(context: Context): String =
        prefs(context).getString(KEY_ACCENT, DEFAULT_ACCENT) ?: DEFAULT_ACCENT

    fun style(context: Context): String =
        prefs(context).getString(KEY_STYLE, DEFAULT_STYLE) ?: DEFAULT_STYLE

    fun setAccent(context: Context, hex: String) {
        prefs(context).edit().putString(KEY_ACCENT, hex).apply()
        accentState.value = parseHex(hex)
    }

    fun setStyle(context: Context, style: String) {
        prefs(context).edit().putString(KEY_STYLE, style).apply()
        styleState.value = style
    }

    fun parseHex(hex: String): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF4388D8)
    }

    /** Lightens (positive percent) or darkens (negative) a color by blending toward white/black. */
    fun shade(color: Color, percent: Float): Color {
        val r = (color.red * 255).toInt()
        val g = (color.green * 255).toInt()
        val b = (color.blue * 255).toInt()
        fun blend(c: Int) = (c + ((if (percent > 0) 255 - c else c) * percent)).toInt().coerceIn(0, 255)
        return Color(blend(r), blend(g), blend(b))
    }

    fun isLight(color: Color): Boolean {
        val r = color.red * 255
        val g = color.green * 255
        val b = color.blue * 255
        return (0.299f * r + 0.587f * g + 0.114f * b) > 170f
    }
}
