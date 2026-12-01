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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.ee.browser.core.security.SslState
import com.ee.browser.core.webview.TabWebState
import com.ee.browser.core.webview.WebViewManager
import com.ee.browser.ui.components.AddressBar
import com.ee.browser.ui.components.BottomToolbar
import com.ee.browser.ui.components.BottomToolbarMode
import com.ee.browser.ui.components.BrowserDialog
import com.ee.browser.ui.components.BrowserMenuAction
import com.ee.browser.ui.components.BrowserMenuDrawer
import com.ee.browser.ui.components.ErrorPage
import com.ee.browser.ui.components.SslDisplayState
import com.ee.browser.ui.components.TabListItem
import com.ee.browser.ui.components.TabSwitcherDrawer
import com.ee.browser.ui.components.WebViewHost
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing

/**
 * Browser chrome + WebView core (phase 3).
 * Navigation goes through [WebViewManager] / BrowserController only.
 */
@Composable
fun BrowserScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var isEditing by remember { mutableStateOf(false) }
    var editText by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var showTabs by remember { mutableStateOf(false) }
    var selectedTabId by remember { mutableStateOf("n1") }
    var tabSeq by remember { mutableIntStateOf(2) }

    val tabs = remember {
        mutableStateListOf(
            TabListItem(id = "n1", title = "主页", isPrivate = false),
        )
    }
    val webStates = remember { mutableStateMapOf<String, TabWebState>() }

    val webViewManager = remember {
        WebViewManager(context) { state ->
            webStates[state.tabId] = state
            val index = tabs.indexOfFirst { it.id == state.tabId }
            if (index >= 0 && state.title.isNotBlank() && !state.isHome) {
                tabs[index] = tabs[index].copy(title = state.title)
            } else if (index >= 0 && state.isHome) {
                tabs[index] = tabs[index].copy(
                    title = if (tabs[index].isPrivate) "无痕标签页" else "主页",
                )
            }
        }
    }

    DisposableEffect(Unit) {
        webViewManager.ensureTab("n1", isPrivate = false)
        webViewManager.setActiveTab("n1")
        onDispose { webViewManager.destroyAll() }
    }

    val currentTab = tabs.find { it.id == selectedTabId }
    val currentState = webStates[selectedTabId]
        ?: TabWebState(tabId = selectedTabId, isPrivate = currentTab?.isPrivate == true)
    val visibleTabs = tabs.map { it.copy(isSelected = it.id == selectedTabId) }
    val activeWebView = if (!currentState.isHome && currentState.errorMessage == null) {
        webViewManager.getWebView(selectedTabId)
            ?: if (currentState.url.isNotBlank()) {
                webViewManager.obtainWebView(selectedTabId, currentTab?.isPrivate == true)
            } else {
                null
            }
    } else {
        webViewManager.getWebView(selectedTabId)?.takeIf { !currentState.isHome && currentState.errorMessage == null }
    }

    fun selectTab(id: String) {
        val tab = tabs.find { it.id == id } ?: return
        selectedTabId = id
        webViewManager.ensureTab(id, tab.isPrivate)
        webViewManager.setActiveTab(id)
        isEditing = false
    }

    fun navigate(raw: String) {
        val tab = tabs.find { it.id == selectedTabId } ?: return
        webViewManager.ensureTab(tab.id, tab.isPrivate)
        webViewManager.setActiveTab(tab.id)
        webViewManager.loadUrl(raw)
        isEditing = false
        showTabs = false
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
        webViewManager.ensureTab(id, private)
        selectedTabId = id
        webViewManager.setActiveTab(id)
        webViewManager.goHome()
        showTabs = false
        isEditing = false
    }

    fun closeTab(id: String) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        tabs.removeAt(index)
        webViewManager.destroyTab(id)
        webStates.remove(id)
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
            title = when {
                currentState.isHome -> if (currentTab?.isPrivate == true) "无痕标签页" else "主页"
                else -> currentState.title.ifBlank { currentState.url }
            },
            url = currentState.url,
            isEditing = isEditing,
            editText = editText,
            sslState = when (currentState.sslState) {
                SslState.Secure -> SslDisplayState.Secure
                SslState.Insecure -> SslDisplayState.Insecure
                SslState.None -> SslDisplayState.None
            },
            isLoading = currentState.isLoading,
            loadingProgress = currentState.progress,
            onStartEdit = {
                isEditing = true
                editText = currentState.url
            },
            onEditTextChange = { editText = it },
            onSubmit = { navigate(it) },
            onCancelEdit = { isEditing = false },
            onReload = { webViewManager.reload() },
            onStopLoading = { webViewManager.stopLoading() },
            onSearchEngineClick = {},
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(EeColor.SurfaceContainerLowest),
        ) {
            when {
                currentState.errorMessage != null -> {
                    ErrorPage(
                        message = currentState.errorMessage.orEmpty(),
                        onRetry = {
                            val url = currentState.url
                            if (url.isNotBlank()) webViewManager.loadUrl(url) else webViewManager.reload()
                        },
                    )
                }
                currentState.isHome -> {
                    HomePage(
                        shortcuts = DefaultHomeShortcuts,
                        onSearchClick = {
                            isEditing = true
                            editText = ""
                        },
                        onShortcutClick = { navigate(it.url) },
                    )
                }
                else -> {
                    val webView = webViewManager.obtainWebView(
                        selectedTabId,
                        currentTab?.isPrivate == true,
                    )
                    WebViewHost(
                        webView = webView,
                        modifier = Modifier.fillMaxSize(),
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
                    tabs.map { it.id }.toList().forEach { id ->
                        webViewManager.destroyTab(id)
                        webStates.remove(id)
                    }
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
                    canGoBack = currentState.canGoBack,
                    canGoForward = currentState.canGoForward,
                    tabCount = tabs.size.coerceAtLeast(1),
                    onBack = {
                        if (!webViewManager.goBack() && !currentState.isHome) {
                            // stay
                        }
                    },
                    onForward = { webViewManager.goForward() },
                    onHome = {
                        showTabs = false
                        webViewManager.setActiveTab(selectedTabId)
                        webViewManager.goHome()
                        isEditing = false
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
