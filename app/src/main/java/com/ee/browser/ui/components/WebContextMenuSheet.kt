package com.ee.browser.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.core.webview.WebContextMenu
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

/**
 * Long-press image / link actions. Lives in the content area above [BottomToolbar],
 * matching [TabSwitcherDrawer] / [BrowserMenuDrawer] so the toolbar never covers it.
 */
@Composable
fun WebContextMenuSheet(
    visible: Boolean,
    menu: WebContextMenu?,
    onDismiss: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onShareLink: (url: String, text: String) -> Unit,
    onDownload: (String) -> Unit,
) {
    val str = LocalEeStrings.current
    val preview = when (menu) {
        is WebContextMenu.Image -> menu.imageUrl
        is WebContextMenu.Link -> menu.url
        null -> ""
    }

    BottomDrawerScaffold(
        visible = visible && menu != null,
        onDismissRequest = onDismiss,
        animated = true,
        topRadius = 16.dp,
        // Only top padding — bottom stays flush against BottomToolbar.
        panelModifier = Modifier.padding(top = EeSpacing.Md),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = EeSpacing.Xs, bottom = EeSpacing.Sm),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .background(EeColor.HairlineStrong, RoundedCornerShape(2.dp)),
            )
        }

        Text(
            text = preview,
            style = EeTypography.titleSmall.copy(color = EeColor.TextMuted),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = EeSpacing.Lg,
                vertical = EeSpacing.Sm,
            ),
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)

        when (val current = menu) {
            is WebContextMenu.Image -> {
                SheetActionRow(text = str.copyImageUrl, onClick = {
                    onDismiss()
                    onCopyUrl(current.imageUrl)
                })
                SheetActionRow(text = str.downloadImage, onClick = {
                    onDismiss()
                    onDownload(current.imageUrl)
                })
                val link = current.linkUrl?.takeIf { it.isNotBlank() }
                if (link != null) {
                    SheetActionRow(text = str.copyUrl, onClick = {
                        onDismiss()
                        onCopyUrl(link)
                    })
                    SheetActionRow(text = str.shareLink, onClick = {
                        onDismiss()
                        onShareLink(link, "")
                    })
                }
            }
            is WebContextMenu.Link -> {
                SheetActionRow(text = str.copyUrl, onClick = {
                    onDismiss()
                    onCopyUrl(current.url)
                })
                if (current.text.isNotBlank()) {
                    SheetActionRow(text = str.copyLinkText, onClick = {
                        onDismiss()
                        onCopyText(current.text)
                    })
                }
                SheetActionRow(text = str.shareLink, onClick = {
                    onDismiss()
                    onShareLink(current.url, current.text)
                })
            }
            null -> Unit
        }
    }
}
