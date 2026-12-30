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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeStrings
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

enum class BrowserMenuAction {
    BookmarksHistory,
    History,
    PageSearch,
    MarkAd,
    TextMode,
    ImageMode,
    DesktopUa,
    Downloads,
    NightMode,
    Favorite,
    AdBlock,
    Settings,
    Fullscreen,
    ResourceSniff,
    NetworkCapture,
    PageSource,
    Scripts,
    Cookies,
    Share,
    Exit,
}

data class BrowserMenuItem(
    val action: BrowserMenuAction,
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
)

/**
 * Menu grid items. UA cell shows the *target* mode:
 * desktop active → phone icon (“手机版”); otherwise computer (“桌面版”).
 */
private fun menuItems(
    str: EeStrings,
    isDesktopUa: Boolean,
    pageSearchEnabled: Boolean,
    textMode: Boolean,
): List<BrowserMenuItem> = listOf(
    BrowserMenuItem(BrowserMenuAction.BookmarksHistory, str.bookmarksHistory, EeIcons.MenuBook),
    BrowserMenuItem(BrowserMenuAction.History, str.history, EeIcons.History),
    BrowserMenuItem(
        action = BrowserMenuAction.PageSearch,
        label = str.pageSearch,
        icon = EeIcons.Search,
        enabled = pageSearchEnabled,
    ),
    BrowserMenuItem(
        action = BrowserMenuAction.MarkAd,
        label = str.markAd,
        icon = EeIcons.MarkAd,
        enabled = pageSearchEnabled,
    ),
    BrowserMenuItem(
        action = BrowserMenuAction.TextMode,
        label = if (textMode) str.imageTextMode else str.textMode,
        icon = EeIcons.Subject,
        enabled = pageSearchEnabled,
    ),
    BrowserMenuItem(
        action = BrowserMenuAction.ImageMode,
        label = str.imageMode,
        icon = EeIcons.PhotoLibrary,
        enabled = pageSearchEnabled,
    ),
    BrowserMenuItem(
        action = BrowserMenuAction.DesktopUa,
        label = if (isDesktopUa) str.mobileSite else str.desktopSite,
        icon = if (isDesktopUa) EeIcons.PhoneAndroid else EeIcons.Computer,
    ),
    BrowserMenuItem(BrowserMenuAction.Downloads, str.downloads, EeIcons.Download),
    BrowserMenuItem(BrowserMenuAction.AdBlock, str.adBlock, EeIcons.Shield),
    BrowserMenuItem(BrowserMenuAction.Settings, str.settings, EeIcons.Settings),
    BrowserMenuItem(
        action = BrowserMenuAction.ResourceSniff,
        label = str.resourceSniff,
        icon = EeIcons.Radar,
        enabled = pageSearchEnabled,
    ),
    BrowserMenuItem(
        action = BrowserMenuAction.NetworkCapture,
        label = str.networkCapture,
        icon = EeIcons.Capture,
        enabled = pageSearchEnabled,
    ),
    BrowserMenuItem(
        action = BrowserMenuAction.PageSource,
        label = str.pageSource,
        icon = EeIcons.Code,
        enabled = pageSearchEnabled,
    ),
    BrowserMenuItem(BrowserMenuAction.Scripts, str.scripts, EeIcons.Script),
    BrowserMenuItem(BrowserMenuAction.Cookies, str.cookies, EeIcons.Cookie),
    BrowserMenuItem(BrowserMenuAction.Fullscreen, str.fullscreen, EeIcons.Fullscreen),
)

private val DrawerTopShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
private const val MenuColumns = 5
private const val MenuRowsPerPage = 2
private const val MenuPageSize = MenuColumns * MenuRowsPerPage

/**
 * Menu grid drawer over content only.
 * Bottom actions reuse [BottomToolbar] Menu mode — not duplicated here.
 */
@Composable
fun BrowserMenuDrawer(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    onAction: (BrowserMenuAction) -> Unit,
    isDesktopUa: Boolean = false,
    pageSearchEnabled: Boolean = true,
    textMode: Boolean = false,
) {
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
                        .padding(horizontal = 20.dp)
                        .padding(top = EeSpacing.Sm, bottom = EeSpacing.Lg),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = EeSpacing.Xs, bottom = EeSpacing.Md),
                        contentAlignment = Alignment.Center,
                    ) {
                        Spacer(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .background(EeColor.HairlineStrong, RoundedCornerShape(2.dp)),
                        )
                    }

                    val pages = menuItems(
                        LocalEeStrings.current,
                        isDesktopUa,
                        pageSearchEnabled,
                        textMode,
                    ).chunked(MenuPageSize)
                    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
                    LaunchedEffect(visible) {
                        if (visible) pagerState.scrollToPage(0)
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth(),
                        beyondViewportPageCount = 1,
                        verticalAlignment = Alignment.Top,
                    ) { page ->
                        MenuPageGrid(
                            items = pages.getOrElse(page) { emptyList() },
                            onItemClick = { item ->
                                if (!item.enabled) return@MenuPageGrid
                                onAction(item.action)
                                onDismissRequest()
                            },
                        )
                    }

                    if (pages.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = EeSpacing.Sm),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(pages.size) { index ->
                                val selected = pagerState.currentPage == index
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 3.dp)
                                        .size(if (selected) 6.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) {
                                                EeColor.TextPrimary
                                            } else {
                                                EeColor.HairlineStrong
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuPageGrid(
    items: List<BrowserMenuItem>,
    onItemClick: (BrowserMenuItem) -> Unit,
) {
    val rows = items.chunked(MenuColumns)
    Column(modifier = Modifier.fillMaxWidth()) {
        repeat(MenuRowsPerPage) { rowIndex ->
            val row = rows.getOrElse(rowIndex) { emptyList() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = EeSpacing.Sm),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                repeat(MenuColumns) { column ->
                    val item = row.getOrNull(column)
                    if (item != null) {
                        MenuGridCell(
                            item = item,
                            onClick = { onItemClick(item) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        MenuGridCellPlaceholder(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuGridCellPlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(vertical = EeSpacing.Xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Spacer(modifier = Modifier.size(24.dp))
        Text(
            text = " ",
            style = EeTypography.labelMedium.copy(
                fontSize = 11.sp,
                lineHeight = 16.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.None,
                ),
            ),
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun MenuGridCell(
    item: BrowserMenuItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabled = item.enabled
    Column(
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = EeSpacing.Xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BrowserIcon(
            imageVector = item.icon,
            contentDescription = item.label,
            tint = if (enabled) EeColor.TextPrimary else EeColor.TextMuted.copy(alpha = 0.45f),
            size = 24.dp,
        )
        Text(
            text = item.label,
            style = EeTypography.labelMedium.copy(
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = if (enabled) {
                    EeColor.OnSurfaceVariant
                } else {
                    EeColor.TextMuted.copy(alpha = 0.45f)
                },
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.None,
                ),
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
