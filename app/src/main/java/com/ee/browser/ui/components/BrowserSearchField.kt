package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

/**
 * Home-page search decoy — no leading icon; activates the top omnibox on tap.
 */
@Composable
fun BrowserSearchField(
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    alpha: Float = 1f,
    onBoundsInWindow: ((Rect) -> Unit)? = null,
    placeholder: String? = null,
) {
    val str = LocalEeStrings.current
    val effectivePlaceholder = placeholder ?: str.searchOrUrlHint

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .alpha(alpha)
            .onGloballyPositioned { coords ->
                onBoundsInWindow?.invoke(coords.boundsInWindow())
            }
            .border(EeSpacing.ThinBorder, EeColor.HairlineStrong, EeShape.Lg)
            .background(EeColor.SurfaceContainerLowest, EeShape.Lg)
            .clickable(
                enabled = enabled,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onActivate,
            )
            .padding(horizontal = EeSpacing.Md),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = effectivePlaceholder,
            style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            maxLines = 1,
        )
    }
}
