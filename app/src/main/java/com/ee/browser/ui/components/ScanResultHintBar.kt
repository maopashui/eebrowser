package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

/**
 * Scan result actions, same slot as [SlowLoadHint].
 */
@Composable
fun ScanResultHintBar(
    onCopy: () -> Unit,
    onSearch: () -> Unit,
    onVisit: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
) {
    val str = LocalEeStrings.current
    val barColor = if (containerColor != Color.Unspecified) containerColor else EeColor.Background
    val textColor = if (contentColor != Color.Unspecified) contentColor else EeColor.TextPrimary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(EeSpacing.HintBarHeight)
            .background(barColor)
            .padding(horizontal = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Lg, Alignment.End),
    ) {
        Text(
            text = str.copySource,
            style = EeTypography.labelMedium.copy(color = textColor),
            modifier = Modifier
                .clickable(onClick = onCopy)
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
        )
        Text(
            text = str.scanSearch,
            style = EeTypography.labelMedium.copy(color = textColor),
            modifier = Modifier
                .clickable(onClick = onSearch)
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
        )
        Text(
            text = str.scanVisit,
            style = EeTypography.labelMedium.copy(color = textColor),
            modifier = Modifier
                .clickable(onClick = onVisit)
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
        )
    }
}
