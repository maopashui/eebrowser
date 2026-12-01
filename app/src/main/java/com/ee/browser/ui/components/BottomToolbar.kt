package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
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
    // Same visual height as toolbar icons (22dp); width grows for up to 3 digits.
    Box(
        modifier = Modifier
            .height(36.dp)
            .widthIn(min = 36.dp)
            .clickable(role = Role.Button, onClick = mode.onTabs)
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(22.dp)
                .defaultMinSize(minWidth = 22.dp)
                .border(EeSpacing.Hairline, EeColor.TextPrimary, EeShape.Micro)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = mode.tabCount.coerceAtMost(999).toString(),
                style = EeTypography.labelMedium.copy(color = EeColor.TextPrimary),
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
    ToolbarIcon(
        imageVector = Icons.Outlined.StarOutline,
        contentDescription = "收藏",
        onClick = mode.onFavorite,
    )
    ToolbarIcon(
        imageVector = Icons.Outlined.Share,
        contentDescription = "分享",
        onClick = mode.onShare,
    )
    // Show target appearance: night on → sun (“日间”); night off → moon (“夜间”).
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
