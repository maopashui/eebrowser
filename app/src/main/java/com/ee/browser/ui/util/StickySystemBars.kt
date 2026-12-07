package com.ee.browser.ui.util

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Status-bar top inset that does not collapse to 0 when the system share /
 * chooser temporarily hides the status bar under edge-to-edge (which would
 * otherwise shove the whole UI upward — “顶出状态栏”).
 *
 * Pass [freeze] = false while intentionally immersive (e.g. video fullscreen)
 * so the spacer can shrink to zero.
 */
@Composable
fun rememberStickyStatusBarPadding(freeze: Boolean = true): Dp {
    val density = LocalDensity.current
    val topPx = WindowInsets.statusBars.getTop(density)
    var stickyPx by remember { mutableIntStateOf(0) }
    if (topPx > 0) {
        stickyPx = topPx
    }
    val usePx = when {
        !freeze -> topPx
        topPx > 0 -> topPx
        else -> stickyPx
    }
    return if (usePx <= 0) 0.dp else with(density) { usePx.toDp() }
}
