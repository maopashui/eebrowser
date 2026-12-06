package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

@Composable
fun BrowserNavRow(
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
            )
            Text(
                text = summary,
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BrowserIcon(
            imageVector = EeIcons.ChevronRight,
            contentDescription = null,
            tint = EeColor.TextMuted,
            size = EeSpacing.IconButton,
        )
    }
}

@Composable
fun BrowserSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
            )
            Text(
                text = subtitle,
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BrowserSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun BrowserRadioRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
    ) {
        Text(
            text = if (selected) "●" else "○",
            style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
        )
        Text(
            text = title,
            style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
        )
    }
}

@Composable
fun BrowserCheckRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .border(
                    EeSpacing.Hairline,
                    if (checked) EeColor.Primary else EeColor.HairlineStrong,
                    EeShape.Micro,
                )
                .background(
                    if (checked) EeColor.Primary else Color.Transparent,
                    EeShape.Micro,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Text(
                    text = "✓",
                    style = EeTypography.labelSmall.copy(color = EeColor.OnPrimary),
                )
            }
        }
        Spacer(modifier = Modifier.width(EeSpacing.Sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
