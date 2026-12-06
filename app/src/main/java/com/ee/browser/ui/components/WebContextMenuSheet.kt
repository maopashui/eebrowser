package com.ee.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.core.webview.WebContextMenu
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

private val DrawerTopShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)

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

    AnimatedVisibility(
        visible = visible && menu != null,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(160)),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onDismiss,
                    ),
            )

            AnimatedVisibility(
                visible = visible && menu != null,
                enter = slideInVertically(tween(220)) { it },
                exit = slideOutVertically(tween(180)) { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(DrawerTopShape)
                        .background(EeColor.SurfaceContainerLowest)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {},
                        )
                        .padding(vertical = EeSpacing.Md),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = EeSpacing.Xs, bottom = EeSpacing.Sm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Spacer(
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
                            ContextMenuActionRow(str.copyImageUrl) {
                                onDismiss()
                                onCopyUrl(current.imageUrl)
                            }
                            ContextMenuActionRow(str.downloadImage) {
                                onDismiss()
                                onDownload(current.imageUrl)
                            }
                            val link = current.linkUrl?.takeIf { it.isNotBlank() }
                            if (link != null) {
                                ContextMenuActionRow(str.copyUrl) {
                                    onDismiss()
                                    onCopyUrl(link)
                                }
                                ContextMenuActionRow(str.shareLink) {
                                    onDismiss()
                                    onShareLink(link, "")
                                }
                            }
                        }
                        is WebContextMenu.Link -> {
                            ContextMenuActionRow(str.copyUrl) {
                                onDismiss()
                                onCopyUrl(current.url)
                            }
                            if (current.text.isNotBlank()) {
                                ContextMenuActionRow(str.copyLinkText) {
                                    onDismiss()
                                    onCopyText(current.text)
                                }
                            }
                            ContextMenuActionRow(str.shareLink) {
                                onDismiss()
                                onShareLink(current.url, current.text)
                            }
                        }
                        null -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuActionRow(
    text: String,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
    )
}
