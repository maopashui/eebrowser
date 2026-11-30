package com.ee.browser.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing

@Composable
fun BrowserIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = EeColor.TextPrimary,
    size: Dp = EeSpacing.IconButton,
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        tint = tint,
    )
}

@Composable
fun BrowserIconButton(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = if (enabled) EeColor.TextPrimary else EeColor.TextMuted.copy(alpha = 0.4f),
    iconSize: Dp = 22.dp,
    hitSize: Dp = 36.dp,
) {
    Box(
        modifier = modifier
            .size(hitSize)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                indication = ripple(bounded = true, radius = 18.dp),
                interactionSource = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        BrowserIcon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            size = iconSize,
        )
    }
}
