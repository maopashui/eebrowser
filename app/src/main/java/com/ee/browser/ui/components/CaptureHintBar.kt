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
import androidx.compose.ui.draw.clip
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

/**
 * Bottom capture controls, same slot as [SlowLoadHint].
 */
@Composable
fun CaptureHintBar(
    recording: Boolean,
    onDetails: () -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val str = LocalEeStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(EeSpacing.HintBarHeight)
            .background(EeColor.SurfaceContainer)
            .padding(horizontal = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
    ) {
        Text(
            text = if (recording) str.captureHint else str.capturePaused,
            style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = str.captureDetailsAction,
            style = EeTypography.labelMedium.copy(color = EeColor.TextPrimary),
            modifier = Modifier
                .clip(EeShape.Default)
                .background(EeColor.SurfaceContainerHigh)
                .clickable(onClick = onDetails)
                .padding(horizontal = EeSpacing.Md, vertical = EeSpacing.Xs),
        )
        Text(
            text = if (recording) str.capturePause else str.captureResume,
            style = EeTypography.labelMedium.copy(color = EeColor.TextPrimary),
            modifier = Modifier
                .clip(EeShape.Default)
                .clickable(onClick = onTogglePause)
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
        )
        Text(
            text = str.captureStop,
            style = EeTypography.labelMedium.copy(color = EeColor.Error),
            modifier = Modifier
                .clickable(onClick = onStop)
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
        )
    }
}
