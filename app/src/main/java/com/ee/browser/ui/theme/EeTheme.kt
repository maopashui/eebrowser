package com.ee.browser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf

private fun lightScheme(c: EeColors) = lightColorScheme(
    primary = c.primary,
    onPrimary = c.onPrimary,
    primaryContainer = c.surfaceContainer,
    onPrimaryContainer = c.onSurface,
    secondary = c.textMuted,
    onSecondary = c.onPrimary,
    secondaryContainer = c.surfaceContainerLow,
    onSecondaryContainer = c.onSurfaceVariant,
    tertiary = c.accent,
    onTertiary = c.onPrimary,
    background = c.background,
    onBackground = c.onBackground,
    surface = c.surfaceContainerLowest,
    onSurface = c.onSurface,
    surfaceVariant = c.surfaceVariant,
    onSurfaceVariant = c.onSurfaceVariant,
    outline = c.outline,
    outlineVariant = c.hairline,
    error = c.error,
    onError = c.onError,
    errorContainer = c.errorContainer,
    onErrorContainer = c.onErrorContainer,
    inverseSurface = c.inverseSurface,
    inverseOnSurface = c.inverseOnSurface,
    scrim = c.scrim,
)

private fun darkScheme(c: EeColors) = darkColorScheme(
    primary = c.primary,
    onPrimary = c.onPrimary,
    primaryContainer = c.surfaceContainer,
    onPrimaryContainer = c.onSurface,
    secondary = c.textMuted,
    onSecondary = c.onPrimary,
    background = c.background,
    onBackground = c.onBackground,
    surface = c.surfaceContainerLowest,
    onSurface = c.onSurface,
    surfaceVariant = c.surfaceVariant,
    onSurfaceVariant = c.onSurfaceVariant,
    outline = c.outline,
    outlineVariant = c.hairline,
    error = c.error,
    onError = c.onError,
    errorContainer = c.errorContainer,
    onErrorContainer = c.onErrorContainer,
    inverseSurface = c.inverseSurface,
    inverseOnSurface = c.inverseOnSurface,
    scrim = c.scrim,
)

data class EeDimens(
    val spacing: EeSpacing = EeSpacing,
    val shape: EeShape = EeShape,
)

val LocalEeDimens = staticCompositionLocalOf { EeDimens() }

@Composable
fun EeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkEeColors else LightEeColors
    SideEffect {
        EeColor.applyPalette(colors)
    }
    EeColor.applyPalette(colors)

    val colorScheme = if (darkTheme) darkScheme(colors) else lightScheme(colors)
    CompositionLocalProvider(
        LocalEeDimens provides EeDimens(),
        LocalEeColors provides colors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EeTypography,
            content = content,
        )
    }
}
