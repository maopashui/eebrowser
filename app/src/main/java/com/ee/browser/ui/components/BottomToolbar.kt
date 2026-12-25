package com.ee.browser.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

/**
 * Shared browser bottom bar — one layout for browse & menu modes
 * (same height / padding / icon spacing). Icons only, no labels.
 */
sealed interface BottomToolbarMode {
    data class Browse(
        val canGoBack: Boolean,
        val canGoForward: Boolean,
        val tabCount: Int,
        val isPrivateTab: Boolean = false,
        val onBack: () -> Unit,
        val onForward: () -> Unit,
        val onHome: () -> Unit,
        val onHomeLongClick: () -> Unit = {},
        val onTabs: () -> Unit,
        val onTabsLongClick: () -> Unit = {},
        val onMenu: () -> Unit,
    ) : BottomToolbarMode

    data class Menu(
        val isNightMode: Boolean = false,
        val pageActionsEnabled: Boolean = true,
        val onFavorite: () -> Unit,
        val onFavoriteToHome: () -> Unit,
        val onShare: () -> Unit,
        val onNightMode: () -> Unit,
        val onExit: () -> Unit,
        val onCloseMenu: () -> Unit,
    ) : BottomToolbarMode
}

private val LocalToolbarMuted = compositionLocalOf { Color.Unspecified }

@Composable
private fun toolbarMuted(): Color {
    val local = LocalToolbarMuted.current
    return if (local != Color.Unspecified) local else EeColor.TextMuted
}

