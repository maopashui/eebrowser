package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun ApkActionsSheet(
    fileName: String,
    onDismiss: () -> Unit,
    onInstall: () -> Unit,
    onOpenExternal: () -> Unit,
) {
    val str = LocalEeStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EeColor.Scrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(EeColor.SurfaceContainerLowest)
                .clickable(enabled = false) {}
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(vertical = EeSpacing.Md),
        ) {
            Text(
                text = fileName,
                style = EeTypography.titleSmall.copy(color = EeColor.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Sm),
            )
            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            Text(
                text = str.installApk,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onInstall()
                    }
                    .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
            )
            Text(
                text = str.openInOtherApp,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onOpenExternal()
                    }
                    .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
            )
        }
    }
}
