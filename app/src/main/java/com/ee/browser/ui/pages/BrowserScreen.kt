package com.ee.browser.ui.pages

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.ee.browser.ui.components.AddressBar
import com.ee.browser.ui.components.BottomToolbar
import com.ee.browser.ui.components.BottomToolbarMode
import com.ee.browser.ui.components.BrowserDialog
import com.ee.browser.ui.components.BrowserMenuAction
import com.ee.browser.ui.components.BrowserMenuDrawer
import com.ee.browser.ui.components.SslDisplayState
import com.ee.browser.ui.components.TabListItem
import com.ee.browser.ui.components.TabSwitcherDrawer
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

/**
 * Phase-2 browser chrome: AddressBar, shared BottomToolbar, HomePage,
 * menu/tab drawers above toolbar.
 *
 * Tabs: single unified list. 「新建标签」= normal, 「无痕标签」= private.
 * Private tabs must not write history/cache or share cookies (enforced in WebView phase).
 */
@Composable
fun BrowserScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var isEditing by remember { mutableStateOf(false) }
    var editText by remember { mutableStateOf("") }
    var pageTitle by remember { mutableStateOf("主页") }
    var pageUrl by remember { mutableStateOf("") }
    var showHome by remember { mutableStateOf(true) }
    var showMenu by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var showTabs by remember { mutableStateOf(false) }
    var selectedTabId by remember { mutableStateOf("n1") }
    var tabSeq by remember { mutableIntStateOf(5) }

    val tabs = remember {
        mutableStateListOf(
            TabListItem(id = "n1", title = "官方文档 & API 手册 - eebrowser"),
            TabListItem(id = "n2", title = "GitHub Trending: Today's Repositories"),
            TabListItem(id = "n3", title = "少数派 - 高效工作与生活数字消费"),
            TabListItem(
                id = "p4",
                title = "MDN Web Docs: Array.prototype.reduce()",
                isPrivate = true,
            ),
        )
    }

    val visibleTabs = tabs.map { it.copy(isSelected = it.id == selectedTabId) }
    val currentTab = tabs.find { it.id == selectedTabId }
    val isPrivateTab = currentTab?.isPrivate == true

    fun selectTab(id: String) {
        selectedTabId = id
        val tab = tabs.find { it.id == id }
        pageTitle = tab?.title ?: "新标签页"
        showHome = tab?.title == "主页" || tab?.title == "新标签页"
        if (showHome) {
            pageUrl = ""
        } else {
            pageUrl = "https://example.com"
            showHome = false
        }
    }

    fun openUrlHint(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        pageUrl = text
        pageTitle = text
        showHome = false
        isEditing = false
        showTabs = false
        tabs.indexOfFirst { it.id == selectedTabId }.takeIf { it >= 0 }?.let { index ->
            tabs[index] = tabs[index].copy(title = text)
        }
        // Private: no history write (wired in history/WebView phases)
    }

    fun createTab(private: Boolean) {
        val id = if (private) "p${tabSeq++}" else "n${tabSeq++}"
        tabs.add(
            TabListItem(
                id = id,
                title = if (private) "无痕标签页" else "新标签页",
                isPrivate = private,
            ),
        )
        selectedTabId = id
        pageTitle = if (private) "无痕标签页" else "新标签页"
        pageUrl = ""
        showHome = true
        showTabs = false
    }

    fun closeTab(id: String) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        // Private close: clear temp WebView/cookie/cache in privacy phase
        tabs.removeAt(index)
        if (tabs.isEmpty()) {
            createTab(private = false)
            return
        }
        if (selectedTabId == id) {
            selectTab(tabs.last().id)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EeColor.Background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        AddressBar(
            title = pageTitle,
            url = pageUrl,
            isEditing = isEditing,
            editText = editText,
            sslState = when {
                showHome -> SslDisplayState.None
                pageUrl.startsWith("https://") -> SslDisplayState.Secure
                pageUrl.isNotBlank() -> SslDisplayState.Insecure
                else -> SslDisplayState.None
            },
            isLoading = false,
            loadingProgress = 0f,
            onStartEdit = {
                isEditing = true
                editText = pageUrl
            },
            onEditTextChange = { editText = it },
            onSubmit = { openUrlHint(it) },
            onCancelEdit = { isEditing = false },
            onReload = {},
            onStopLoading = {},
            onSearchEngineClick = {},
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(EeColor.SurfaceContainerLowest),
        ) {
            if (showHome) {
                HomePage(
                    shortcuts = DefaultHomeShortcuts,
                    onSearchClick = {
                        isEditing = true
                        editText = ""
                    },
                    onShortcutClick = { openUrlHint(it.url) },
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = buildString {
                            append(pageUrl.ifBlank { pageTitle })
                            if (isPrivateTab) append(" · 无痕")
                        },
                        style = EeTypography.bodyMedium,
                        color = EeColor.TextMuted,
                    )
                }
            }

            TabSwitcherDrawer(
                visible = showTabs,
                tabs = visibleTabs,
                onDismissRequest = { showTabs = false },
                onSelectTab = {
                    selectTab(it)
                    showTabs = false
                },
                onCloseTab = { closeTab(it) },
                onCloseAll = {
                    tabs.clear()
                    createTab(private = false)
                },
                onNewPrivateTab = { createTab(private = true) },
                onNewTab = { createTab(private = false) },
            )

            BrowserMenuDrawer(
                visible = showMenu,
                onDismissRequest = { showMenu = false },
                onAction = { action ->
                    when (action) {
                        BrowserMenuAction.Exit -> showExitConfirm = true
                        else -> Unit
                    }
                },
            )
        }

        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        BottomToolbar(
            mode = if (showMenu) {
                BottomToolbarMode.Menu(
                    onFavorite = { showMenu = false },
                    onShare = { showMenu = false },
                    onNightMode = { showMenu = false },
                    onExit = {
                        showMenu = false
                        showExitConfirm = true
                    },
                    onCloseMenu = { showMenu = false },
                )
            } else {
                BottomToolbarMode.Browse(
                    canGoBack = false,
                    canGoForward = false,
                    tabCount = tabs.size.coerceAtLeast(1),
                    onBack = {},
                    onForward = {},
                    onHome = {
                        showTabs = false
                        showHome = true
                        pageTitle = if (isPrivateTab) "无痕标签页" else "主页"
                        pageUrl = ""
                        isEditing = false
                        tabs.indexOfFirst { it.id == selectedTabId }
                            .takeIf { it >= 0 }
                            ?.let { index ->
                                tabs[index] = tabs[index].copy(
                                    title = if (tabs[index].isPrivate) "无痕标签页" else "主页",
                                )
                            }
                    },
                    onTabs = {
                        showMenu = false
                        showTabs = !showTabs
                    },
                    onMenu = {
                        showTabs = false
                        showMenu = true
                    },
                )
            },
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
        )
    }

    if (showExitConfirm) {
        BrowserDialog(
            title = "退出 EE",
            message = "确定要退出浏览器吗？",
            confirmText = "退出",
            dismissText = "取消",
            confirmDestructive = true,
            onConfirm = {
                showExitConfirm = false
                activity?.finish()
            },
            onDismiss = { showExitConfirm = false },
        )
    }
}
