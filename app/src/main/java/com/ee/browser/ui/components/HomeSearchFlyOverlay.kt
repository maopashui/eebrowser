package com.ee.browser.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing

/**
 * Morphs a search pill (and caret) from the home mid-page field into the top omnibox.
 */
@Composable
fun HomeSearchFlyOverlay(
    progress: Float,
    start: Rect,
    end: Rect,
    modifier: Modifier = Modifier,
) {
    if (progress < 0f || start.width <= 0f || end.width <= 0f) return
    val density = LocalDensity.current
    var hostBounds by remember { mutableStateOf(Rect.Zero) }
    val corner = with(density) { 12.dp.toPx() }
    val caretWidth = with(density) { 2.dp.toPx() }
    val caretHeight = with(density) { 16.dp.toPx() }
    val caretInset = with(density) { 16.dp.toPx() }
    val stroke = with(density) { EeSpacing.ThinBorder.toPx() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { hostBounds = it.boundsInWindow() },
    ) {
        if (hostBounds.width <= 0f) return@Canvas
        val t = progress.coerceIn(0f, 1f)
        val morph = Rect(
            left = start.left + (end.left - start.left) * t,
            top = start.top + (end.top - start.top) * t,
            right = start.right + (end.right - start.right) * t,
            bottom = start.bottom + (end.bottom - start.bottom) * t,
        )
        val localLeft = morph.left - hostBounds.left
        val localTop = morph.top - hostBounds.top
        val localSize = Size(morph.width, morph.height)
        val origin = Offset(localLeft, localTop)

        drawRoundRect(
            color = EeColor.SurfaceContainerLowest,
            topLeft = origin,
            size = localSize,
            cornerRadius = CornerRadius(corner, corner),
        )
        drawRoundRect(
            color = EeColor.HairlineStrong,
            topLeft = origin,
            size = localSize,
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = stroke),
        )

        // Caret travels with the pill, slightly delayed so it “lands” into the top field.
        val caretT = ((t - 0.15f) / 0.85f).coerceIn(0f, 1f)
        val caretAlpha = 0.35f + 0.65f * caretT
        val caretX = localLeft + caretInset.coerceAtMost(localSize.width * 0.35f)
        val caretY = localTop + (localSize.height - caretHeight) / 2f
        drawRect(
            color = EeColor.Accent.copy(alpha = caretAlpha),
            topLeft = Offset(caretX, caretY),
            size = Size(caretWidth, caretHeight),
        )
    }
}
