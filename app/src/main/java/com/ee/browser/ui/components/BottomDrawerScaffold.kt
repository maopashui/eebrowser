package com.ee.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

/**
 * Shared bottom drawer used above the browse chrome (does not cover [BottomToolbar]).
 *
 * [panelModifier] is applied *inside* the clipped surface (after background), so padding
 * never creates a gap between the panel and the toolbar / screen edge.
 */
@Composable
fun BottomDrawerScaffold(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    topRadius: Dp = 16.dp,
    scrimAlpha: Float = 0.45f,
    consumeNavigationBars: Boolean = false,
    panelModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = remember(topRadius) {
        RoundedCornerShape(topStart = topRadius, topEnd = topRadius)
    }

    val panel: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(EeColor.SurfaceContainerLowest)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                )
                .then(
                    if (consumeNavigationBars) {
                        Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    } else {
                        Modifier
                    },
                )
                .then(panelModifier),
            content = content,
        )
    }

    val scrim: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismissRequest,
                ),
        )
    }

    if (!animated) {
        if (!visible) return
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            scrim()
            panel()
        }
        return
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(160)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            scrim()
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(tween(220)) { it },
                exit = slideOutVertically(tween(180)) { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                panel()
            }
        }
    }
}

@Composable
fun SheetActionRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    /** When set, row uses a fixed height (e.g. [EeSpacing.BottomToolbarHeight]) with centered label. */
    fixedHeight: Dp? = null,
    /** Use toolbar typography when aligning with bottom chrome (e.g. 批量编辑). */
    toolbarStyle: Boolean = false,
) {
    val color = if (destructive) EeColor.Error else EeColor.TextPrimary
    val style = if (toolbarStyle) {
        EeTypography.labelLarge.copy(color = color)
    } else {
        EeTypography.bodyMedium.copy(color = color)
    }
    if (fixedHeight != null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(fixedHeight)
                .clickable(onClick = onClick)
                .padding(horizontal = EeSpacing.Lg),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(text = text, style = style)
        }
    } else {
        Text(
            text = text,
            style = style,
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        )
    }
}
