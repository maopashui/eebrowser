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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

/**
 * Shared browser bottom bar — one layout for browse & menu modes
 * (same height / padding / icon spacing). Icons only, no labels.
 */
sealed interface BottomToolbarMode {
    data class Browse(
        val canGoBack: Boolean,
        val canGoForward: Boolean,
        val tabCount: Int,
        val onBack: () -> Unit,
        val onForward: () -> Unit,
        val onHome: () -> Unit,
        val onTabs: () -> Unit,
        val onMenu: () -> Unit,
    ) : BottomToolbarMode

    data class Menu(
        val isNightMode: Boolean = false,
        val onFavorite: () -> Unit,
        val onFavoriteToHome: () -> Unit,
        val onShare: () -> Unit,
        val onNightMode: () -> Unit,
        val onExit: () -> Unit,
        val onCloseMenu: () -> Unit,
    ) : BottomToolbarMode
}

@Composable
fun BottomToolbar(
    mode: BottomToolbarMode,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(EeSpacing.BottomToolbarHeight)
            .background(EeColor.SurfaceContainerLowest)
            .padding(horizontal = EeSpacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        when (mode) {
            is BottomToolbarMode.Browse -> BrowseSlots(mode)
            is BottomToolbarMode.Menu -> MenuSlots(mode)
        }
    }
}

@Composable
private fun BrowseSlots(mode: BottomToolbarMode.Browse) {
    ToolbarIcon(
        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
        contentDescription = "后退",
        onClick = mode.onBack,
        enabled = mode.canGoBack,
    )
    ToolbarIcon(
        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
        contentDescription = "前进",
        onClick = mode.onForward,
        enabled = mode.canGoForward,
    )
    ToolbarIcon(
        imageVector = Icons.Outlined.Home,
        contentDescription = "主页",
        onClick = mode.onHome,
    )
    // Match other toolbar icons: 22dp visual height inside 36dp hit target.
    Box(
        modifier = Modifier
            .size(36.dp)
            .clickable(role = Role.Button, onClick = mode.onTabs),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(18.dp)
                .defaultMinSize(minWidth = 18.dp)
                .widthIn(max = 28.dp)
                .border(EeSpacing.Hairline, EeColor.TextPrimary, EeShape.Micro)
                .padding(horizontal = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = mode.tabCount.coerceAtMost(999).toString(),
                style = EeTypography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    color = EeColor.TextPrimary,
                ),
                maxLines = 1,
            )
        }
    }
    ToolbarIcon(
        imageVector = Icons.Outlined.Menu,
        contentDescription = "菜单",
        onClick = mode.onMenu,
    )
}

@Composable
private fun MenuSlots(mode: BottomToolbarMode.Menu) {
    FavoriteToolbarButton(
        onFavorite = mode.onFavorite,
        onFavoriteToHome = mode.onFavoriteToHome,
    )
    ToolbarIcon(
        imageVector = Icons.Outlined.Share,
        contentDescription = "分享",
        onClick = mode.onShare,
    )
    ToolbarIcon(
        imageVector = if (mode.isNightMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
        contentDescription = if (mode.isNightMode) "日间模式" else "夜间模式",
        onClick = mode.onNightMode,
    )
    ToolbarIcon(
        imageVector = Icons.AutoMirrored.Outlined.ExitToApp,
        contentDescription = "退出",
        onClick = mode.onExit,
        tint = EeColor.Error,
    )
    ToolbarIcon(
        imageVector = Icons.Outlined.Menu,
        contentDescription = "关闭菜单",
        onClick = mode.onCloseMenu,
    )
}

/**
 * Tap → bookmark; long-press → choose 书签 / 主页.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteToolbarButton(
    onFavorite: () -> Unit,
    onFavoriteToHome: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier
                .size(36.dp)
                .combinedClickable(
                    role = Role.Button,
                    onClick = onFavorite,
                    onLongClick = { menuOpen = true },
                ),
            contentAlignment = Alignment.Center,
        ) {
            BrowserIcon(
                imageVector = Icons.Outlined.StarOutline,
                contentDescription = "收藏",
                tint = EeColor.TextPrimary,
                size = 22.dp,
            )
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            DropdownMenuItem(
                text = {
                    Column {
                        Text("添加书签", style = EeTypography.bodyMedium)
                        Text(
                            text = "点按也可快速收藏",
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
                        Text("添加到主页", style = EeTypography.bodyMedium)
                        Text(
                            text = "显示在主页快捷栏",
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
private fun ToolbarIcon(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = if (enabled) EeColor.TextPrimary else EeColor.TextMuted.copy(alpha = 0.4f),
) {
    BrowserIconButton(
        imageVector = imageVector,
        contentDescription = contentDescription,
        onClick = onClick,
        enabled = enabled,
        tint = tint,
    )
}
