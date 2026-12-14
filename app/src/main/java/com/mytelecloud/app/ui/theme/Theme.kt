package com.mytelecloud.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CloudBlue = Color(0xFF4388D8)
private val CloudBlueDark = Color(0xFF2456D6)
private val CloudLavender = Color(0xFFEDE4FA)
private val CloudBackground = Color(0xFFF7FAF8)

private val LightColors = lightColorScheme(
    primary = CloudBlue,
    onPrimary = Color.White,
    primaryContainer = CloudLavender,
    onPrimaryContainer = Color(0xFF30233F),
    secondary = Color(0xFF9362C8),
    background = CloudBackground,
    surface = Color.White,
    onSurface = Color(0xFF17231D),
    onSurfaceVariant = Color(0xFF64736B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB8F0),
    onPrimary = Color(0xFF142B50),
    primaryContainer = Color(0xFF30233F),
    onPrimaryContainer = Color(0xFFEDE4FA),
    secondary = Color(0xFFC5A8F0),
    background = Color(0xFF101714),
    surface = Color(0xFF18211C),
    onSurface = Color(0xFFE5EEE8),
    onSurfaceVariant = Color(0xFFB4C4BA)
)

@Composable
fun TeleSkyTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
