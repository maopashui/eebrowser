package com.ee.browser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

private val LightColorScheme = lightColorScheme(
    primary = EeColor.Primary,
    onPrimary = EeColor.OnPrimary,
    primaryContainer = EeColor.SurfaceContainer,
    onPrimaryContainer = EeColor.OnSurface,
    secondary = EeColor.TextMuted,
    onSecondary = EeColor.OnPrimary,
    secondaryContainer = EeColor.SurfaceContainerLow,
    onSecondaryContainer = EeColor.OnSurfaceVariant,
    tertiary = EeColor.Accent,
    onTertiary = EeColor.OnPrimary,
    background = EeColor.Background,
    onBackground = EeColor.OnBackground,
    surface = EeColor.SurfaceContainerLowest,
    onSurface = EeColor.OnSurface,
    surfaceVariant = EeColor.SurfaceVariant,
    onSurfaceVariant = EeColor.OnSurfaceVariant,
    outline = EeColor.Outline,
    outlineVariant = EeColor.Hairline,
    error = EeColor.Error,
    onError = EeColor.OnError,
    errorContainer = EeColor.ErrorContainer,
    onErrorContainer = EeColor.OnErrorContainer,
    inverseSurface = EeColor.InverseSurface,
    inverseOnSurface = EeColor.InverseOnSurface,
    scrim = EeColor.Scrim,
)

private val ColorDarkSurface = androidx.compose.ui.graphics.Color(0xFF1C1F20)
private val ColorDarkSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF2A2D2E)
private val ColorDarkHairline = androidx.compose.ui.graphics.Color(0xFF3A3D3E)

private val DarkColorScheme = darkColorScheme(
    primary = EeColor.OnPrimary,
    onPrimary = EeColor.Primary,
    primaryContainer = EeColor.InverseSurface,
    onPrimaryContainer = EeColor.InverseOnSurface,
    secondary = EeColor.SurfaceDim,
    onSecondary = EeColor.OnBackground,
    background = EeColor.InverseSurface,
    onBackground = EeColor.InverseOnSurface,
    surface = ColorDarkSurface,
    onSurface = EeColor.InverseOnSurface,
    surfaceVariant = ColorDarkSurfaceVariant,
    onSurfaceVariant = EeColor.SurfaceDim,
    outline = EeColor.Outline,
    outlineVariant = ColorDarkHairline,
    error = EeColor.Error,
    onError = EeColor.OnError,
    scrim = EeColor.Scrim,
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
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    CompositionLocalProvider(LocalEeDimens provides EeDimens()) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EeTypography,
            content = content,
        )
    }
}
