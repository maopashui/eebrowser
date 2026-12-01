package com.ee.browser.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Skeletal monochrome palette. [EeColor] getters read the active [LocalEeColors] snapshot
 * updated by [EeTheme] when UI night mode changes.
 */
@Immutable
data class EeColors(
    val background: Color,
    val surface: Color,
    val surfaceBright: Color,
    val surfaceDim: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val surfaceVariant: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val outline: Color,
    val outlineVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val accent: Color,
    val accentPressed: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val scrim: Color,
)

val LightEeColors = EeColors(
    background = Color(0xFFF8F9FA),
    surface = Color(0xFFF8F9FA),
    surfaceBright = Color(0xFFF8F9FA),
    surfaceDim = Color(0xFFD9DADB),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F4F5),
    surfaceContainer = Color(0xFFEDEEEF),
    surfaceContainerHigh = Color(0xFFE7E8E9),
    surfaceContainerHighest = Color(0xFFE1E3E4),
    surfaceVariant = Color(0xFFE1E3E4),
    onBackground = Color(0xFF191C1D),
    onSurface = Color(0xFF191C1D),
    onSurfaceVariant = Color(0xFF45464C),
    textPrimary = Color(0xFF111827),
    textMuted = Color(0xFF6B7280),
    hairline = Color(0xFFE5E7EB),
    hairlineStrong = Color(0xFFD1D5DB),
    outline = Color(0xFF76777D),
    outlineVariant = Color(0xFFC6C6CD),
    primary = Color(0xFF000000),
    onPrimary = Color(0xFFFFFFFF),
    accent = Color(0xFF111827),
    accentPressed = Color(0xFF374151),
    inverseSurface = Color(0xFF2E3132),
    inverseOnSurface = Color(0xFFF0F1F2),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    scrim = Color(0x1F111827),
)

val DarkEeColors = EeColors(
    background = Color(0xFF121414),
    surface = Color(0xFF121414),
    surfaceBright = Color(0xFF1C1F20),
    surfaceDim = Color(0xFF0C0D0E),
    surfaceContainerLowest = Color(0xFF1C1F20),
    surfaceContainerLow = Color(0xFF222526),
    surfaceContainer = Color(0xFF2A2D2E),
    surfaceContainerHigh = Color(0xFF323536),
    surfaceContainerHighest = Color(0xFF3A3D3E),
    surfaceVariant = Color(0xFF2A2D2E),
    onBackground = Color(0xFFF0F1F2),
    onSurface = Color(0xFFF0F1F2),
    onSurfaceVariant = Color(0xFFC4C7C8),
    textPrimary = Color(0xFFF3F4F6),
    textMuted = Color(0xFF9CA3AF),
    hairline = Color(0xFF3A3D3E),
    hairlineStrong = Color(0xFF4A4D4E),
    outline = Color(0xFF9A9B9F),
    outlineVariant = Color(0xFF45464C),
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    accent = Color(0xFFE5E7EB),
    accentPressed = Color(0xFFD1D5DB),
    inverseSurface = Color(0xFFE1E3E4),
    inverseOnSurface = Color(0xFF191C1D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0x66000000),
)

val LocalEeColors = staticCompositionLocalOf { LightEeColors }

/**
 * Compatibility facade: reads the palette snapshot applied by [applyEePalette].
 * Call [applyEePalette] from [EeTheme] before composing UI.
 */
object EeColor {
    @Volatile
    private var palette: EeColors = LightEeColors

    fun applyPalette(colors: EeColors) {
        palette = colors
    }

    val Background get() = palette.background
    val Surface get() = palette.surface
    val SurfaceBright get() = palette.surfaceBright
    val SurfaceDim get() = palette.surfaceDim
    val SurfaceContainerLowest get() = palette.surfaceContainerLowest
    val SurfaceContainerLow get() = palette.surfaceContainerLow
    val SurfaceContainer get() = palette.surfaceContainer
    val SurfaceContainerHigh get() = palette.surfaceContainerHigh
    val SurfaceContainerHighest get() = palette.surfaceContainerHighest
    val SurfaceVariant get() = palette.surfaceVariant
    val OnBackground get() = palette.onBackground
    val OnSurface get() = palette.onSurface
    val OnSurfaceVariant get() = palette.onSurfaceVariant
    val TextPrimary get() = palette.textPrimary
    val TextMuted get() = palette.textMuted
    val Hairline get() = palette.hairline
    val HairlineStrong get() = palette.hairlineStrong
    val Outline get() = palette.outline
    val OutlineVariant get() = palette.outlineVariant
    val Primary get() = palette.primary
    val OnPrimary get() = palette.onPrimary
    val Accent get() = palette.accent
    val AccentPressed get() = palette.accentPressed
    val InverseSurface get() = palette.inverseSurface
    val InverseOnSurface get() = palette.inverseOnSurface
    val Error get() = palette.error
    val OnError get() = palette.onError
    val ErrorContainer get() = palette.errorContainer
    val OnErrorContainer get() = palette.onErrorContainer
    val Scrim get() = palette.scrim
}
