package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun ElementMarkBar(
    markCount: Int,
    onRelease: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val str = LocalEeStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(EeColor.SurfaceContainerLowest)
            .height(EeSpacing.OmniboxHeight)
            .padding(horizontal = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = str.markAdHint,
            style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = str.releaseAdMarks,
            style = EeTypography.labelLarge.copy(
                fontSize = 13.sp,
                color = if (markCount > 0) EeColor.TextPrimary else EeColor.TextMuted.copy(alpha = 0.45f),
            ),
            modifier = Modifier
                .clickable(enabled = markCount > 0, onClick = onRelease)
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
        )
        Text(
            text = str.done,
            style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
            modifier = Modifier
                .clickable(onClick = onDone)
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
        )
    }
}
