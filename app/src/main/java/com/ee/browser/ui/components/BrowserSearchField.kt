package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

@Composable
fun BrowserSearchField(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "在互联网上搜索或输入网址...",
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .border(EeSpacing.Hairline, EeColor.Hairline, EeShape.Lg)
            .background(EeColor.SurfaceContainerLowest, EeShape.Lg)
            .clickable(onClick = onClick)
            .padding(horizontal = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
    ) {
        BrowserIcon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = EeColor.TextMuted,
            size = 16.dp,
        )
        Text(
            text = placeholder,
            style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
        )
    }
}
