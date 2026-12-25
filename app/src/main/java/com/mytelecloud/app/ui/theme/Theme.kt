package com.mytelecloud.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.mytelecloud.app.AppTheme

private val CloudBlue = Color(0xFF4388D8)
private val CloudLavender = Color(0xFFEDE4FA)
private val CloudBackground = Color(0xFFF7FAF8)

private fun onColorFor(accent: Color): Color = if (AppTheme.isLight(accent)) Color(0xFF14160E) else Color.White

/** Classic style: the app's original light/dark palette, recolored with the chosen accent. */
private fun classicColors(darkTheme: Boolean, accent: Color): ColorScheme = if (darkTheme) {
    darkColorScheme(
        primary = AppTheme.shade(accent, 0.25f),
        onPrimary = Color(0xFF142B50),
        primaryContainer = Color(0xFF30233F),
        onPrimaryContainer = Color(0xFFEDE4FA),
        secondary = Color(0xFFC5A8F0),
        background = Color(0xFF101714),
        surface = Color(0xFF18211C),
        onSurface = Color(0xFFE5EEE8),
        onSurfaceVariant = Color(0xFFB4C4BA)
    )
} else {
    lightColorScheme(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = CloudLavender,
        onPrimaryContainer = Color(0xFF30233F),
        secondary = Color(0xFF9362C8),
        background = CloudBackground,
        surface = Color.White,
        onSurface = Color(0xFF17231D),
        onSurfaceVariant = Color(0xFF64736B)
    )
}

/** Glass style: near-black background with soft, translucent accent-tinted surfaces. */
private fun glassColors(accent: Color): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = onColorFor(accent),
    primaryContainer = accent.copy(alpha = 0.22f),
    onPrimaryContainer = Color.White,
    secondary = accent,
    background = Color(0xFF0A0B07),
    surface = accent.copy(alpha = 0.08f),
    onSurface = Color(0xFFEEF1E2),
    onSurfaceVariant = Color(0xFFB9C2A4)
)

/** Neumorphic style: a soft, flat light-gray canvas; cards rely on shadow, not color, for depth. */
private fun neumorphicColors(accent: Color): ColorScheme = lightColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.18f),
    onPrimaryContainer = Color(0xFF30233F),
    secondary = accent,
    background = Color(0xFFE6EAF0),
    surface = Color(0xFFE6EAF0),
    onSurface = Color(0xFF3A4150),
    onSurfaceVariant = Color(0xFF7A8294)
)

/** Vibrant style: a bold gradient-feel background with translucent, frosted cards. */
private fun vibrantColors(accent: Color): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = onColorFor(accent),
    primaryContainer = Color.White.copy(alpha = 0.22f),
    onPrimaryContainer = Color.White,
    secondary = accent,
    background = AppTheme.shade(accent, -0.3f),
    surface = Color.White.copy(alpha = 0.14f),
    onSurface = Color.White,
    onSurfaceVariant = Color.White.copy(alpha = 0.85f)
)

@Composable
fun TeleSkyTheme(
    darkTheme: Boolean = false,
    style: String = AppTheme.DEFAULT_STYLE,
    accent: Color = CloudBlue,
    content: @Composable () -> Unit
) {
    val colorScheme = when (style) {
        "glass" -> glassColors(accent)
        "neumorphic" -> neumorphicColors(accent)
        "vibrant" -> vibrantColors(accent)
        else -> classicColors(darkTheme, accent)
    }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
