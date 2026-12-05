package com.ee.browser.ui.pages

import android.app.Activity
import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ee.browser.core.security.SslState
import com.ee.browser.core.webview.TabWebState
import com.ee.browser.core.webview.WebContextMenu
import com.ee.browser.core.webview.WebViewManager
import com.ee.browser.data.db.EeDatabase
import com.ee.browser.data.preferences.BrowserSettings
import com.ee.browser.data.preferences.BrowserSettingsStore
import com.ee.browser.data.preferences.TabSnapshotStore
import com.ee.browser.feature.adblock.AdBlockEngine
import com.ee.browser.feature.bookmark.BookmarkRepository
import com.ee.browser.feature.bookmark.glyphForTitle
import com.ee.browser.feature.download.DownloadCoordinator
import com.ee.browser.feature.download.DownloadRepository
import com.ee.browser.feature.history.HistoryRepository
import com.ee.browser.feature.night.NightModeController
import com.ee.browser.feature.privacy.BrowsingDataCleaner
import com.ee.browser.feature.privacy.PrivacySessionManager
import com.ee.browser.feature.tabs.TabManager
import com.ee.browser.feature.ua.UaManager
import com.ee.browser.feature.ua.UaMode
import com.ee.browser.ui.components.AddressBar
import com.ee.browser.ui.components.BottomToolbar
import com.ee.browser.ui.components.BottomToolbarMode
import com.ee.browser.ui.components.BrowserDialog
import com.ee.browser.ui.components.DownloadConfirmDialog
import com.ee.browser.ui.components.PendingDownload
import com.ee.browser.ui.components.BrowserMenuAction
import com.ee.browser.ui.components.BrowserMenuDrawer
import com.ee.browser.ui.components.ErrorPage
import com.ee.browser.ui.components.ExternalAppSheet
import com.ee.browser.ui.components.SslDisplayState
import com.ee.browser.ui.components.TabListItem
import com.ee.browser.ui.components.TabSwitcherDrawer
import com.ee.browser.ui.components.WebContextMenuSheet
import com.ee.browser.ui.components.WebViewHost
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeStr
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class OverlayPanel {
    None,
    Library,
    Downloads,
    Settings,
}

private const val TAB_SNAPSHOT_DEBOUNCE_MS = 450L
private const val HISTORY_RECORD_DEBOUNCE_MS = 350L

@Composable
fun BrowserScreen(
    modifier: Modifier = Modifier,
    externalUrl: String? = null,
    onExternalUrlConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val settingsStore = remember { BrowserSettingsStore(context) }
    val settings by settingsStore.settings.collectAsState(initial = BrowserSettings())

    EeTheme(
        darkTheme = settings.uiNightMode,
        language = settings.language,
    ) {
        BrowserScreenContent(
            modifier = modifier,
            settings = settings,
            settingsStore = settingsStore,
            externalUrl = externalUrl,
            onExternalUrlConsumed = onExternalUrlConsumed,
        )
    }
}

