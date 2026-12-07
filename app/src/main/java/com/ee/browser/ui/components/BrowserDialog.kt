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
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun BrowserDialog(
    title: String,
    message: String,
    confirmText: String = LocalEeStrings.current.confirm,
    dismissText: String = LocalEeStrings.current.cancel,
    confirmDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BrowserConfirmDialog(
        title = title,
        confirmText = confirmText,
        dismissText = dismissText,
        confirmDestructive = confirmDestructive,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        Text(
            text = message,
            style = EeTypography.bodyMedium.copy(color = EeColor.TextMuted),
        )
    }
}

/** Confirm/cancel chrome with custom body (checkboxes, fields, etc.). */
@Composable
fun BrowserConfirmDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmText: String = LocalEeStrings.current.confirm,
    dismissText: String = LocalEeStrings.current.cancel,
    confirmDestructive: Boolean = false,
    content: @Composable () -> Unit,
) {
    BrowserDialog(
        title = title,
        onDismiss = onDismiss,
        actions = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrowserDialogAction(
                    text = dismissText,
                    onClick = onDismiss,
                    muted = true,
                )
                BrowserDialogAction(
                    text = confirmText,
                    onClick = onConfirm,
                    destructive = confirmDestructive,
                )
            }
        },
        content = content,
    )
}

@Composable
fun BrowserDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: @Composable () -> Unit,
    content: @Composable () -> Unit,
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
            Text(
                text = title,
                style = EeTypography.titleMedium.copy(color = EeColor.TextPrimary),
            )
            content()
            actions()
        }
    }
}

@Composable
fun BrowserDialogAction(
    text: String,
    onClick: () -> Unit,
    muted: Boolean = false,
    destructive: Boolean = false,
) {
    val color = when {
        destructive -> EeColor.Error
        muted -> EeColor.TextMuted
        else -> EeColor.TextPrimary
    }
    Text(
        text = text,
        style = EeTypography.labelLarge.copy(color = color),
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = EeSpacing.Md, vertical = EeSpacing.Sm),
    )
}
