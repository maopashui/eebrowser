package com.ee.browser.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Skeletal Monochrome Light Engine tokens from DESIGN.md.
 * Prefer these over Material3 default purple palette.
 */
object EeColor {
    // Surfaces
    val Background = Color(0xFFF8F9FA)
    val Surface = Color(0xFFF8F9FA)
    val SurfaceBright = Color(0xFFF8F9FA)
    val SurfaceDim = Color(0xFFD9DADB)
    val SurfaceContainerLowest = Color(0xFFFFFFFF)
    val SurfaceContainerLow = Color(0xFFF3F4F5)
    val SurfaceContainer = Color(0xFFEDEEEF)
    val SurfaceContainerHigh = Color(0xFFE7E8E9)
    val SurfaceContainerHighest = Color(0xFFE1E3E4)
    val SurfaceVariant = Color(0xFFE1E3E4)

    // Content
    val OnBackground = Color(0xFF191C1D)
    val OnSurface = Color(0xFF191C1D)
    val OnSurfaceVariant = Color(0xFF45464C)
    val TextPrimary = Color(0xFF111827)
    val TextMuted = Color(0xFF6B7280)

    // Structural hairlines (design system brand section)
    val Hairline = Color(0xFFE5E7EB)
    val HairlineStrong = Color(0xFFD1D5DB)
    val Outline = Color(0xFF76777D)
    val OutlineVariant = Color(0xFFC6C6CD)

    // Accent — pure black for active / primary
    val Primary = Color(0xFF000000)
    val OnPrimary = Color(0xFFFFFFFF)
    val Accent = Color(0xFF111827)
    val AccentPressed = Color(0xFF374151)

    // Inverse / dark chrome
    val InverseSurface = Color(0xFF2E3132)
    val InverseOnSurface = Color(0xFFF0F1F2)

    // Error
    val Error = Color(0xFFBA1A1A)
    val OnError = Color(0xFFFFFFFF)
    val ErrorContainer = Color(0xFFFFDAD6)
    val OnErrorContainer = Color(0xFF93000A)

    // Scrim for sheets
    val Scrim = Color(0x1F111827)
}