@Composable
private fun BrowserScreenContent(
    modifier: Modifier,
    settings: BrowserSettings,
    settingsStore: BrowserSettingsStore,
    externalUrl: String?,
    onExternalUrlConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    var isEditing by remember { mutableStateOf(false) }
    var editText by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var showTabs by remember { mutableStateOf(false) }
    var tabsReady by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf(OverlayPanel.None) }
    var libraryTab by remember { mutableStateOf(LibraryTab.Bookmarks) }
    var showSearchPicker by remember { mutableStateOf(false) }
    var pendingDownload by remember { mutableStateOf<PendingDownload?>(null) }
    var contextMenu by remember { mutableStateOf<WebContextMenu?>(null) }
    var isDefaultBrowser by remember { mutableStateOf(false) }
    var cacheSizeLabel by remember { mutableStateOf("…") }

    val db = remember { EeDatabase.get(context) }
    val bookmarkRepository = remember { BookmarkRepository(db.bookmarkDao()) }
    val historyRepository = remember { HistoryRepository(db.historyDao()) }
    val downloadRepository = remember { DownloadRepository(db.downloadDao()) }
    val uaManager = remember { UaManager(context) }
    val adBlockEngine = remember { AdBlockEngine(context) }
    val nightModeController = remember { NightModeController() }
    val tabManager = remember { TabManager() }
    val tabSnapshotStore = remember { TabSnapshotStore(context) }
    val webStates = remember { mutableStateMapOf<String, TabWebState>() }

    val downloadCoordinator = remember {
        DownloadCoordinator(context, downloadRepository, scope)
    }

    val webViewManager = remember {
        WebViewManager(
            context = context,
            onStateChanged = { state ->
                webStates[state.tabId] = state
                val title = when {
                    state.isHome -> null
                    state.title.isNotBlank() -> state.title
                    else -> null
                }
                tabManager.updateMeta(
                    id = state.tabId,
                    title = when {
                        state.isHome -> {
                            val private =
                                tabManager.tabs.value.find { it.id == state.tabId }?.isPrivate == true
                            if (private) "无痕标签页" else "主页"
                        }
                        else -> title
                    },
                    url = state.url,
                    isHome = state.isHome,
                )
            },
            uaManager = uaManager,
            adBlockEngine = adBlockEngine,
            nightModeController = nightModeController,
        )
    }
    val privacySessionManager = remember { PrivacySessionManager(webViewManager) }
    val browsingDataCleaner = remember {
        BrowsingDataCleaner(context, webViewManager, historyRepository)
    }

    fun refreshDefaultBrowserState() {
        isDefaultBrowser = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager?.isRoleHeld(RoleManager.ROLE_BROWSER) == true
        } else {
            false
        }
    }

    val defaultBrowserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshDefaultBrowserState()
    }

    fun requestDefaultBrowser() {
        refreshDefaultBrowserState()
        if (isDefaultBrowser) {
            Toast.makeText(context, EeStr.value.defaultBrowserAlready, Toast.LENGTH_SHORT).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)
            ) {
                defaultBrowserLauncher.launch(
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER),
                )
                return
            }
        }
        val settingsIntent = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(settingsIntent) }
            .onFailure {
                Toast.makeText(context, EeStr.value.defaultBrowserOpenSettings, Toast.LENGTH_SHORT).show()
            }
    }

    suspend fun exitApp() {
        tabSnapshotStore.save(tabManager.snapshotSession())
        if (settings.hasClearOnExit) {
            browsingDataCleaner.clearSelected(
                history = settings.clearOnExitHistory,
                cache = settings.clearOnExitCache,
                passwords = settings.clearOnExitPasswords,
                cookies = settings.clearOnExitCookies,
            )
        }
        activity?.finish()
    }

    fun refreshCacheSize() {
        scope.launch {
            val bytes = browsingDataCleaner.measureCacheBytes()
            cacheSizeLabel = browsingDataCleaner.formatCacheSize(bytes)
        }
    }

    LaunchedEffect(Unit) {
        refreshDefaultBrowserState()
        refreshCacheSize()
    }

    LaunchedEffect(settings.pageNightMode) {
        nightModeController.pageNightEnabled = settings.pageNightMode
        webViewManager.reapplyPageNightToAll()
    }
    LaunchedEffect(settings.adBlockEnabled) {
        adBlockEngine.enabled = settings.adBlockEnabled
        if (settings.adBlockEnabled) adBlockEngine.ensureLoaded()
    }

    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    fun exitFullscreen() {
        val cb = fullscreenCallback
        fullscreenView = null
        fullscreenCallback = null
        cb?.onCustomViewHidden()
    }

    DisposableEffect(fullscreenView) {
        val activity = context as? Activity
        val window = activity?.window
        if (activity != null && window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (fullscreenView != null) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {
            if (fullscreenView != null && activity != null && window != null) {
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    var pendingExternalUri by remember { mutableStateOf<Uri?>(null) }
    val externalAppPrefs = remember(context) {
        context.getSharedPreferences("ee_external_app_prefs", Context.MODE_PRIVATE)
    }

    fun externalAppKey(uri: Uri): String {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "intent") {
            val pkg = runCatching {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).`package`
            }.getOrNull()
            if (!pkg.isNullOrBlank()) return "pkg:$pkg"
        }
        return "scheme:$scheme"
    }

    fun externalAppLabel(uri: Uri): String {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "intent") {
            val pkg = runCatching {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).`package`
            }.getOrNull()
            if (!pkg.isNullOrBlank()) return pkg
        }
        return scheme.ifBlank { uri.toString().take(32) }
    }

    fun launchExternalUri(uri: Uri) {
        val raw = uri.toString()
        val scheme = uri.scheme?.lowercase().orEmpty()
        val hostActivity = context as? Activity
        val opened = runCatching {
            val intent = if (scheme == "intent") {
                Intent.parseUri(raw, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                }
            } else {
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            }
            if (hostActivity != null) {
                hostActivity.startActivity(intent)
            } else {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            true
        }.getOrDefault(false)
        if (!opened) {
            val fallback = if (scheme == "intent") {
                runCatching {
                    Intent.parseUri(raw, Intent.URI_INTENT_SCHEME)
                        .getStringExtra("browser_fallback_url")
                }.getOrNull()
            } else {
                null
            }
            if (!fallback.isNullOrBlank()) {
                webViewManager.loadUrl(fallback, settings.searchEngine.queryTemplate)
            } else {
                Toast.makeText(context, EeStr.value.noAppForLink, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        webViewManager.onEnterFullscreen = { view, callback ->
            fullscreenCallback?.onCustomViewHidden()
            fullscreenView = view
            fullscreenCallback = callback
        }
        webViewManager.onExitFullscreen = {
            fullscreenView = null
            fullscreenCallback = null
        }
        webViewManager.onExternalUri = { uri ->
            when (externalAppPrefs.getString(externalAppKey(uri), null)) {
                "allow" -> launchExternalUri(uri)
                "deny" -> Unit
                else -> pendingExternalUri = uri
            }
        }
        webViewManager.onDownloadRequested = { url, ua, disposition, mime, length ->
            pendingDownload = PendingDownload(
                url = url,
                userAgent = ua,
                contentDisposition = disposition,
                mimeType = mime,
                contentLength = length,
                suggestedFileName = downloadCoordinator.guessFileName(url, disposition, mime),
            )
        }
        webViewManager.onContextMenu = { menu ->
            contextMenu = menu
        }
        downloadCoordinator.refreshAll()
        adBlockEngine.ensureLoaded()
    }

    val tabs by tabManager.tabs.collectAsState()
    val selectedTabId by tabManager.activeTabId.collectAsState()
    val searchEngine = settings.searchEngine
    val shortcuts by bookmarkRepository.shortcuts.collectAsState(initial = emptyList())

    // Only subscribe to heavy Room lists while their panels are open.
    var bookmarks by remember { mutableStateOf(emptyList<com.ee.browser.data.db.entity.BookmarkEntity>()) }
    var history by remember { mutableStateOf(emptyList<com.ee.browser.data.db.entity.HistoryEntity>()) }
    var downloads by remember { mutableStateOf(emptyList<com.ee.browser.data.db.entity.DownloadEntity>()) }

    LaunchedEffect(overlay) {
        when (overlay) {
            OverlayPanel.Library -> {
                launch { bookmarkRepository.bookmarks.collect { bookmarks = it } }
                launch { historyRepository.entries.collect { history = it } }
            }
            OverlayPanel.Downloads -> {
                downloadRepository.downloads.collect { downloads = it }
            }
            OverlayPanel.Settings -> refreshCacheSize()
            else -> Unit
        }
    }

    val desktopUaSignature = remember(tabs) {
        tabs.joinToString(separator = ",") { "${it.id}:${it.useDesktopUa}" }
    }
    LaunchedEffect(settings.uaMode, settings.customUa, desktopUaSignature) {
        uaManager.update(settings.uaMode, settings.customUa)
        webViewManager.reapplyUserAgents(tabs.associate { it.id to it.useDesktopUa })
    }

    val currentTab = tabs.find { it.id == selectedTabId }
    val currentState = webStates[selectedTabId]
        ?: TabWebState(tabId = selectedTabId, isPrivate = currentTab?.isPrivate == true)
    val visibleTabs = remember(tabs, selectedTabId) {
        tabs.map {
            TabListItem(
                id = it.id,
                title = it.title,
                isPrivate = it.isPrivate,
                isSelected = it.id == selectedTabId,
            )
        }
    }
    val homeShortcuts = remember(shortcuts) {
        shortcuts.map {
            ShortcutBookmark(
                id = it.id.toString(),
                title = it.title,
                url = it.url,
                glyph = glyphForTitle(it.title),
            )
        }
    }

    LaunchedEffect(Unit) {
        val session = tabSnapshotStore.session.first()
        if (session.tabs.isNotEmpty()) {
            tabManager.replaceAll(session)
        }
        webViewManager.reapplyUserAgents(
            tabManager.tabs.value.associate { it.id to it.useDesktopUa },
        )
        val active = tabManager.activeTab
        if (active != null) {
            webViewManager.ensureTab(active.id, active.isPrivate)
            webViewManager.setActiveTab(active.id)
            if (!active.isHome && active.url.isNotBlank()) {
                webViewManager.obtainWebView(
                    tabId = active.id,
                    isPrivate = active.isPrivate,
                    useDesktopUa = active.useDesktopUa,
                )
                webViewManager.loadUrl(active.url, searchEngine.queryTemplate)
            }
        }
        tabsReady = true
    }

    LaunchedEffect(externalUrl, tabsReady) {
        val url = externalUrl?.trim().orEmpty()
        if (!tabsReady || url.isBlank()) return@LaunchedEffect
        onExternalUrlConsumed()
        val tab = tabManager.activeTab
        if (tab != null) {
            webViewManager.ensureTab(tab.id, tab.isPrivate)
            webViewManager.setActiveTab(tab.id)
            webViewManager.loadUrl(url, settings.searchEngine.queryTemplate)
        }
        isEditing = false
        showTabs = false
        overlay = OverlayPanel.None
    }

    // Debounce session persistence — title ticks should not hammer DataStore.
    LaunchedEffect(tabs, selectedTabId, tabsReady) {
        if (!tabsReady) return@LaunchedEffect
        delay(TAB_SNAPSHOT_DEBOUNCE_MS)
        tabSnapshotStore.save(tabManager.snapshotSession())
    }

    LaunchedEffect(
        currentState.url,
        currentState.title,
        currentState.isLoading,
        currentState.isHome,
        currentTab?.isPrivate,
    ) {
        if (!tabsReady) return@LaunchedEffect
        if (currentTab?.isPrivate == true) return@LaunchedEffect
        if (currentState.isHome || currentState.isLoading) return@LaunchedEffect
        if (currentState.url.isBlank()) return@LaunchedEffect
        delay(HISTORY_RECORD_DEBOUNCE_MS)
        historyRepository.record(
            title = currentState.title.ifBlank { currentState.url },
            url = currentState.url,
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, webViewManager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    webViewManager.onHostPaused()
                    if (tabsReady) {
                        scope.launch { tabSnapshotStore.save(tabManager.snapshotSession()) }
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    webViewManager.onHostResumed()
                    refreshDefaultBrowserState()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webViewManager.destroyAll()
        }
    }

    fun disposeTabResources(id: String, isPrivate: Boolean) {
        if (isPrivate) {
            privacySessionManager.onPrivateTabClosed(id)
        } else {
            webViewManager.destroyTab(id)
        }
        webStates.remove(id)
    }

    fun selectTab(id: String) {
        val tab = tabManager.select(id) ?: return
        webViewManager.ensureTab(tab.id, tab.isPrivate)
        webViewManager.setActiveTab(tab.id)
        if (!tab.isHome && tab.url.isNotBlank() && webViewManager.getWebView(tab.id) == null) {
            webViewManager.loadUrl(tab.url, searchEngine.queryTemplate)
        }
        isEditing = false
    }

    fun navigate(raw: String) {
        val tab = tabManager.activeTab ?: return
        webViewManager.ensureTab(tab.id, tab.isPrivate)
        webViewManager.setActiveTab(tab.id)
        webViewManager.loadUrl(raw, searchEngine.queryTemplate)
        isEditing = false
        showTabs = false
        overlay = OverlayPanel.None
    }

    fun createTab(private: Boolean) {
        val result = tabManager.create(
            private = private,
            useDesktopUa = settings.uaMode == UaMode.Desktop,
        )
        result.evictedIds.forEach { (id, wasPrivate) ->
            disposeTabResources(id, wasPrivate)
        }
        webViewManager.ensureTab(result.tab.id, result.tab.isPrivate)
        webViewManager.setActiveTab(result.tab.id)
        webViewManager.goHome()
        showTabs = false
        isEditing = false
    }

    fun toggleCurrentTabDesktopUa() {
        val tabId = selectedTabId
        val next = tabManager.toggleDesktopUa(tabId) ?: return
        webViewManager.ensureTab(tabId, currentTab?.isPrivate == true)
        webViewManager.setActiveTab(tabId)
        // Ensure WebView exists so UA can be applied even from home.
        webViewManager.obtainWebView(
            tabId = tabId,
            isPrivate = currentTab?.isPrivate == true,
            useDesktopUa = next,
        )
        webViewManager.applyUserAgent(tabId, next)
        val state = webStates[tabId]
        if (state != null && !state.isHome && state.url.isNotBlank()) {
            webViewManager.reload()
        }
        Toast.makeText(
            context,
            if (next) "当前标签：桌面版" else "当前标签：手机版",
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun closeTab(id: String) {
        val closed = tabManager.close(id)
        closed.forEach { (closedId, isPrivate) ->
            disposeTabResources(closedId, isPrivate)
        }
        val active = tabManager.activeTab ?: return
        webViewManager.ensureTab(active.id, active.isPrivate)
        webViewManager.setActiveTab(active.id)
    }

    fun closeAllTabs() {
        val closed = tabManager.closeAll()
        closed.forEach { (closedId, isPrivate) ->
            disposeTabResources(closedId, isPrivate)
        }
        val active = tabManager.activeTab ?: return
        webViewManager.ensureTab(active.id, active.isPrivate)
        webViewManager.setActiveTab(active.id)
        webViewManager.goHome()
    }

    fun addFavorite(asShortcut: Boolean = false) {
        val url = currentState.url
        if (url.isBlank() || currentState.isHome) {
            Toast.makeText(context, "当前页无法收藏", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            bookmarkRepository.addOrUpdate(
                title = currentState.title.ifBlank { url },
                url = url,
                asShortcut = asShortcut,
            )
            Toast.makeText(
                context,
                if (asShortcut) "已添加到主页" else "已添加书签",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun shareText(url: String, title: String = "") {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) {
            Toast.makeText(context, EeStr.value.cannotShare, Toast.LENGTH_SHORT).show()
            return
        }
        val cleanTitle = title.trim()
        val shareBody = if (cleanTitle.isNotBlank() && cleanTitle != cleanUrl) {
            "$cleanTitle\n$cleanUrl"
        } else {
            cleanUrl
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            addCategory(Intent.CATEGORY_DEFAULT)
            putExtra(Intent.EXTRA_TEXT, shareBody)
            if (cleanTitle.isNotBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, cleanTitle)
            }
            clipData = ClipData.newPlainText(cleanTitle.ifBlank { cleanUrl }, shareBody)
        }
        val chooser = Intent.createChooser(send, EeStr.value.share).apply {
            if (cleanTitle.isNotBlank()) {
                putExtra(Intent.EXTRA_TITLE, cleanTitle)
            }
        }
        val hostActivity = context as? Activity
        if (hostActivity != null) {
            hostActivity.startActivity(chooser)
        } else {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    fun shareCurrent() {
        shareText(currentState.url, currentState.title)
    }

    fun copyToClipboard(label: String, value: String, toast: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, toast, Toast.LENGTH_SHORT).show()
    }

    var lastBackPressAt by remember { mutableStateOf(0L) }
    var topBarCollapsePx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val topBarHeightPx = remember(density) {
        with(density) { (EeSpacing.OmniboxHeight + EeSpacing.ThinBorder).toPx() }
    }

    LaunchedEffect(selectedTabId, currentState.isHome) {
        topBarCollapsePx = 0f
    }

    BackHandler {
        when {
            fullscreenView != null -> exitFullscreen()
            contextMenu != null -> contextMenu = null
            pendingExternalUri != null -> pendingExternalUri = null
            pendingDownload != null -> pendingDownload = null
            showSearchPicker -> showSearchPicker = false
            showExitConfirm -> showExitConfirm = false
            showMenu -> showMenu = false
            showTabs -> showTabs = false
            isEditing -> isEditing = false
            overlay != OverlayPanel.None -> overlay = OverlayPanel.None
            webViewManager.goBack() -> Unit
            !currentState.isHome -> webViewManager.goHome(allowReturnToPage = false)
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressAt <= 2000L) {
                    scope.launch { exitApp() }
                } else {
                    lastBackPressAt = now
                    Toast.makeText(context, EeStr.value.pressAgainToExit, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EeColor.Background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (overlay == OverlayPanel.None) {
                        EeColor.SurfaceContainerLowest
                    } else {
                        EeColor.Background
                    },
                )
                .windowInsetsPadding(WindowInsets.statusBars),
        )

        // Home keeps a normal in-flow address bar (no collapse).
        if (overlay == OverlayPanel.None && currentState.isHome) {
            AddressBar(
                title = "",
                url = currentState.url,
                isEditing = isEditing,
                editText = editText,
                sslState = SslDisplayState.None,
                isLoading = false,
                loadingProgress = 0f,
                isHomePage = true,
                onStartEdit = {
                    isEditing = true
                    editText = ""
                },
                onEditTextChange = { editText = it },
                onSubmit = { navigate(it) },
                onCancelEdit = { isEditing = false },
                onReload = { webViewManager.reload() },
                onStopLoading = { webViewManager.stopLoading() },
                onSearchEngineClick = { showSearchPicker = true },
            )
            HorizontalDivider(thickness = EeSpacing.ThinBorder, color = EeColor.Hairline)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .background(EeColor.SurfaceContainerLowest),
        ) {
            val forceExpanded = isEditing || currentState.isHome
            val collapsePx = if (forceExpanded) 0f else topBarCollapsePx.coerceIn(0f, topBarHeightPx)
            when (overlay) {
                OverlayPanel.Library -> {
                    BookmarksHistoryPanel(
                        tab = libraryTab,
                        bookmarks = bookmarks,
                        history = history,
                        onTabChange = { libraryTab = it },
                        onClose = { overlay = OverlayPanel.None },
                        onOpenUrl = { navigate(it) },
                        onDeleteBookmark = { id ->
                            scope.launch { bookmarkRepository.delete(id) }
                        },
                        onToggleShortcut = { id, enabled ->
                            scope.launch { bookmarkRepository.setShortcut(id, enabled) }
                        },
                        onEditBookmark = { id, title, url ->
                            scope.launch { bookmarkRepository.update(id, title, url) }
                        },
                        onDeleteHistory = { id ->
                            scope.launch { historyRepository.delete(id) }
                        },
                        onClearHistory = {
                            scope.launch { historyRepository.clear() }
                        },
                    )
                }
                OverlayPanel.Downloads -> {
                    DownloadsPanel(
                        downloads = downloads,
                        onClose = { overlay = OverlayPanel.None },
                        onOpen = { item ->
                            val ok = downloadCoordinator.openFile(context, item)
                            if (!ok) {
                                Toast.makeText(context, EeStr.value.cannotOpenFile, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onInstallApk = { item ->
                            val ok = downloadCoordinator.installApk(context, item)
                            if (!ok) {
                                Toast.makeText(context, EeStr.value.cannotOpenFile, Toast.LENGTH_SHORT).show()
                            } else if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                !context.packageManager.canRequestPackageInstalls()
                            ) {
                                Toast.makeText(
                                    context,
                                    EeStr.value.apkInstallNeedPermission,
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        },
                        isApk = { item -> downloadCoordinator.isApk(item) },
                        onCancel = { systemId -> downloadCoordinator.cancel(systemId) },
                        onRedownload = { item ->
                            downloadCoordinator.enqueue(
                                url = item.url,
                                userAgent = null,
                                contentDisposition = null,
                                mimeType = item.mimeType.ifBlank { null },
                                contentLength = -1L,
                                customFileName = item.fileName,
                            )
                            Toast.makeText(context, "已重新开始下载", Toast.LENGTH_SHORT).show()
                        },
                        onCopyUrl = { item ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("download_url", item.url))
                            Toast.makeText(context, "已复制链接", Toast.LENGTH_SHORT).show()
                        },
                        onShare = { item ->
                            val ok = downloadCoordinator.shareFile(context, item)
                            if (!ok) {
                                Toast.makeText(context, "文件不存在，无法分享", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onRename = { item, newName ->
                            scope.launch {
                                downloadCoordinator.renameFile(item, newName)
                                Toast.makeText(context, "已重命名", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDeleteFile = { item ->
                            scope.launch {
                                downloadCoordinator.deleteFileAndRecord(item)
                                Toast.makeText(context, "已删除文件", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onBatchDelete = { items ->
                            scope.launch {
                                items.forEach { downloadCoordinator.deleteFileAndRecord(it) }
                                Toast.makeText(context, "已删除 ${items.size} 项", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onNewDownload = { url, fileName ->
                            downloadCoordinator.enqueue(
                                url = url,
                                userAgent = null,
                                contentDisposition = null,
                                mimeType = null,
                                contentLength = -1L,
                                customFileName = fileName.ifBlank { null },
                            )
                            Toast.makeText(context, "已开始下载", Toast.LENGTH_SHORT).show()
                        },
                        onClear = {
                            scope.launch { downloadRepository.clear() }
                        },
                    )
                }
                OverlayPanel.Settings -> {
                    SettingsPanel(
                        settings = settings,
                        adRuleCount = adBlockEngine.ruleCount(),
                        isDefaultBrowser = isDefaultBrowser,
                        cacheSizeLabel = cacheSizeLabel,
                        onBack = { overlay = OverlayPanel.None },
                        onLanguage = { lang ->
                            scope.launch { settingsStore.setLanguage(lang) }
                        },
                        onUaMode = { mode ->
                            scope.launch {
                                settingsStore.setUaMode(mode)
                                Toast.makeText(context, "UA：${mode.label}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onCustomUa = { value ->
                            scope.launch { settingsStore.setCustomUa(value) }
                        },
                        onAdBlock = { enabled ->
                            scope.launch {
                                settingsStore.setAdBlockEnabled(enabled)
                                Toast.makeText(
                                    context,
                                    if (enabled) "广告过滤已开启" else "广告过滤已关闭",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        onReloadAdRules = {
                            adBlockEngine.reloadRules()
                            Toast.makeText(
                                context,
                                "已加载 ${adBlockEngine.ruleCount()} 条规则",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onClearCache = {
                            scope.launch {
                                browsingDataCleaner.clearCache()
                                refreshCacheSize()
                                Toast.makeText(
                                    context,
                                    EeStr.value.clearCacheDone,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        onRefreshCacheSize = { refreshCacheSize() },
                        onClearOnExitHistory = { enabled ->
                            scope.launch { settingsStore.setClearOnExitHistory(enabled) }
                        },
                        onClearOnExitCache = { enabled ->
                            scope.launch { settingsStore.setClearOnExitCache(enabled) }
                        },
                        onClearOnExitPasswords = { enabled ->
                            scope.launch { settingsStore.setClearOnExitPasswords(enabled) }
                        },
                        onClearOnExitCookies = { enabled ->
                            scope.launch { settingsStore.setClearOnExitCookies(enabled) }
                        },
                        onSetDefaultBrowser = { requestDefaultBrowser() },
                    )
                }
                OverlayPanel.None -> {
                    when {
                        currentState.errorMessage != null -> {
                            ErrorPage(
                                message = currentState.errorMessage.orEmpty(),
                                url = currentState.url,
                                onGoHome = { webViewManager.goHome() },
                                onRetry = {
                                    val url = currentState.url
                                    if (url.isNotBlank()) {
                                        webViewManager.loadUrl(url, searchEngine.queryTemplate)
                                    } else {
                                        webViewManager.reload()
                                    }
                                },
                            )
                        }
                        currentState.isHome -> {
                            HomePage(
                                shortcuts = homeShortcuts,
                                onSubmitSearch = { navigate(it) },
                                onShortcutClick = { navigate(it.url) },
                                onShortcutEdit = { item, title, url ->
                                    val id = item.id.toLongOrNull() ?: return@HomePage
                                    scope.launch {
                                        bookmarkRepository.update(id, title, url)
                                    }
                                },
                                onShortcutDelete = { item ->
                                    val id = item.id.toLongOrNull() ?: return@HomePage
                                    scope.launch { bookmarkRepository.setShortcut(id, false) }
                                },
                                onShortcutReorder = { orderedIds ->
                                    scope.launch { bookmarkRepository.reorderShortcuts(orderedIds) }
                                },
                            )
                        }
                        else -> {
                            val webView = webViewManager.obtainWebView(
                                tabId = selectedTabId,
                                isPrivate = currentTab?.isPrivate == true,
                                useDesktopUa = currentTab?.useDesktopUa == true,
                            )
                            Box(modifier = Modifier.fillMaxSize()) {
                                WebViewHost(
                                    webView = webView,
                                    barHeightPx = topBarHeightPx,
                                    topBarCollapsePx = collapsePx,
                                    onTopBarCollapsePx = { topBarCollapsePx = it },
                                    onSwipeBack = {
                                        if (webViewManager.goBack()) {
                                            true
                                        } else if (!currentState.isHome) {
                                            webViewManager.goHome(allowReturnToPage = false)
                                            true
                                        } else {
                                            false
                                        }
                                    },
                                    onSwipeForward = { webViewManager.goForward() },
                                    onPullRefresh = { webViewManager.reload() },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (currentState.awaitingFirstPaint) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(EeColor.Background),
                                    )
                                }
                            }
                        }
                    }

                    // Browse address bar overlays content; WebView translates by the same
                    // amount so layout size never changes (no scrollY feedback jitter).
                    if (overlay == OverlayPanel.None && !currentState.isHome) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .offset { IntOffset(0, -collapsePx.roundToInt()) }
                                .background(EeColor.SurfaceContainerLowest),
                        ) {
                            AddressBar(
                                title = currentState.title.ifBlank { currentState.url },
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
                                isHomePage = false,
                                onStartEdit = {
                                    isEditing = true
                                    editText = currentState.url
                                },
                                onEditTextChange = { editText = it },
                                onSubmit = { navigate(it) },
                                onCancelEdit = { isEditing = false },
                                onReload = { webViewManager.reload() },
                                onStopLoading = { webViewManager.stopLoading() },
                                onSearchEngineClick = { showSearchPicker = true },
                            )
                            HorizontalDivider(
                                thickness = EeSpacing.ThinBorder,
                                color = EeColor.Hairline,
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
                        onCloseAll = { closeAllTabs() },
                        onNewPrivateTab = { createTab(private = true) },
                        onNewTab = { createTab(private = false) },
                    )

                    BrowserMenuDrawer(
                        visible = showMenu,
                        isDesktopUa = currentTab?.useDesktopUa == true,
                        onDismissRequest = { showMenu = false },
                        onAction = { action ->
                            showMenu = false
                            when (action) {
                                BrowserMenuAction.BookmarksHistory -> {
                                    libraryTab = LibraryTab.Bookmarks
                                    overlay = OverlayPanel.Library
                                }
                                BrowserMenuAction.Downloads -> {
                                    overlay = OverlayPanel.Downloads
                                    scope.launch { downloadCoordinator.refreshAll() }
                                }
                                BrowserMenuAction.DesktopUa -> {
                                    toggleCurrentTabDesktopUa()
                                }
                                BrowserMenuAction.AdBlock -> {
                                    scope.launch {
                                        settingsStore.toggleAdBlock(settings.adBlockEnabled)
                                        Toast.makeText(
                                            context,
                                            if (!settings.adBlockEnabled) {
                                                "广告过滤已开启"
                                            } else {
                                                "广告过滤已关闭"
                                            },
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                                BrowserMenuAction.Settings -> {
                                    overlay = OverlayPanel.Settings
                                }
                                BrowserMenuAction.Favorite -> addFavorite(asShortcut = false)
                                BrowserMenuAction.NightMode -> {
                                    scope.launch {
                                        settingsStore.toggleNightMode(settings.uiNightMode)
                                    }
                                }
                                BrowserMenuAction.Share -> shareCurrent()
                                BrowserMenuAction.Exit -> showExitConfirm = true
                            }
                        },
                    )

                    val targetExternalUri = pendingExternalUri
                    ExternalAppSheet(
                        visible = targetExternalUri != null,
                        appLabel = targetExternalUri?.let { externalAppLabel(it) }.orEmpty(),
                        urlPreview = targetExternalUri?.toString().orEmpty(),
                        onAllow = { rememberChoice ->
                            val uri = pendingExternalUri
                            pendingExternalUri = null
                            if (uri != null) {
                                if (rememberChoice) {
                                    externalAppPrefs.edit().putString(externalAppKey(uri), "allow").apply()
                                }
                                launchExternalUri(uri)
                            }
                        },
                        onDeny = { rememberChoice ->
                            val uri = pendingExternalUri
                            pendingExternalUri = null
                            if (uri != null && rememberChoice) {
                                externalAppPrefs.edit().putString(externalAppKey(uri), "deny").apply()
                            }
                        },
                        onDismiss = { pendingExternalUri = null },
                    )

                    WebContextMenuSheet(
                        visible = contextMenu != null,
                        menu = contextMenu,
                        onDismiss = { contextMenu = null },
                        onCopyUrl = { url ->
                            copyToClipboard("url", url, EeStr.value.urlCopied)
                        },
                        onCopyText = { text ->
                            copyToClipboard("text", text, EeStr.value.textCopied)
                        },
                        onShareLink = { url, text ->
                            shareText(url, text)
                        },
                        onDownload = { url ->
                            pendingDownload = PendingDownload(
                                url = url,
                                userAgent = null,
                                contentDisposition = null,
                                mimeType = null,
                                contentLength = -1L,
                                suggestedFileName = downloadCoordinator.guessFileName(
                                    url,
                                    null,
                                    null,
                                ),
                            )
                        },
                    )
                }
            }
        }

        if (overlay == OverlayPanel.None) {
            HorizontalDivider(thickness = EeSpacing.ThinBorder, color = EeColor.Hairline)
            BottomToolbar(
                mode = if (showMenu) {
                    BottomToolbarMode.Menu(
                        isNightMode = settings.uiNightMode,
                        onFavorite = {
                            showMenu = false
                            addFavorite(asShortcut = false)
                        },
                        onFavoriteToHome = {
                            showMenu = false
                            addFavorite(asShortcut = true)
                        },
                        onShare = {
                            showMenu = false
                            shareCurrent()
                        },
                        onNightMode = {
                            showMenu = false
                            scope.launch {
                                settingsStore.toggleNightMode(settings.uiNightMode)
                            }
                        },
                        onExit = {
                            showMenu = false
                            showExitConfirm = true
                        },
                        onCloseMenu = { showMenu = false },
                    )
                } else {
                    BottomToolbarMode.Browse(
                        canGoBack = currentState.canGoBack || !currentState.isHome,
                        canGoForward = currentState.canGoForward,
                        tabCount = tabs.size.coerceAtLeast(1),
                        onBack = {
                            if (!webViewManager.goBack() && !currentState.isHome) {
                                webViewManager.goHome(allowReturnToPage = false)
                            }
                        },
                        onForward = { webViewManager.goForward() },
                        onHome = {
                            showTabs = false
                            webViewManager.setActiveTab(selectedTabId)
                            webViewManager.goHome(allowReturnToPage = true)
                            isEditing = false
                        },
                        onHomeLongClick = {
                            showTabs = false
                            showMenu = false
                            libraryTab = LibraryTab.Bookmarks
                            overlay = OverlayPanel.Library
                        },
                        onTabs = {
                            showMenu = false
                            contextMenu = null
                            showTabs = !showTabs
                        },
                        onTabsLongClick = {
                            showMenu = false
                            contextMenu = null
                            createTab(private = false)
                        },
                        onMenu = {
                            showTabs = false
                            contextMenu = null
                            showMenu = true
                        },
                    )
                },
            )
        }
    }

    pendingDownload?.let { pending ->
        DownloadConfirmDialog(
            pending = pending,
            onCopyUrl = { url ->
                if (url.length > 64 * 1024) {
                    Toast.makeText(context, "链接过长（内嵌数据），无法复制", Toast.LENGTH_SHORT).show()
                } else {
                    copyToClipboard("download_url", url, EeStr.value.urlCopied)
                }
            },
            onConfirm = { fileName ->
                pendingDownload = null
                downloadCoordinator.enqueue(
                    url = pending.url,
                    userAgent = pending.userAgent,
                    contentDisposition = pending.contentDisposition,
                    mimeType = pending.mimeType,
                    contentLength = pending.contentLength,
                    customFileName = fileName,
                )
                Toast.makeText(context, EeStr.value.downloadStarted, Toast.LENGTH_SHORT).show()
            },
            onDismiss = { pendingDownload = null },
        )
    }

    if (showSearchPicker) {
        SearchEnginePickerDialog(
            current = searchEngine,
            onSelect = { engine ->
                scope.launch {
                    settingsStore.setSearchEngine(engine)
                    Toast.makeText(context, "搜索引擎：${engine.label}", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showSearchPicker = false },
        )
    }

    if (showExitConfirm) {
        BrowserDialog(
            title = EeStr.value.exitAppTitle,
            message = EeStr.value.exitAppMessage,
            confirmText = EeStr.value.exit,
            dismissText = EeStr.value.cancel,
            confirmDestructive = true,
            onConfirm = {
                showExitConfirm = false
                scope.launch { exitApp() }
            },
            onDismiss = { showExitConfirm = false },
        )
    }

    fullscreenView?.let { customView ->
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { container ->
                if (customView.parent !== container) {
                    (customView.parent as? ViewGroup)?.removeView(customView)
                    container.removeAllViews()
                    container.addView(
                        customView,
                        ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        ),
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        )
    }
}
