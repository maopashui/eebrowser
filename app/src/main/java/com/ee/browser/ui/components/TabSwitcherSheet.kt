package com.ee.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

data class TabListItem(
    val id: String,
    val title: String,
    val isPrivate: Boolean = false,
    val isSelected: Boolean = false,
)

private val DrawerTopShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
private val ActionShape = RoundedCornerShape(10.dp)

/**
 * Unified tab list (normal + private together).
 * - 「无痕标签」= create private tab
 * - 「新建标签」= create normal tab
 * No list-mode switching.
 */
@Composable
fun TabSwitcherDrawer(
    visible: Boolean,
    tabs: List<TabListItem>,
    onDismissRequest: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseAll: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onNewTab: () -> Unit,
) {
    val density = LocalDensity.current
    var dragOffset by remember { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = visible,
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
                        onClick = onDismissRequest,
                    ),
            )

            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(
                    animationSpec = tween(220),
                    initialOffsetY = { it },
                ),
                exit = slideOutVertically(
                    animationSpec = tween(180),
                    targetOffsetY = { it },
                ),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .clip(DrawerTopShape)
                        .background(EeColor.SurfaceContainerLowest)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dragOffset > with(density) { 80.dp.toPx() }) {
                                        onDismissRequest()
                                    }
                                    dragOffset = 0f
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    if (dragAmount > 0) dragOffset += dragAmount
                                },
                            )
                        }
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {},
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Spacer(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .background(EeColor.HairlineStrong, RoundedCornerShape(2.dp)),
                        )
                    }

                    if (tabs.isEmpty()) {
                        EmptyState(
                            title = "无打开标签",
                            subtitle = "点按下方「新建标签」开启浏览",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 320.dp),
                        ) {
                            items(tabs, key = { it.id }) { tab ->
                                TabRow(
                                    tab = tab,
                                    onSelect = { onSelectTab(tab.id) },
                                    onClose = { onCloseTab(tab.id) },
                                )
                                HorizontalDivider(
                                    thickness = EeSpacing.Hairline,
                                    color = EeColor.Hairline,
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = EeSpacing.Md, vertical = EeSpacing.Md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = LocalEeStrings.current.closeAllTabs,
                            style = EeTypography.labelLarge.copy(color = EeColor.Error),
                            modifier = Modifier
                                .border(
                                    EeSpacing.Hairline,
                                    EeColor.Error.copy(alpha = 0.35f),
                                    ActionShape,
                                )
                                .background(EeColor.ErrorContainer, ActionShape)
                                .clickable(onClick = onCloseAll)
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        Row(
                            modifier = Modifier
                                .background(EeColor.SurfaceContainerLow, ActionShape)
                                .clickable(onClick = onNewPrivateTab)
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            BrowserIcon(
                                imageVector = EeIcons.VisibilityOff,
                                contentDescription = null,
                                tint = EeColor.OnSurfaceVariant,
                                size = 14.dp,
                            )
                            Text(
                                text = LocalEeStrings.current.newPrivateTab,
                                style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .border(EeSpacing.Hairline, EeColor.HairlineStrong, ActionShape)
                                .background(EeColor.SurfaceContainerHigh, ActionShape)
                                .clickable(onClick = onNewTab)
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            BrowserIcon(
                                imageVector = EeIcons.Add,
                                contentDescription = null,
                                tint = EeColor.TextMuted,
                                size = 16.dp,
                            )
                            Text(
                                text = LocalEeStrings.current.newTab,
                                style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabRow(
    tab: TabListItem,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(
                if (tab.isSelected) EeColor.SurfaceContainerLow else Color.Transparent,
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = EeSpacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
    ) {
        Text(
            text = tab.title.ifBlank { "新标签页" },
            style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (tab.isSelected) {
            Box(
                modifier = Modifier
                    .border(EeSpacing.Hairline, EeColor.HairlineStrong, EeShape.Micro)
                    .background(EeColor.SurfaceContainerHigh, EeShape.Micro)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "当前",
                    style = EeTypography.labelSmall.copy(
                        color = EeColor.TextMuted,
                        fontSize = 10.sp,
                    ),
                )
            }
        }
        if (tab.isPrivate) {
            BrowserIcon(
                imageVector = EeIcons.VisibilityOff,
                contentDescription = "无痕",
                tint = EeColor.TextMuted,
                size = 14.dp,
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            BrowserIcon(
                imageVector = EeIcons.Close,
                contentDescription = "关闭标签",
                tint = EeColor.TextMuted,
                size = 18.dp,
            )
        }
    }
}
