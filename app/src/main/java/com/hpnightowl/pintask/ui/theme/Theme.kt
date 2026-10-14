package com.hpnightowl.pintask.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val HarmonicDarkScheme = darkColorScheme(
    primary = HUPrimary,
    onPrimary = HUOnPrimary,
    primaryContainer = HUPrimaryContainer,
    onPrimaryContainer = HUOnPrimaryContainer,
    secondary = HUSecondary,
    onSecondary = HUOnSecondary,
    secondaryContainer = HUSecondaryContainer,
    onSecondaryContainer = HUOnSecondaryContainer,
    tertiary = HUTertiary,
    onTertiary = HUOnTertiary,
    tertiaryContainer = HUTertiaryContainer,
    onTertiaryContainer = HUOnTertiaryContainer,
    background = HUBackground,
    onBackground = HUOnSurface,
    surface = HUSurface,
    onSurface = HUOnSurface,
    surfaceVariant = HUSurfaceHighest,
    onSurfaceVariant = HUOnSurfaceVariant,
    surfaceContainerLowest = HUSurfaceContainerLowest,
    surfaceContainerLow = HUSurfaceContainerLow,
    surfaceContainer = HUSurfaceContainer,
    surfaceContainerHigh = HUSurfaceHigh,
    surfaceContainerHighest = HUSurfaceHighest,
    outline = HUOutline,
    outlineVariant = HUOutlineVariant,
    error = HUError,
    onError = HUOnError,
    errorContainer = HUErrorContainer,
    onErrorContainer = HUOnErrorContainer,
)

private val HarmonicLightScheme = lightColorScheme(
    primary = HULPrimary,
    onPrimary = HULOnPrimary,
    primaryContainer = HULPrimaryContainer,
    onPrimaryContainer = HULOnPrimaryContainer,
    secondary = HULSecondary,
    onSecondary = HULOnSecondary,
    secondaryContainer = HULSecondaryContainer,
    onSecondaryContainer = HULOnSecondaryContainer,
    tertiary = HULTertiary,
    onTertiary = HULOnTertiary,
    tertiaryContainer = HULTertiaryContainer,
    onTertiaryContainer = HULOnTertiaryContainer,
    background = HULBackground,
    onBackground = HULOnSurface,
    surface = HULSurface,
    onSurface = HULOnSurface,
    surfaceVariant = HULSurfaceHighest,
    onSurfaceVariant = HULOnSurfaceVariant,
    surfaceContainerLow = HULSurfaceContainerLow,
    surfaceContainer = HULSurfaceContainer,
    surfaceContainerHigh = HULSurfaceHigh,
    surfaceContainerHighest = HULSurfaceHighest,
    outline = HULOutline,
    outlineVariant = HULOutlineVariant,
    error = HULError,
    onError = HULOnError,
    errorContainer = HULErrorContainer,
    onErrorContainer = HULOnErrorContainer,
)

@Composable
fun PintaskTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> {
            HarmonicDarkScheme
        }

        else -> {
            HarmonicLightScheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
