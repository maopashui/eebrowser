package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

@Composable
fun BrowserDialog(
    title: String,
    message: String,
    confirmText: String = "确定",
    dismissText: String = "取消",
    confirmDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(EeSpacing.Hairline, EeColor.HairlineStrong, EeShape.Lg)
                .background(EeColor.SurfaceContainerLowest, EeShape.Lg)
                .padding(EeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(EeSpacing.Md),
        ) {
            Text(text = title, style = EeTypography.titleMedium)
            Text(
                text = message,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextMuted),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = dismissText,
                    style = EeTypography.labelLarge.copy(color = EeColor.TextMuted),
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = EeSpacing.Md, vertical = EeSpacing.Sm),
                )
                Text(
                    text = confirmText,
                    style = EeTypography.labelLarge.copy(
                        color = if (confirmDestructive) EeColor.Error else EeColor.TextPrimary,
                    ),
                    modifier = Modifier
                        .clickable(onClick = onConfirm)
                        .padding(horizontal = EeSpacing.Md, vertical = EeSpacing.Sm),
                )
            }
        }
    }
}
