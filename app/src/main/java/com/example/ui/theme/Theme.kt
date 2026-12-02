package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StudioDarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = CyanOnPrimary,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanOnContainer,
    secondary = AmberAccent,
    onSecondary = AmberOnAccent,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldSolved,
    onTertiary = EmeraldContainer,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldSolved,
    background = StudioBg,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHigh,
    outline = StudioOutline,
    error = RoseError,
    onError = TextPrimary,
    errorContainer = RoseContainer,
    onErrorContainer = RoseError
)

@Composable
fun KubikTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = Typography,
        content = content
    )
}
