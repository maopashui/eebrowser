package com.ee.browser.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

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
    language: AppLanguage = AppLanguage.Zh,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkEeColors else LightEeColors
    val strings = when (language) {
        AppLanguage.Zh -> ZhStrings
        AppLanguage.En -> EnStrings
    }
    val view = LocalView.current
    SideEffect {
        EeColor.applyPalette(colors)
        EeStr.applyLanguage(language)
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    EeColor.applyPalette(colors)
    EeStr.applyLanguage(language)

    val colorScheme = if (darkTheme) darkScheme(colors) else lightScheme(colors)
    CompositionLocalProvider(
        LocalEeDimens provides EeDimens(),
        LocalEeColors provides colors,
        LocalEeStrings provides strings,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EeTypography,
        ) {
            // Material3 Theme does not set LocalContentColor; Text without an
            // explicit color would stay Color.Black — unreadable on dark chrome.
            CompositionLocalProvider(
                LocalContentColor provides colors.textPrimary,
            ) {
                content()
            }
        }
    }
}
