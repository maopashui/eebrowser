package com.ee.browser.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

@Composable
fun SimpleListItem(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    meta: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onTrailingClick: (() -> Unit)? = null,
    trailingContentDescription: String = "删除",
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
    ) {
        if (leading != null) {
            leading()
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.ifBlank { subtitle },
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!meta.isNullOrBlank()) {
                Text(
                    text = meta,
                    style = EeTypography.labelMedium.copy(color = EeColor.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onTrailingClick != null) {
            BrowserIconButton(
                imageVector = EeIcons.Close,
                contentDescription = trailingContentDescription,
                onClick = onTrailingClick,
                tint = EeColor.TextMuted,
                iconSize = EeSpacing.IconButton,
            )
        }
    }
}
