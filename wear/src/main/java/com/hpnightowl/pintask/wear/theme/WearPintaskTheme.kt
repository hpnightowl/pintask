package com.hpnightowl.pintask.wear.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

private val WearColorScheme = ColorScheme(
    primary = Color(0xFFCFBCFF),
    primaryDim = Color(0xFFB69DF8),
    primaryContainer = Color(0xFF4F378A),
    onPrimary = Color(0xFF381E72),
    onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = Color(0xFFCCC2DC),
    secondaryContainer = Color(0xFF4A4358),
    onSecondary = Color(0xFF332D41),
    onSecondaryContainer = Color(0xFFE8DEF9),
    background = Color.Black,
    onBackground = Color(0xFFE5E1E7),
    surfaceContainerLow = Color(0xFF141317),
    surfaceContainer = Color(0xFF1C1B1F),
    surfaceContainerHigh = Color(0xFF2B292D),
    onSurface = Color(0xFFE5E1E7),
    onSurfaceVariant = Color(0xFFCBC4D2),
    outline = Color(0xFF948E9C),
    outlineVariant = Color(0xFF494551),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun WearPintaskTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = WearColorScheme, content = content)
}
