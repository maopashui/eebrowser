package com.ee.browser.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    BottomDrawerScaffold(
        visible = true,
        onDismissRequest = onDismiss,
        animated = true,
        topRadius = 16.dp,
        panelModifier = Modifier.padding(top = EeSpacing.Md, bottom = EeSpacing.Sm),
    ) {
        Text(
            text = fileName,
            style = EeTypography.titleSmall.copy(color = EeColor.TextPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Sm),
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        SheetActionRow(
            text = str.installApk,
            onClick = {
                onDismiss()
                onInstall()
            },
        )
        SheetActionRow(
            text = str.openInOtherApp,
            onClick = {
                onDismiss()
                onOpenExternal()
            },
        )
    }
}
