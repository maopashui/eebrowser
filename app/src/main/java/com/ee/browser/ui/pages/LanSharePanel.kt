package com.ee.browser.ui.pages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ee.browser.feature.lanshare.LanShareState
import com.ee.browser.ui.components.BrowserPanelScaffold
import com.ee.browser.ui.components.BrowserSwitchRow
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun LanSharePanel(
    state: LanShareState,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onStop: () -> Unit,
    onUploadEnabled: (Boolean) -> Unit,
) {
    val str = LocalEeStrings.current
    BrowserPanelScaffold(
        title = str.lanShareTitle,
        onBack = onBack,
        scrollable = false,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(EeSpacing.Md),
            ) {
                Text(
                    text = str.lanShareAddress,
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                )
                Text(
                    text = state.url.ifBlank { "—" },
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                )
                Text(
                    text = str.lanShareHint,
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                )
            }
            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            BrowserSwitchRow(
                title = str.lanShareUpload,
                subtitle = str.lanShareUploadHint,
                checked = state.uploadEnabled,
                onCheckedChange = onUploadEnabled,
            )
            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(EeSpacing.BottomToolbarHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = str.lanShareCopy,
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                    modifier = Modifier
                        .clickable(enabled = state.url.isNotBlank(), onClick = onCopy)
                        .padding(horizontal = EeSpacing.Lg),
                )
                Text(
                    text = str.lanShareStop,
                    style = EeTypography.bodyMedium.copy(color = EeColor.Error),
                    modifier = Modifier
                        .clickable(onClick = onStop)
                        .padding(horizontal = EeSpacing.Lg),
                )
            }
        }
    }
}