@Composable
fun BottomToolbar(
    mode: BottomToolbarMode,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
) {
    val barColor = if (containerColor != Color.Unspecified) {
        containerColor
    } else {
        EeColor.SurfaceContainerLowest
    }
    CompositionLocalProvider(LocalToolbarMuted provides contentColor) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(barColor)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(EeSpacing.BottomToolbarHeight)
                    .padding(horizontal = 20.dp)
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (mode) {
                    is BottomToolbarMode.Browse -> BrowseSlots(mode)
                    is BottomToolbarMode.Menu -> MenuSlots(mode)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun androidx.compose.foundation.layout.RowScope.BrowseSlots(mode: BottomToolbarMode.Browse) {
    val str = LocalEeStrings.current
    ToolbarSlot {
        ToolbarIcon(
            imageVector = EeIcons.ArrowBack,
            contentDescription = str.back,
            onClick = mode.onBack,
            enabled = mode.canGoBack,
        )
    }
    ToolbarSlot {
        ToolbarIcon(
            imageVector = EeIcons.ArrowForward,
            contentDescription = str.forward,
            onClick = mode.onForward,
            enabled = mode.canGoForward,
        )
    }
    ToolbarSlot {
        ToolbarMenuButton(
            contentDescription = str.menu,
            onClick = mode.onMenu,
        )
    }
    // Optical height 18.dp — same as back / menu / home glyphs at 24.dp.
    // Private tab: filled gray chip (light/dark tokens) so incognito is obvious at a glance.
    ToolbarSlot {
        val private = mode.isPrivateTab
        val muted = toolbarMuted()
        val badgeStroke = if (private) EeColor.OnPrivateTabBadge else muted
        val badgeContent = if (private) EeColor.OnPrivateTabBadge else muted
        Box(
            modifier = Modifier
                .size(36.dp)
                .combinedClickable(
                    role = Role.Button,
                    onClick = mode.onTabs,
                    onLongClick = mode.onTabsLongClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .height(18.dp)
                    .defaultMinSize(minWidth = 18.dp)
                    .widthIn(max = 28.dp)
                    .then(
                        if (private) {
                            Modifier.background(EeColor.PrivateTabBadge, EeShape.Micro)
                        } else {
                            Modifier
                        },
                    )
                    .border(1.2.dp, badgeStroke, EeShape.Micro)
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mode.tabCount.coerceAtMost(999).toString(),
                    style = EeTypography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = badgeContent,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
    ToolbarSlot {
        Box(
            modifier = Modifier
                .size(36.dp)
                .combinedClickable(
                    role = Role.Button,
                    onClick = mode.onHome,
                    onLongClick = mode.onHomeLongClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            ToolbarHomeGlyph(contentDescription = str.home)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.MenuSlots(mode: BottomToolbarMode.Menu) {
    val str = LocalEeStrings.current
    ToolbarSlot {
        ToolbarIcon(
            imageVector = EeIcons.Share,
            contentDescription = str.share,
            onClick = mode.onShare,
            enabled = mode.pageActionsEnabled,
        )
    }
    ToolbarSlot {
        ToolbarIcon(
            imageVector = if (mode.isNightMode) EeIcons.LightMode else EeIcons.DarkMode,
            contentDescription = if (mode.isNightMode) str.dayMode else str.nightMode,
            onClick = mode.onNightMode,
        )
    }
    ToolbarSlot {
        ToolbarMenuButton(
            contentDescription = str.closeMenu,
            onClick = mode.onCloseMenu,
        )
    }
    ToolbarSlot {
        FavoriteToolbarButton(
            enabled = mode.pageActionsEnabled,
            onFavorite = mode.onFavorite,
            onFavoriteToHome = mode.onFavoriteToHome,
        )
    }
    ToolbarSlot {
        ToolbarIcon(
            imageVector = EeIcons.ExitToApp,
            contentDescription = str.exit,
            onClick = mode.onExit,
            tint = EeColor.Error,
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ToolbarSlot(
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier.weight(1f),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Tap → bookmark; long-press → choose 书签 / 主页.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteToolbarButton(
    enabled: Boolean,
    onFavorite: () -> Unit,
    onFavoriteToHome: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val str = LocalEeStrings.current
    val muted = toolbarMuted()
    val tint = if (enabled) muted else muted.copy(alpha = 0.35f)
    Box {
        Box(
            modifier = Modifier
                .size(36.dp)
                .combinedClickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onFavorite,
                    onLongClick = { menuOpen = true },
                ),
            contentAlignment = Alignment.Center,
        ) {
            BrowserIcon(
                imageVector = EeIcons.StarOutline,
                contentDescription = str.favorite,
                tint = tint,
                size = 24.dp,
            )
        }
        DropdownMenu(
            expanded = menuOpen && enabled,
            onDismissRequest = { menuOpen = false },
            containerColor = EeColor.SurfaceContainerLowest,
        ) {
            DropdownMenuItem(
                text = {
                    Column {
                        Text(
                            str.addBookmark,
                            style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                        )
                        Text(
                            text = str.addBookmarkHint,
                            style = EeTypography.labelSmall.copy(color = EeColor.TextMuted),
                        )
                    }
                },
                onClick = {
                    menuOpen = false
                    onFavorite()
                },
            )
            DropdownMenuItem(
                text = {
                    Column {
                        Text(
                            str.addToHome,
                            style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                        )
                        Text(
                            text = str.addToHomeHint,
                            style = EeTypography.labelSmall.copy(color = EeColor.TextMuted),
                        )
                    }
                },
                onClick = {
                    menuOpen = false
                    onFavoriteToHome()
                },
            )
        }
    }
}

@Composable
private fun ToolbarHomeGlyph(contentDescription: String) {
    Box(contentAlignment = Alignment.Center) {
        BrowserIcon(
            imageVector = EeIcons.HomeRing,
            contentDescription = contentDescription,
            tint = toolbarMuted(),
            size = 24.dp,
        )
        BrowserIcon(
            imageVector = EeIcons.HomeDot,
            contentDescription = null,
            tint = EeColor.HomeDot,
            size = 24.dp,
        )
    }
}

@Composable
private fun ToolbarMenuButton(
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clickable(
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        BrowserIcon(
            imageVector = EeIcons.MenuOuter,
            contentDescription = contentDescription,
            tint = toolbarMuted(),
            size = 24.dp,
        )
        BrowserIcon(
            imageVector = EeIcons.MenuMid,
            contentDescription = null,
            tint = EeColor.MenuMid,
            size = 24.dp,
        )
    }
}

@Composable
private fun ToolbarIcon(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
) {
    val muted = toolbarMuted()
    val resolvedTint = if (tint != Color.Unspecified) {
        tint
    } else if (enabled) {
        muted
    } else {
        muted.copy(alpha = 0.35f)
    }
    BrowserIconButton(
        imageVector = imageVector,
        contentDescription = contentDescription,
        onClick = onClick,
        enabled = enabled,
        tint = resolvedTint,
        iconSize = 24.dp,
    )
}
