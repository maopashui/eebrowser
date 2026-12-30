package com.ee.browser.ui.pages

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ee.browser.core.security.SslState
import com.ee.browser.core.webview.TabWebState
import com.ee.browser.core.webview.WebContextMenu
import com.ee.browser.core.webview.WebFileUploadHelper
import com.ee.browser.core.webview.WebViewManager
import com.ee.browser.data.db.EeDatabase
import com.ee.browser.data.preferences.BrowserSettings
import com.ee.browser.data.preferences.BrowserSettingsStore
import com.ee.browser.data.preferences.TabSnapshotStore
import com.ee.browser.feature.adblock.AdBlockEngine
import com.ee.browser.feature.bookmark.BookmarkIconStore
import com.ee.browser.feature.bookmark.BookmarkRepository
import com.ee.browser.feature.bookmark.glyphForTitle
import com.ee.browser.feature.download.DownloadCoordinator
import com.ee.browser.feature.download.DownloadRepository
import com.ee.browser.feature.lanshare.LanShareController
import com.ee.browser.feature.capture.CapturedRequest
import com.ee.browser.feature.sniff.SniffedResource
import com.ee.browser.feature.history.HistoryRepository
import com.ee.browser.feature.night.NightModeController
import com.ee.browser.feature.privacy.BrowsingDataCleaner
import com.ee.browser.feature.privacy.PrivacySessionManager
import com.ee.browser.feature.scan.BarcodeScanActivity
import com.ee.browser.feature.tabs.TabManager
import com.ee.browser.feature.cookie.CookieUrls
import com.ee.browser.feature.cookie.ImportedCookieStore
import com.ee.browser.feature.ua.UaManager
import com.ee.browser.feature.ua.UaMode
import com.ee.browser.feature.userscript.UserScriptStore
import com.ee.browser.feature.userscript.UserScriptUrls
import com.ee.browser.ui.components.AddressBar
import com.ee.browser.ui.components.BrowserIconButton
import com.ee.browser.ui.components.CaptureHintBar
import com.ee.browser.ui.components.BottomToolbar
import com.ee.browser.ui.components.BottomToolbarMode
import com.ee.browser.ui.components.BrowserDialog
import com.ee.browser.ui.components.DownloadConfirmDialog
import com.ee.browser.ui.components.PendingDownload
import com.ee.browser.ui.components.BrowserMenuAction
import com.ee.browser.ui.components.BrowserMenuDrawer
import com.ee.browser.ui.components.ErrorPage
import com.ee.browser.ui.components.ExternalAppSheet
import com.ee.browser.ui.components.ElementMarkBar
import com.ee.browser.ui.components.FindInPageBar
import com.ee.browser.core.webview.WebMediaPermissions
import com.ee.browser.ui.components.GeolocationHintBar
import com.ee.browser.ui.components.MediaPermissionHintBar
import com.ee.browser.ui.components.HomeSearchFlyOverlay
import com.ee.browser.ui.components.OmniboxSuggestPage
import com.ee.browser.ui.components.PageImageGallery
import com.ee.browser.ui.components.ScanResultHintBar
import com.ee.browser.ui.components.SlowLoadHint
import com.ee.browser.ui.components.SslDisplayState
import com.ee.browser.ui.components.TabListItem
import com.ee.browser.ui.components.TabSwitcherDrawer
import com.ee.browser.ui.components.WebContextMenuSheet
import com.ee.browser.ui.components.WebViewHost
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeStr
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTheme
import com.ee.browser.ui.util.ExternalAppNavigator
import com.ee.browser.ui.util.PageThemeColor
import com.ee.browser.ui.util.UiFeedback
import com.ee.browser.ui.util.chromeToneFor
import com.ee.browser.ui.util.colorsNear
import com.ee.browser.ui.util.findActivity
import com.ee.browser.ui.util.rememberStickyStatusBarPadding
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private enum class OverlayPanel {
    None,
    Library,
    Downloads,
    LanShare,
    Settings,
    Sniffer,
    Capture,
    PageSource,
}

private const val TAB_SNAPSHOT_DEBOUNCE_MS = 450L
private const val HISTORY_RECORD_DEBOUNCE_MS = 350L

private data class PendingGeolocation(
    val tabId: String,
    val origin: String,
    val callback: GeolocationPermissions.Callback,
    val isPrivate: Boolean,
)

private data class PendingMediaPermission(
    val tabId: String,
    val origin: String,
    val request: PermissionRequest,
    val resources: List<String>,
    val isPrivate: Boolean,
)

private fun geolocationHost(origin: String): String {
    val host = runCatching { Uri.parse(origin).host }.getOrNull()
    return host?.takeIf { it.isNotBlank() } ?: origin
}

private fun mediaGrantKey(origin: String, isPrivate: Boolean, tabId: String): String =
    if (isPrivate) "private:$tabId:$origin" else origin

private fun queryDisplayName(context: Context, uri: Uri): String? {
    val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
    cursor?.use {
        if (it.moveToFirst()) {
            val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) return it.getString(index)
        }
    }
    return uri.lastPathSegment
}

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
    val activity = context.findActivity()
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
    var sniffResources by remember { mutableStateOf(emptyList<SniffedResource>()) }
    var captureRequests by remember { mutableStateOf(emptyList<CapturedRequest>()) }
    var captureRecording by remember { mutableStateOf(false) }
    var captureActive by remember { mutableStateOf(false) }
    var captureTabId by remember { mutableStateOf<String?>(null) }
    var captureExitOnReturn by remember { mutableStateOf(false) }
    var pageSourceHtml by remember { mutableStateOf("") }
    var pageSourceLoading by remember { mutableStateOf(false) }
    val scanResults = remember { mutableStateMapOf<String, String>() }
    var contextMenu by remember { mutableStateOf<WebContextMenu?>(null) }
    var isDefaultBrowser by remember { mutableStateOf(false) }
    var cacheSizeLabel by remember { mutableStateOf("…") }
    var homeSearchBounds by remember { mutableStateOf(Rect.Zero) }
    var topOmniboxBounds by remember { mutableStateOf(Rect.Zero) }
    var searchFlyProgress by remember { mutableFloatStateOf(-1f) }
    var isSearchFlying by remember { mutableStateOf(false) }
    var findInPageOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findActiveMatch by remember { mutableIntStateOf(0) }
    var findMatchCount by remember { mutableIntStateOf(0) }
    var markPickerOpen by remember { mutableStateOf(false) }
    var markCount by remember { mutableIntStateOf(0) }
    var confirmReleaseMarks by remember { mutableStateOf(false) }
    var imageGalleryUrls by remember { mutableStateOf<List<String>?>(null) }
    var imageGalleryUserAgent by remember { mutableStateOf("") }
    var imageGalleryReferer by remember { mutableStateOf("") }
    var imageModeAnchorUrl by remember { mutableStateOf<String?>(null) }
    var imageModeAnchorTab by remember { mutableStateOf<String?>(null) }
    var textModeAnchorUrl by remember { mutableStateOf<String?>(null) }
    var textModeAnchorTab by remember { mutableStateOf<String?>(null) }
    var textModeHoldBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var pendingFilePathCallback by remember {
        mutableStateOf<ValueCallback<Array<Uri>>?>(null)
    }
    var pendingCameraOutputUri by remember { mutableStateOf<Uri?>(null) }
    var pendingFileChooserParams by remember {
        mutableStateOf<WebChromeClient.FileChooserParams?>(null)
    }
    var pendingGeolocation by remember { mutableStateOf<PendingGeolocation?>(null) }
    var pendingMediaPermission by remember { mutableStateOf<PendingMediaPermission?>(null) }
    val grantedMediaResources = remember { mutableMapOf<String, MutableSet<String>>() }

    val db = remember { EeDatabase.get(context) }
    val bookmarkIconStore = remember { BookmarkIconStore(context, db.bookmarkDao()) }
    val bookmarkRepository = remember {
        BookmarkRepository(db.bookmarkDao(), bookmarkIconStore)
    }
    val historyRepository = remember { HistoryRepository(db.historyDao()) }
    val downloadRepository = remember { DownloadRepository(db.downloadDao()) }
    val uaManager = remember { UaManager(context) }
    val adBlockEngine = remember { AdBlockEngine(context) }
    val nightModeController = remember { NightModeController() }
    val userScriptStore = remember { UserScriptStore(context) }
    val userScripts by userScriptStore.scripts.collectAsState()
    val importedCookieStore = remember { ImportedCookieStore(context) }
    val importedCookies by importedCookieStore.groups.collectAsState()
    val tabManager = remember { TabManager() }
    val tabSnapshotStore = remember { TabSnapshotStore(context) }
    val webStates = remember { mutableStateMapOf<String, TabWebState>() }

    val downloadCoordinator = remember {
        DownloadCoordinator(context, downloadRepository, scope)
    }
    val lanShareController = remember {
        LanShareController(context, downloadRepository, downloadCoordinator)
    }
    val lanShareState by lanShareController.state.collectAsState()

    val webViewManager = remember {
        WebViewManager(
            context = context,
            onStateChanged = { state ->
                webStates[state.tabId] = state
                val tab = tabManager.tabs.value.find { it.id == state.tabId }
                if (tab?.isManagerTab == true) {
                    val managerUrl = if (tab.isCookieManager) CookieUrls.TAB_URL else UserScriptUrls.TAB_URL
                    if (!state.isHome && state.url.isNotBlank() && state.url != managerUrl) {
                        tabManager.updateMeta(
                            id = state.tabId,
                            title = state.title.ifBlank { null },
                            url = state.url,
                            isHome = false,
                            isScriptManager = false,
                            isCookieManager = false,
                        )
                    }
                } else {
                    val title = when {
                        state.isHome -> null
                        state.title.isNotBlank() -> state.title
                        else -> null
                    }
                    tabManager.updateMeta(
                        id = state.tabId,
                        title = when {
                            state.isHome -> {
                                if (!scanResults[state.tabId].isNullOrBlank()) {
                                    EeStr.value.scanResultTitle
                                } else {
                                    val private = tab?.isPrivate == true
                                    if (private) "无痕标签页" else "主页"
                                }
                            }
                            else -> title
                        },
                        url = state.url,
                        isHome = state.isHome,
                        isScriptManager = if (state.isHome) null else false,
                        isCookieManager = if (state.isHome) null else false,
                    )
                }
            },
            uaManager = uaManager,
            adBlockEngine = adBlockEngine,
            nightModeController = nightModeController,
            userScriptStore = userScriptStore,
            importedCookieStore = importedCookieStore,
        )
    }

    fun closeFindInPage() {
        findInPageOpen = false
        findQuery = ""
        findActiveMatch = 0
        findMatchCount = 0
        webViewManager.clearFindMatches()
    }

    fun closeMarkPicker() {
        if (!markPickerOpen) return
        markPickerOpen = false
        confirmReleaseMarks = false
        webViewManager.stopElementMarkPicker()
    }

    fun stopCaptureSession() {
        val tabId = captureTabId
        webViewManager.stopNetworkCapture()
        if (tabId != null) {
            webViewManager.clearNetworkCapture(tabId)
        }
        captureRequests = emptyList()
        captureRecording = false
        captureActive = false
        captureTabId = null
        captureExitOnReturn = false
    }

    fun leaveCaptureDetails() {
        overlay = OverlayPanel.None
        if (captureExitOnReturn) {
            stopCaptureSession()
        }
    }

    val privacySessionManager = remember { PrivacySessionManager(webViewManager) }
    val browsingDataCleaner = remember {
        BrowsingDataCleaner(context, webViewManager, historyRepository, importedCookieStore)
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

    fun cancelPendingFileChooser() {
        pendingFilePathCallback?.onReceiveValue(null)
        pendingFilePathCallback = null
        pendingCameraOutputUri = null
        pendingFileChooserParams = null
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val callback = pendingFilePathCallback
        val cameraUri = pendingCameraOutputUri
        pendingFilePathCallback = null
        pendingCameraOutputUri = null
        pendingFileChooserParams = null
        if (callback == null) return@rememberLauncherForActivityResult
        val uris = WebFileUploadHelper.parseResult(result.resultCode, result.data, cameraUri)
        callback.onReceiveValue(uris)
    }

    fun launchPendingFileChooser() {
        val callback = pendingFilePathCallback ?: return
        val params = pendingFileChooserParams ?: run {
            cancelPendingFileChooser()
            return
        }
        val (chooser, cameraUri) = WebFileUploadHelper.buildChooserIntent(context, params)
        pendingCameraOutputUri = cameraUri
        runCatching {
            fileChooserLauncher.launch(chooser)
        }.onFailure {
            cancelPendingFileChooser()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        // Launch chooser whether granted or not; camera option only appears if permitted.
        launchPendingFileChooser()
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun finishGeolocation(allow: Boolean, retain: Boolean) {
        val pending = pendingGeolocation ?: return
        pendingGeolocation = null
        pending.callback.invoke(pending.origin, allow, retain)
    }

    fun denyPendingGeolocation() {
        finishGeolocation(allow = false, retain = false)
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            hasLocationPermission()
        val pending = pendingGeolocation
        if (pending == null) return@rememberLauncherForActivityResult
        if (granted) {
            finishGeolocation(allow = true, retain = !pending.isPrivate)
        } else {
            Toast.makeText(
                context,
                EeStr.value.geolocationPermissionDenied,
                Toast.LENGTH_SHORT,
            ).show()
            finishGeolocation(allow = false, retain = false)
        }
    }

    fun grantMediaRequest(pending: PendingMediaPermission, resources: List<String>) {
        val grant = (resources + WebMediaPermissions.otherGrantable(pending.request)).distinct()
        if (grant.isEmpty()) {
            runCatching { pending.request.deny() }
        } else {
            runCatching { pending.request.grant(grant.toTypedArray()) }
        }
    }

    fun rememberGrantedMedia(pending: PendingMediaPermission, resources: List<String>) {
        if (pending.isPrivate || resources.isEmpty()) return
        grantedMediaResources.getOrPut(mediaGrantKey(pending.origin, false, pending.tabId)) { mutableSetOf() }
            .addAll(resources)
    }

    fun finishMediaPermission(allow: Boolean) {
        val pending = pendingMediaPermission ?: return
        pendingMediaPermission = null
        if (!allow) {
            runCatching { pending.request.deny() }
            return
        }
        val grantable = WebMediaPermissions.grantableCapture(context, pending.resources)
        if (grantable.isEmpty()) {
            Toast.makeText(context, EeStr.value.mediaUi.denied, Toast.LENGTH_SHORT).show()
            runCatching { pending.request.deny() }
            return
        }
        rememberGrantedMedia(pending, grantable)
        grantMediaRequest(pending, grantable)
    }

    fun denyPendingMediaPermission() {
        finishMediaPermission(allow = false)
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        val pending = pendingMediaPermission ?: return@rememberLauncherForActivityResult
        val grantable = WebMediaPermissions.grantableCapture(context, pending.resources)
        if (grantable.isEmpty()) {
            Toast.makeText(context, EeStr.value.mediaUi.denied, Toast.LENGTH_SHORT).show()
            finishMediaPermission(allow = false)
        } else {
            finishMediaPermission(allow = true)
        }
    }

    val scriptImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val imported = runCatching {
            val name = queryDisplayName(context, uri) ?: "imported.js"
            val source = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader().readText()
            }.orEmpty()
            if (source.isBlank()) error("empty")
            userScriptStore.importSource(name, source)
        }
        if (imported.isSuccess) {
            Toast.makeText(context, EeStr.value.scriptImported, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, EeStr.value.scriptImportFailed, Toast.LENGTH_SHORT).show()
        }
    }

    val cookieImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val imported = runCatching {
            val source = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader().readText()
            }.orEmpty()
            if (source.isBlank()) error("empty")
            val count = importedCookieStore.importText(source)
            if (count <= 0) error("none")
            count
        }
        if (imported.isSuccess) {
            Toast.makeText(context, EeStr.value.cookieImported, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, EeStr.value.cookieImportFailed, Toast.LENGTH_SHORT).show()
        }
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

    val latestSettings = rememberUpdatedState(settings)
    val exitClearGate = remember { AtomicBoolean(false) }

    /**
     * Best-effort synchronous clear while finishing. Kill-from-recents may still
     * interrupt this; [BrowserSettingsStore.markPendingClearOnExit] + next-launch
     * consume is the reliable path.
     */
    fun performClearOnExitIfNeeded() {
        if (!exitClearGate.compareAndSet(false, true)) return
        val s = latestSettings.value
        if (!s.hasClearOnExit) return
        runBlocking {
            runCatching {
                browsingDataCleaner.clearSelected(
                    history = s.clearOnExitHistory,
                    cache = s.clearOnExitCache,
                    passwords = s.clearOnExitPasswords,
                    cookies = s.clearOnExitCookies,
                )
                if (s.clearOnExitTabs) {
                    tabSnapshotStore.clear()
                }
            }
        }
    }

    suspend fun exitApp() {
        val s = latestSettings.value
        if (s.hasClearOnExit) {
            settingsStore.markPendingClearOnExit()
            if (s.clearOnExitTabs) {
                tabSnapshotStore.clear()
            } else {
                tabSnapshotStore.save(tabManager.snapshotSession())
            }
            performClearOnExitIfNeeded()
        } else {
            tabSnapshotStore.save(tabManager.snapshotSession())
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
    LaunchedEffect(settings.textMode) {
        webViewManager.setTextMode(settings.textMode, reloadPages = false)
    }
    LaunchedEffect(settings.adBlockEnabled) {
        adBlockEngine.enabled = settings.adBlockEnabled
        if (settings.adBlockEnabled) adBlockEngine.ensureLoaded()
    }
    LaunchedEffect(settings.adBlockAutoUpdate) {
        adBlockEngine.applyAutoUpdate(settings.adBlockAutoUpdate)
    }

    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var pageFullscreen by remember { mutableStateOf(false) }

    fun exitFullscreen() {
        val cb = fullscreenCallback
        fullscreenView = null
        fullscreenCallback = null
        cb?.onCustomViewHidden()
    }

    DisposableEffect(fullscreenView, pageFullscreen) {
        val activity = context.findActivity()
        val window = activity?.window
        val hideSystemBars = fullscreenView != null || pageFullscreen
        if (activity != null && window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (hideSystemBars) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = if (fullscreenView != null) {
                    ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {
            if (hideSystemBars && activity != null && window != null) {
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    var pendingExternalUri by remember { mutableStateOf<Uri?>(null) }
    val externalAppNavigator = remember(context) { ExternalAppNavigator(context) }

    fun launchExternalUri(uri: Uri) {
        when (val result = externalAppNavigator.launch(uri)) {
            is ExternalAppNavigator.LaunchResult.Opened -> Unit
            is ExternalAppNavigator.LaunchResult.FallbackUrl ->
                webViewManager.loadUrl(result.url, settings.searchEngine.queryTemplate)
            ExternalAppNavigator.LaunchResult.Failed ->
                UiFeedback.toast(context, EeStr.value.noAppForLink)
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
            when (externalAppNavigator.rememberedDecision(uri)) {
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
                referer = webViewManager.activePageUrl(),
            )
        }
        webViewManager.onContextMenu = { menu ->
            contextMenu = menu
        }
        webViewManager.onFaviconReceived = { pageUrl, icon ->
            scope.launch {
                try {
                    bookmarkIconStore.saveFromVisit(pageUrl, icon)
                } finally {
                    if (!icon.isRecycled) icon.recycle()
                }
            }
        }
        webViewManager.onGeolocationPrompt = { tabId, origin, callback ->
            pendingGeolocation?.let { previous ->
                previous.callback.invoke(previous.origin, false, false)
            }
            val privateTab = tabManager.tabs.value.find { it.id == tabId }?.isPrivate == true
            pendingGeolocation = PendingGeolocation(
                tabId = tabId,
                origin = origin,
                callback = callback,
                isPrivate = privateTab,
            )
        }
        webViewManager.onGeolocationHidePrompt = {
            denyPendingGeolocation()
        }
        webViewManager.onMediaPermissionRequest = { tabId, request ->
            val capture = WebMediaPermissions.requestedCapture(request)
            val origin = request.origin?.toString().orEmpty()
            val privateTab = tabManager.tabs.value.find { it.id == tabId }?.isPrivate == true
            if (capture.isEmpty()) {
                val others = WebMediaPermissions.otherGrantable(request)
                if (others.isEmpty()) {
                    request.deny()
                } else {
                    request.grant(others.toTypedArray())
                }
            } else {
                val remembered = grantedMediaResources[mediaGrantKey(origin, privateTab, tabId)].orEmpty()
                val rememberedGrant = capture.filter { it in remembered }
                val canAutoGrant = rememberedGrant.containsAll(capture) &&
                    WebMediaPermissions.grantableCapture(context, capture).containsAll(capture)
                if (canAutoGrant) {
                    val grant = (capture + WebMediaPermissions.otherGrantable(request)).distinct()
                    request.grant(grant.toTypedArray())
                } else {
                    pendingMediaPermission?.let { previous ->
                        runCatching { previous.request.deny() }
                    }
                    pendingMediaPermission = PendingMediaPermission(
                        tabId = tabId,
                        origin = origin,
                        request = request,
                        resources = capture,
                        isPrivate = privateTab,
                    )
                }
            }
        }
        webViewManager.onMediaPermissionCanceled = { request ->
            if (pendingMediaPermission?.request === request) {
                pendingMediaPermission = null
            }
        }
        webViewManager.onShowFileChooser = { callback, params ->
            pendingFilePathCallback?.onReceiveValue(null)
            pendingFilePathCallback = callback
            pendingFileChooserParams = params
            pendingCameraOutputUri = null

            val wantsImage = params.acceptTypes
                .orEmpty()
                .filter { it.isNotBlank() }
                .let { types ->
                    types.isEmpty() ||
                        types.any {
                            it == "*/*" ||
                                it.equals("image/*", ignoreCase = true) ||
                                it.startsWith("image/", ignoreCase = true)
                        }
                } || params.isCaptureEnabled
            val hasCamera = context.packageManager
                .hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
            val cameraGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED

            if (wantsImage && hasCamera && !cameraGranted) {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            } else {
                launchPendingFileChooser()
            }
            true
        }
        downloadCoordinator.refreshAll()
        adBlockEngine.ensureLoaded()
    }

    DisposableEffect(Unit) {
        onDispose {
            cancelPendingFileChooser()
            denyPendingGeolocation()
            denyPendingMediaPermission()
        }
    }

    val tabs by tabManager.tabs.collectAsState()
    val selectedTabId by tabManager.activeTabId.collectAsState()
    val searchEngine = settings.searchEngine
    val shortcuts by bookmarkRepository.shortcuts.collectAsState(initial = emptyList())
    val bookmarkIconRevision by bookmarkIconStore.revisions.collectAsState()

    // Only subscribe to heavy Room lists while their panels / omnibox suggest are open.
    var bookmarks by remember { mutableStateOf(emptyList<com.ee.browser.data.db.entity.BookmarkEntity>()) }
    var history by remember { mutableStateOf(emptyList<com.ee.browser.data.db.entity.HistoryEntity>()) }
    var downloads by remember { mutableStateOf(emptyList<com.ee.browser.data.db.entity.DownloadEntity>()) }

    LaunchedEffect(overlay, isEditing, selectedTabId) {
        if (overlay == OverlayPanel.Settings) {
            refreshCacheSize()
        }
        when (overlay) {
            OverlayPanel.Downloads, OverlayPanel.LanShare -> {
                downloadRepository.downloads.collect { downloads = it }
            }
            OverlayPanel.Library -> {
                launch { bookmarkRepository.bookmarks.collect { bookmarks = it } }
                launch { historyRepository.entries.collect { history = it } }
            }
            else -> {
                if (isEditing) {
                    launch { bookmarkRepository.bookmarks.collect { bookmarks = it } }
                    launch { historyRepository.entries.collect { history = it } }
                }
            }
        }
    }

    LaunchedEffect(overlay) {
        if (overlay != OverlayPanel.Downloads && overlay != OverlayPanel.LanShare) {
            lanShareController.stop()
        }
    }

    LaunchedEffect(lanShareState.running, overlay) {
        if (overlay == OverlayPanel.LanShare && !lanShareState.running) {
            overlay = OverlayPanel.Downloads
        }
    }

    LaunchedEffect(captureActive, captureTabId, selectedTabId) {
        val tabId = captureTabId
        if (!captureActive || tabId == null) return@LaunchedEffect
        if (tabId != selectedTabId) {
            stopCaptureSession()
            if (overlay == OverlayPanel.Capture) overlay = OverlayPanel.None
            return@LaunchedEffect
        }
        while (true) {
            captureRequests = webViewManager.networkCaptureSnapshot(tabId)
            captureRecording = webViewManager.isNetworkCaptureRecording()
            delay(350)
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
    val currentScanResult = scanResults[selectedTabId]
    val view = LocalView.current
    val showingScanResult = !currentScanResult.isNullOrBlank()
    val showingScripts = currentTab?.isScriptManager == true
    val showingCookies = currentTab?.isCookieManager == true
    val showingManagerTab = showingScripts || showingCookies
    val immersiveBrowse = overlay == OverlayPanel.None &&
        (!currentState.isHome || showingScanResult || showingManagerTab) &&
        fullscreenView == null
    val tabThemeColors = remember { mutableStateMapOf<String, Color>() }
    val pageThemeColor = tabThemeColors[selectedTabId]
    val scanChromeColor = EeColor.Background
    LaunchedEffect(
        immersiveBrowse,
        showingScanResult,
        selectedTabId,
        currentState.url,
        currentState.awaitingFirstPaint,
        currentState.isLoading,
        settings.textMode,
        settings.pageNightMode,
    ) {
        if (!immersiveBrowse || currentState.awaitingFirstPaint) return@LaunchedEffect
        if (showingScanResult) {
            tabThemeColors[selectedTabId] = scanChromeColor
            return@LaunchedEffect
        }
        suspend fun readTheme() {
            val webView = webViewManager.getWebView(selectedTabId) ?: return
            val color = PageThemeColor.read(activity?.window, webView) ?: return
            val prev = tabThemeColors[selectedTabId]
            if (prev == null || !colorsNear(prev, color)) {
                tabThemeColors[selectedTabId] = color
            }
        }
        readTheme()
        if (!currentState.isLoading) {
            delay(450)
            readTheme()
        }
    }
    val chromeTarget = when {
        showingScanResult && overlay == OverlayPanel.None -> EeColor.Background
        immersiveBrowse -> pageThemeColor ?: EeColor.SurfaceContainerLowest
        else -> EeColor.SurfaceContainerLowest
    }
    val chromeColor by animateColorAsState(
        targetValue = chromeTarget,
        animationSpec = tween(durationMillis = 320),
        label = "chromeTheme",
    )
    val chromeTone = if (immersiveBrowse && (pageThemeColor != null || showingScanResult)) {
        chromeToneFor(chromeColor)
    } else {
        null
    }
    SideEffect {
        val window = activity?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (chromeTone != null) {
            controller.isAppearanceLightStatusBars = chromeTone.isLight
            controller.isAppearanceLightNavigationBars = chromeTone.isLight
        } else {
            controller.isAppearanceLightStatusBars = !settings.uiNightMode
            controller.isAppearanceLightNavigationBars = !settings.uiNightMode
        }
    }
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
    val homeShortcuts = remember(shortcuts, bookmarkIconRevision) {
        shortcuts.map {
            ShortcutBookmark(
                id = it.id.toString(),
                title = it.title,
                url = it.url,
                glyph = glyphForTitle(it.title),
                iconPath = bookmarkIconStore.pathIfExists(it.id),
            )
        }
    }

    LaunchedEffect(Unit) {
        // Deferred clear for kill-from-recents: run before restoring tabs so history
        // cleanup cannot fight session restore / re-recording.
        val bootSettings = settingsStore.settings.first()
        webViewManager.setTextMode(bootSettings.textMode, reloadPages = false)
        if (settingsStore.consumePendingClearOnExit() && bootSettings.hasClearOnExit) {
            runCatching {
                browsingDataCleaner.clearSelected(
                    history = bootSettings.clearOnExitHistory,
                    cache = bootSettings.clearOnExitCache,
                    passwords = bootSettings.clearOnExitPasswords,
                    cookies = bootSettings.clearOnExitCookies,
                )
            }
            if (bootSettings.clearOnExitTabs) {
                tabSnapshotStore.clear()
            }
        }

        val session = tabSnapshotStore.session.first()
        if (session.tabs.isNotEmpty()) {
            tabManager.replaceAll(session)
        }
        webViewManager.reapplyUserAgents(
            tabManager.tabs.value.associate { it.id to it.useDesktopUa },
        )
        val active = tabManager.activeTab
        if (active != null && active.isManagerTab) {
            webViewManager.setActiveTab(active.id)
        } else if (active != null) {
            webViewManager.ensureTab(active.id, active.isPrivate)
            webViewManager.setActiveTab(active.id)
            if (!active.isManagerTab && !active.isHome && active.url.isNotBlank()) {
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
            if (tab.isManagerTab) {
                tabManager.updateMeta(
                    id = tab.id,
                    isHome = false,
                    isScriptManager = false,
                    isCookieManager = false,
                )
            }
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
        if (currentTab?.isManagerTab == true) return@LaunchedEffect
        if (currentState.isHome || currentState.isLoading) return@LaunchedEffect
        if (currentState.url.isBlank()) return@LaunchedEffect
        delay(HISTORY_RECORD_DEBOUNCE_MS)
        historyRepository.record(
            title = currentState.title.ifBlank { currentState.url },
            url = currentState.url,
        )
    }

    LaunchedEffect(findInPageOpen, currentState.isHome, overlay, selectedTabId) {
        if (findInPageOpen && (currentState.isHome || overlay != OverlayPanel.None)) {
            closeFindInPage()
        }
    }

    LaunchedEffect(markPickerOpen, currentState.isHome, overlay, selectedTabId) {
        if (markPickerOpen && (currentState.isHome || overlay != OverlayPanel.None)) {
            closeMarkPicker()
        }
    }

    fun exitTextMode(reloadPages: Boolean) {
        textModeAnchorUrl = null
        textModeAnchorTab = null
        textModeHoldBitmap = null
        if (!settings.textMode && !webViewManager.isTextModeEnabled()) return
        webViewManager.setTextMode(false, reloadPages = reloadPages)
        scope.launch { settingsStore.setTextMode(false) }
    }

    fun exitImageMode() {
        imageGalleryUrls = null
        imageModeAnchorUrl = null
        imageModeAnchorTab = null
    }

    LaunchedEffect(currentState.isHome, overlay, selectedTabId) {
        if (imageGalleryUrls != null && (currentState.isHome || overlay != OverlayPanel.None)) {
            exitImageMode()
        }
        if (captureActive && currentState.isHome) {
            stopCaptureSession()
            if (overlay == OverlayPanel.Capture) overlay = OverlayPanel.None
        }
    }

    LaunchedEffect(
        tabsReady,
        settings.textMode,
        currentTab?.isHome,
        currentState.isHome,
        currentState.url,
        selectedTabId,
        textModeHoldBitmap,
    ) {
        if (!tabsReady) return@LaunchedEffect
        if (!settings.textMode) {
            textModeAnchorUrl = null
            textModeAnchorTab = null
            return@LaunchedEffect
        }
        if (currentTab?.isHome == true) {
            exitTextMode(reloadPages = false)
            exitImageMode()
            return@LaunchedEffect
        }
        if (currentState.isHome || currentState.url.isBlank()) return@LaunchedEffect
        val url = currentState.url
        val boundTab = textModeAnchorTab
        val boundUrl = textModeAnchorUrl
        if (boundTab == null || boundUrl == null) {
            textModeAnchorTab = selectedTabId
            textModeAnchorUrl = url
            return@LaunchedEffect
        }
        if (boundUrl.isBlank() && url.isNotBlank()) {
            textModeAnchorUrl = url
            return@LaunchedEffect
        }
        if (boundTab != selectedTabId) {
            exitTextMode(reloadPages = true)
            exitImageMode()
            return@LaunchedEffect
        }
        if (url != boundUrl) {
            if (webViewManager.isTextModeKeepingUrl() || textModeHoldBitmap != null) {
                textModeAnchorUrl = url
            } else {
                exitTextMode(reloadPages = true)
            }
        }
    }

    LaunchedEffect(imageGalleryUrls, currentState.url, currentState.isHome, selectedTabId) {
        if (imageGalleryUrls == null) return@LaunchedEffect
        val boundUrl = imageModeAnchorUrl
        val boundTab = imageModeAnchorTab
        if (currentState.isHome ||
            (boundTab != null && boundTab != selectedTabId) ||
            (boundUrl != null && currentState.url.isNotBlank() && currentState.url != boundUrl)
        ) {
            exitImageMode()
        }
    }

    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    LaunchedEffect(imeVisible, selectedTabId, currentState.isHome) {
        if (!imeVisible || currentState.isHome) return@LaunchedEffect
        delay(80)
        webViewManager.scrollFocusedInputIntoView()
        delay(180)
        webViewManager.scrollFocusedInputIntoView()
    }

    LaunchedEffect(
        findInPageOpen,
        findQuery,
        selectedTabId,
        currentState.url,
        currentState.isLoading,
    ) {
        if (!findInPageOpen || currentState.isHome) return@LaunchedEffect
        delay(160)
        webViewManager.findAllInPage(findQuery)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, webViewManager, lanShareController) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    webViewManager.onHostPaused()
                    if (tabsReady) {
                        // Always snapshot while alive; if history clear-on-exit runs
                        // (finish or next-launch consume), tabs are cleared there.
                        scope.launch { tabSnapshotStore.save(tabManager.snapshotSession()) }
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    webViewManager.onHostResumed()
                    refreshDefaultBrowserState()
                    // Only cancel after startup consumed (or skipped) pending clear.
                    // First ON_RESUME races ahead of LaunchedEffect otherwise.
                    if (tabsReady) {
                        scope.launch { settingsStore.clearPendingClearOnExit() }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    lanShareController.stop()
                    val s = latestSettings.value
                    if (s.hasClearOnExit) {
                        // Survives process death; cleared on next ON_RESUME if user comes back.
                        scope.launch { settingsStore.markPendingClearOnExit() }
                    }
                    if (activity?.isFinishing == true) {
                        performClearOnExitIfNeeded()
                    }
                }
                Lifecycle.Event.ON_DESTROY -> {
                    if (activity?.isFinishing == true) {
                        performClearOnExitIfNeeded()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lanShareController.stop()
            if (activity?.isFinishing == true) {
                performClearOnExitIfNeeded()
            }
            lifecycleOwner.lifecycle.removeObserver(observer)
            webViewManager.destroyAll()
        }
    }

    fun disposeTabResources(id: String, isPrivate: Boolean) {
        if (pendingMediaPermission?.tabId == id) {
            denyPendingMediaPermission()
        }
        if (isPrivate) {
            privacySessionManager.onPrivateTabClosed(id)
        } else {
            webViewManager.destroyTab(id)
        }
        webStates.remove(id)
        scanResults.remove(id)
        grantedMediaResources.keys.removeAll { it.startsWith("private:$id:") }
    }

    fun selectTab(id: String) {
        val tab = tabManager.select(id) ?: return
        closeFindInPage()
        closeMarkPicker()
        if (pendingMediaPermission?.tabId != null && pendingMediaPermission?.tabId != id) {
            denyPendingMediaPermission()
        }
        if (tab.isManagerTab) {
            webViewManager.setActiveTab(tab.id)
            isEditing = false
            return
        }
        webViewManager.ensureTab(tab.id, tab.isPrivate)
        webViewManager.setActiveTab(tab.id)
        if (!tab.isHome && tab.url.isNotBlank() && webViewManager.getWebView(tab.id) == null) {
            webViewManager.loadUrl(tab.url, searchEngine.queryTemplate)
        }
        isEditing = false
    }

    fun navigate(raw: String) {
        val tab = tabManager.activeTab ?: return
        scanResults.remove(tab.id)
        if (tab.isManagerTab) {
            tabManager.updateMeta(
                id = tab.id,
                isHome = false,
                isScriptManager = false,
                isCookieManager = false,
            )
        }
        webViewManager.ensureTab(tab.id, tab.isPrivate)
        webViewManager.setActiveTab(tab.id)
        webViewManager.loadUrl(raw, searchEngine.queryTemplate)
        isEditing = false
        closeFindInPage()
        closeMarkPicker()
        showTabs = false
        overlay = OverlayPanel.None
    }

    fun openScriptsTab() {
        val existing = tabManager.tabs.value.firstOrNull { it.isScriptManager }
        if (existing != null) {
            selectTab(existing.id)
            showTabs = false
            overlay = OverlayPanel.None
            showMenu = false
            return
        }
        val opener = tabManager.activeTab
        val result = tabManager.create(
            private = opener?.isPrivate == true,
            useDesktopUa = settings.uaMode == UaMode.Desktop,
            startAsHome = false,
            title = EeStr.value.scripts,
            url = UserScriptUrls.TAB_URL,
            isScriptManager = true,
        )
        result.evictedIds.forEach { (id, wasPrivate) ->
            disposeTabResources(id, wasPrivate)
        }
        webViewManager.setActiveTab(result.tab.id)
        showTabs = false
        isEditing = false
        overlay = OverlayPanel.None
    }

    fun openCookiesTab() {
        val existing = tabManager.tabs.value.firstOrNull { it.isCookieManager }
        if (existing != null) {
            selectTab(existing.id)
            showTabs = false
            overlay = OverlayPanel.None
            showMenu = false
            return
        }
        val opener = tabManager.activeTab
        val result = tabManager.create(
            private = opener?.isPrivate == true,
            useDesktopUa = settings.uaMode == UaMode.Desktop,
            startAsHome = false,
            title = EeStr.value.cookies,
            url = CookieUrls.TAB_URL,
            isCookieManager = true,
        )
        result.evictedIds.forEach { (id, wasPrivate) ->
            disposeTabResources(id, wasPrivate)
        }
        webViewManager.setActiveTab(result.tab.id)
        showTabs = false
        isEditing = false
        overlay = OverlayPanel.None
    }

    fun leaveManagerTabToHome() {
        val tab = tabManager.activeTab ?: return
        if (!tab.isManagerTab) return
        tabManager.updateMeta(
            id = tab.id,
            title = if (tab.isPrivate) "无痕标签页" else "主页",
            url = "",
            isHome = true,
            isScriptManager = false,
            isCookieManager = false,
        )
        webViewManager.ensureTab(tab.id, tab.isPrivate)
        webViewManager.setActiveTab(tab.id)
        webViewManager.goHome()
        isEditing = false
    }

    fun openScanResultTab(payload: String) {
        val opener = tabManager.activeTab
        val result = tabManager.create(
            private = opener?.isPrivate == true,
            useDesktopUa = settings.uaMode == UaMode.Desktop,
            openerTabId = opener?.id,
            closeOnBack = true,
            title = EeStr.value.scanResultTitle,
        )
        result.evictedIds.forEach { (id, wasPrivate) ->
            disposeTabResources(id, wasPrivate)
        }
        webViewManager.ensureTab(result.tab.id, result.tab.isPrivate)
        webViewManager.setActiveTab(result.tab.id)
        scanResults[result.tab.id] = payload
        tabManager.updateMeta(
            id = result.tab.id,
            title = EeStr.value.scanResultTitle,
            isHome = true,
        )
        showTabs = false
        isEditing = false
        overlay = OverlayPanel.None
    }

    fun searchScanResult(payload: String) {
        val encoded = java.net.URLEncoder.encode(payload, Charsets.UTF_8.name())
        navigate(searchEngine.queryTemplate.replace("%s", encoded))
    }

    val barcodeScanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val payload = result.data
            ?.getStringExtra(BarcodeScanActivity.EXTRA_RESULT)
            ?.trim()
            .orEmpty()
        if (payload.isNotEmpty()) {
            openScanResultTab(payload)
        }
    }

    val scanCameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            runCatching {
                barcodeScanLauncher.launch(BarcodeScanActivity.createIntent(context))
            }.onFailure {
                Toast.makeText(context, EeStr.value.scanUnavailable, Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, EeStr.value.cameraPermissionDenied, Toast.LENGTH_SHORT).show()
        }
    }

    fun openBarcodeScanner() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            runCatching {
                barcodeScanLauncher.launch(BarcodeScanActivity.createIntent(context))
            }.onFailure {
                Toast.makeText(context, EeStr.value.scanUnavailable, Toast.LENGTH_SHORT).show()
            }
        } else {
            scanCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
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
        val target = tabManager.tabs.value.find { it.id == id }
        val closed = tabManager.close(id, preferSelectId = target?.openerTabId)
        closed.forEach { (closedId, isPrivate) ->
            disposeTabResources(closedId, isPrivate)
        }
        val active = tabManager.activeTab ?: return
        webViewManager.ensureTab(active.id, active.isPrivate)
        webViewManager.setActiveTab(active.id)
    }

    /**
     * Popup / video-ad jump: keep the opener tab intact and mark the child so Back
     * closes it when it has no in-page history.
     */
    fun openChildTab(
        openerTabId: String,
        url: String? = null,
        closeOnBack: Boolean = true,
    ): String? {
        val opener = tabManager.tabs.value.find { it.id == openerTabId }
            ?: tabManager.activeTab
        val result = tabManager.create(
            private = opener?.isPrivate == true,
            useDesktopUa = opener?.useDesktopUa == true,
            openerTabId = openerTabId,
            closeOnBack = closeOnBack,
            startAsHome = false,
            title = "打开的页面",
        )
        result.evictedIds.forEach { (id, wasPrivate) ->
            disposeTabResources(id, wasPrivate)
        }
        webViewManager.ensureTab(result.tab.id, result.tab.isPrivate)
        webViewManager.obtainWebView(
            tabId = result.tab.id,
            isPrivate = result.tab.isPrivate,
            useDesktopUa = result.tab.useDesktopUa,
        )
        webViewManager.setActiveTab(result.tab.id)
        // Must leave Home before popup transport / loadUrl, otherwise PageStarted is ignored.
        webViewManager.leaveHomeForNavigation(result.tab.id, provisionalUrl = url)
        if (!url.isNullOrBlank()) {
            webViewManager.loadUrl(url, searchEngine.queryTemplate)
        }
        showTabs = false
        isEditing = false
        overlay = OverlayPanel.None
        return result.tab.id
    }

    /**
     * Back for browse chrome. Popup / video-ad child tabs ([Tab.closeOnBack]) always close
     * on the first Back so one press returns to the opener — their WebView often already has
     * about:blank or redirect entries, which made in-page goBack consume the first press.
     */
    fun handleBrowseBack(): Boolean {
        val tab = currentTab
        if (tab?.closeOnBack == true) {
            closeTab(tab.id)
            return true
        }
        if (tab?.isManagerTab == true) {
            leaveManagerTabToHome()
            return true
        }
        if (webViewManager.goBack()) return true
        if (!currentState.isHome) {
            webViewManager.goHome(allowReturnToPage = false)
            return true
        }
        return false
    }

    LaunchedEffect(Unit) {
        webViewManager.onFindResult = { ordinal, count, _ ->
            findMatchCount = count
            findActiveMatch = if (count > 0) ordinal + 1 else 0
        }
        webViewManager.setOnElementMarked {
            markCount = webViewManager.elementMarkCount()
        }
        webViewManager.setOnTextModeHold { bitmap ->
            textModeHoldBitmap = bitmap
        }
        webViewManager.onCreatePopupWindow = popup@{ openerId, _, resultMsg ->
            if (webViewManager.isTextModeEnabled()) return@popup false
            val childId = openChildTab(openerId, url = null, closeOnBack = true)
                ?: return@popup false
            val childWv = webViewManager.getWebView(childId) ?: return@popup false
            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return@popup false
            transport.webView = childWv
            resultMsg.sendToTarget()
            true
        }
        webViewManager.onClosePopupWindow = { tabId -> closeTab(tabId) }
        webViewManager.onOpenUrlInNewTab = { openerId, url ->
            if (webViewManager.isTextModeEnabled()) {
                false
            } else {
                openChildTab(openerId, url = url, closeOnBack = true) != null
            }
        }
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
            UiFeedback.toast(context, EeStr.value.cannotFavorite)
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
        if (!UiFeedback.shareUrl(context, url, title, chooserTitle = EeStr.value.share)) {
            UiFeedback.toast(context, EeStr.value.cannotShare)
        }
    }

    fun shareCurrent() {
        shareText(currentState.url, currentState.title)
    }

    fun copyToClipboard(label: String, value: String, toast: String) {
        UiFeedback.copyText(context, value, toastMessage = toast)
    }

    fun activateHomeSearch() {
        if (isEditing || isSearchFlying) return
        val canFly = homeSearchBounds.width > 0f && topOmniboxBounds.width > 0f
        if (!canFly) {
            isEditing = true
            editText = ""
            return
        }
        scope.launch {
            isSearchFlying = true
            searchFlyProgress = 0f
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            ) { value, _ ->
                searchFlyProgress = value
            }
            searchFlyProgress = -1f
            isSearchFlying = false
            isEditing = true
            editText = ""
        }
    }

    var lastBackPressAt by remember { mutableStateOf(0L) }

    BackHandler {
        when {
            fullscreenView != null -> exitFullscreen()
            pageFullscreen -> pageFullscreen = false
            contextMenu != null -> contextMenu = null
            pendingExternalUri != null -> pendingExternalUri = null
            pendingMediaPermission != null -> denyPendingMediaPermission()
            pendingGeolocation != null -> denyPendingGeolocation()
            pendingDownload != null -> pendingDownload = null
            showSearchPicker -> showSearchPicker = false
            showExitConfirm -> showExitConfirm = false
            confirmReleaseMarks -> confirmReleaseMarks = false
            imageGalleryUrls != null -> exitImageMode()
            showMenu -> showMenu = false
            showTabs -> showTabs = false
            findInPageOpen -> closeFindInPage()
            markPickerOpen -> closeMarkPicker()
            isEditing -> isEditing = false
            overlay != OverlayPanel.None -> {
                when (overlay) {
                    OverlayPanel.Capture -> leaveCaptureDetails()
                    OverlayPanel.LanShare -> overlay = OverlayPanel.Downloads
                    else -> overlay = OverlayPanel.None
                }
            }
            handleBrowseBack() -> Unit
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

    val hideBrowserChrome = pageFullscreen &&
        overlay == OverlayPanel.None &&
        fullscreenView == null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EeColor.Background),
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EeColor.Background)
            .then(if (fullscreenView == null) Modifier.imePadding() else Modifier),
    ) {
        // Sticky inset: system chooser under edge-to-edge can zero statusBars and
        // shove chrome upward; keep last non-zero pad except in video fullscreen.
        val statusBarPad = rememberStickyStatusBarPadding(
            freeze = fullscreenView == null && !hideBrowserChrome,
        )
        if (!hideBrowserChrome) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarPad)
                .background(
                    when {
                        overlay != OverlayPanel.None -> EeColor.Background
                        immersiveBrowse -> chromeColor
                        else -> EeColor.SurfaceContainerLowest
                    },
                ),
        )

        // Home keeps a normal in-flow address bar.
        if (overlay == OverlayPanel.None && !currentScanResult.isNullOrBlank()) {
            ScanResultTopBar(
                containerColor = if (chromeTone != null) chromeColor else EeColor.Background,
                contentColor = chromeTone?.content ?: Color.Unspecified,
                mutedColor = chromeTone?.muted ?: Color.Unspecified,
            )
        }

        // Home keeps a normal in-flow address bar.
        if (overlay == OverlayPanel.None && currentState.isHome && currentScanResult.isNullOrBlank() && !showingManagerTab) {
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
                onScanClick = { openBarcodeScanner() },
                onOmniboxBoundsInWindow = { topOmniboxBounds = it },
            )
        }

        // Browse keeps the address bar in-flow.
        if (overlay == OverlayPanel.None && (!currentState.isHome || showingManagerTab)) {
            AddressBar(
                title = when {
                    showingScripts -> EeStr.value.scripts
                    showingCookies -> EeStr.value.cookies
                    currentState.errorMessage != null ->
                        EeStr.value.pageLoadFailedTitle
                    currentState.title.isNotBlank() -> currentState.title
                    else -> currentState.url
                },
                url = when {
                    showingScripts -> UserScriptUrls.TAB_URL
                    showingCookies -> CookieUrls.TAB_URL
                    else -> currentState.url
                },
                isEditing = isEditing,
                editText = editText,
                sslState = when {
                    showingManagerTab -> SslDisplayState.None
                    currentState.sslState == SslState.Secure -> SslDisplayState.Secure
                    currentState.sslState == SslState.Insecure -> SslDisplayState.Insecure
                    else -> SslDisplayState.None
                },
                isLoading = !showingManagerTab && currentState.isLoading,
                loadingProgress = if (showingManagerTab) 0f else currentState.progress,
                isHomePage = false,
                textMode = settings.textMode,
                containerColor = if (chromeTone != null) chromeColor else Color.Unspecified,
                contentColor = chromeTone?.content ?: Color.Unspecified,
                mutedColor = chromeTone?.muted ?: Color.Unspecified,
                onStartEdit = {
                    closeFindInPage()
                    closeMarkPicker()
                    isEditing = true
                    editText = when {
                        showingScripts -> UserScriptUrls.TAB_URL
                        showingCookies -> CookieUrls.TAB_URL
                        else -> currentState.url
                    }
                },
                onEditTextChange = { editText = it },
                onSubmit = { navigate(it) },
                onCancelEdit = { isEditing = false },
                onReload = { webViewManager.reload() },
                onStopLoading = { webViewManager.stopLoading() },
                onSearchEngineClick = { showSearchPicker = true },
            )
        }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .background(
                    if (immersiveBrowse) chromeColor else EeColor.SurfaceContainerLowest,
                ),
        ) {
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
                            UiFeedback.toast(context, EeStr.value.downloadRestarted)
                        },
                        onCopyUrl = { item ->
                            UiFeedback.copyText(context, item.url, toastMessage = EeStr.value.urlCopied)
                        },
                        onShare = { item ->
                            val ok = downloadCoordinator.shareFile(context, item)
                            if (!ok) {
                                UiFeedback.toast(context, EeStr.value.fileMissingCannotShare)
                            }
                        },
                        onRename = { item, newName ->
                            scope.launch {
                                downloadCoordinator.renameFile(item, newName)
                                UiFeedback.toast(context, EeStr.value.renamed)
                            }
                        },
                        onDelete = { item, deleteLocalFile ->
                            scope.launch {
                                downloadCoordinator.delete(item, deleteLocalFile = deleteLocalFile)
                                UiFeedback.toast(
                                    context,
                                    if (deleteLocalFile) {
                                        EeStr.value.deletedRecordAndFile
                                    } else {
                                        EeStr.value.deletedRecordOnly
                                    },
                                )
                            }
                        },
                        onBatchDelete = { items, deleteLocalFile ->
                            scope.launch {
                                items.forEach {
                                    downloadCoordinator.delete(it, deleteLocalFile = deleteLocalFile)
                                }
                                UiFeedback.toast(
                                    context,
                                    EeStr.value.deletedItemsCount(items.size),
                                )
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
                            UiFeedback.toast(context, EeStr.value.downloadStartedShort)
                        },
                        onClear = { deleteLocalFiles ->
                            scope.launch {
                                downloadCoordinator.clearAll(deleteLocalFiles = deleteLocalFiles)
                                Toast.makeText(
                                    context,
                                    if (deleteLocalFiles) "已清空记录与文件" else "已清空记录",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        shareRunning = lanShareState.running,
                        onLanShare = {
                            if (lanShareState.running) {
                                lanShareController.stop()
                            } else {
                                when (lanShareController.start()) {
                                    LanShareController.StartResult.Started,
                                    LanShareController.StartResult.AlreadyRunning,
                                    -> overlay = OverlayPanel.LanShare
                                    LanShareController.StartResult.NoLanAddress -> {
                                        Toast.makeText(
                                            context,
                                            EeStr.value.lanShareNoWifi,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    LanShareController.StartResult.Failed -> {
                                        Toast.makeText(
                                            context,
                                            EeStr.value.lanShareFailed,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            }
                        },
                    )
                }
                OverlayPanel.LanShare -> {
                    LanSharePanel(
                        state = lanShareState,
                        onBack = { overlay = OverlayPanel.Downloads },
                        onCopy = {
                            if (lanShareState.url.isNotBlank()) {
                                UiFeedback.copyText(
                                    context,
                                    lanShareState.url,
                                    toastMessage = EeStr.value.lanShareCopied,
                                )
                            }
                        },
                        onStop = {
                            lanShareController.stop()
                            overlay = OverlayPanel.Downloads
                        },
                        onUploadEnabled = { enabled ->
                            lanShareController.setUploadEnabled(enabled)
                        },
                    )
                }
                OverlayPanel.Sniffer -> {
                    SnifferPanel(
                        resources = sniffResources,
                        onClose = { overlay = OverlayPanel.None },
                        onRefresh = {
                            webViewManager.collectPageResources { sniffResources = it }
                        },
                        onDownload = { item ->
                            val webView = webViewManager.getWebView(selectedTabId)
                            pendingDownload = PendingDownload(
                                url = item.url,
                                userAgent = webView?.settings?.userAgentString,
                                contentDisposition = null,
                                mimeType = item.mimeType,
                                contentLength = item.contentLength,
                                suggestedFileName = downloadCoordinator.guessFileName(
                                    item.url,
                                    null,
                                    item.mimeType,
                                ),
                                referer = item.pageUrl.ifBlank { currentState.url },
                            )
                        },
                        onCopyUrl = { url ->
                            copyToClipboard("sniff_url", url, EeStr.value.urlCopied)
                        },
                        onOpenUrl = { url ->
                            overlay = OverlayPanel.None
                            navigate(url)
                        },
                    )
                }
                OverlayPanel.Capture -> {
                    CapturePanel(
                        requests = captureRequests,
                        recording = captureRecording,
                        showPause = !captureExitOnReturn,
                        onClose = { leaveCaptureDetails() },
                        onTogglePause = {
                            if (webViewManager.isNetworkCaptureRecording()) {
                                webViewManager.pauseNetworkCapture()
                            } else {
                                webViewManager.resumeNetworkCapture()
                            }
                            captureRecording = webViewManager.isNetworkCaptureRecording()
                        },
                        onClear = {
                            captureTabId?.let { webViewManager.clearNetworkCapture(it) }
                            captureRequests = emptyList()
                        },
                        onReloadPage = { webViewManager.reload() },
                        onCopyUrl = { url ->
                            copyToClipboard("capture_url", url, EeStr.value.urlCopied)
                        },
                        onCopyCurl = { curl ->
                            copyToClipboard("capture_curl", curl, EeStr.value.urlCopied)
                        },
                        onOpenUrl = { url ->
                            leaveCaptureDetails()
                            navigate(url)
                        },
                    )
                }
                OverlayPanel.PageSource -> {
                    PageSourcePanel(
                        source = pageSourceHtml,
                        loading = pageSourceLoading,
                        onClose = {
                            overlay = OverlayPanel.None
                            pageSourceHtml = ""
                            pageSourceLoading = false
                        },
                        onCopy = {
                            copyToClipboard("page_source", pageSourceHtml, EeStr.value.textCopied)
                        },
                        onRefresh = {
                            pageSourceLoading = true
                            webViewManager.collectPageSource { html ->
                                pageSourceHtml = html
                                pageSourceLoading = false
                            }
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
                        onAdBlockAutoUpdate = { enabled ->
                            scope.launch { settingsStore.setAdBlockAutoUpdate(enabled) }
                        },
                        onReloadAdRules = {
                            adBlockEngine.updateSubscriptions()
                            Toast.makeText(
                                context,
                                "正在更新过滤规则",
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
                        onClearOnExitTabs = { enabled ->
                            scope.launch { settingsStore.setClearOnExitTabs(enabled) }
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
                        showingScripts && !isEditing -> {
                            ScriptManagerPanel(
                                scripts = userScripts,
                                onImport = {
                                    scriptImportLauncher.launch(
                                        arrayOf(
                                            "text/javascript",
                                            "application/javascript",
                                            "application/x-javascript",
                                            "text/plain",
                                            "*/*",
                                        ),
                                    )
                                },
                                onSave = { userScriptStore.upsert(it) },
                                onToggle = { id, enabled -> userScriptStore.setEnabled(id, enabled) },
                                onDelete = { userScriptStore.delete(it) },
                                newDraft = { userScriptStore.newDraft() },
                            )
                        }
                        showingCookies && !isEditing -> {
                            CookieManagerPanel(
                                groups = importedCookies,
                                onImport = {
                                    cookieImportLauncher.launch(
                                        arrayOf(
                                            "text/plain",
                                            "application/json",
                                            "*/*",
                                        ),
                                    )
                                },
                                onSave = { importedCookieStore.upsert(it) },
                                onToggle = { id, enabled -> importedCookieStore.setEnabled(id, enabled) },
                                onDelete = { importedCookieStore.delete(it) },
                                newDraft = { importedCookieStore.newDraft() },
                            )
                        }
                        isEditing || isSearchFlying -> {
                            if (isEditing) {
                                OmniboxSuggestPage(
                                    query = editText,
                                    bookmarks = bookmarks,
                                    history = history,
                                    searchEngineLabel = searchEngine.label,
                                    onSuggestionClick = { item ->
                                        navigate(item.url)
                                    },
                                )
                            } else if (currentState.isHome) {
                                // Keep home under the fly animation so layout stays stable.
                                HomePage(
                                    shortcuts = homeShortcuts,
                                    onActivateSearch = { activateHomeSearch() },
                                    searchFieldAlpha = (1f - searchFlyProgress).coerceIn(0f, 1f),
                                    searchFieldEnabled = false,
                                    onSearchFieldBoundsInWindow = { homeSearchBounds = it },
                                    onShortcutClick = { navigate(it.url) },
                                    onShortcutEdit = { _, _, _ -> },
                                    onShortcutDelete = { },
                                    onShortcutReorder = { },
                                )
                            }
                        }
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
                        !currentScanResult.isNullOrBlank() -> {
                            ScanResultPage(
                                result = currentScanResult.orEmpty(),
                                containerColor = if (chromeTone != null) chromeColor else EeColor.Background,
                                contentColor = chromeTone?.content ?: Color.Unspecified,
                            )
                        }
                        currentState.isHome -> {
                            HomePage(
                                shortcuts = homeShortcuts,
                                onActivateSearch = { activateHomeSearch() },
                                searchFieldAlpha = 1f,
                                searchFieldEnabled = !isSearchFlying,
                                onSearchFieldBoundsInWindow = { homeSearchBounds = it },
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
                            val reserveHintSlot = !hideBrowserChrome && (
                                pendingMediaPermission != null ||
                                    pendingGeolocation != null ||
                                    (captureActive && captureTabId == selectedTabId) ||
                                    (
                                        currentState.slowLoadHint &&
                                            (currentState.isLoading || currentState.awaitingFirstPaint)
                                        )
                                )
                            Box(modifier = Modifier.fillMaxSize()) {
                                WebViewHost(
                                    webView = webView,
                                    onSwipeBack = { handleBrowseBack() },
                                    onSwipeForward = { webViewManager.goForward() },
                                    onPullRefresh = { webViewManager.reload() },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(
                                            bottom = if (reserveHintSlot) {
                                                EeSpacing.HintBarHeight
                                            } else {
                                                0.dp
                                            },
                                        ),
                                )
                                if (currentState.awaitingFirstPaint && textModeHoldBitmap == null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(
                                                bottom = if (reserveHintSlot) {
                                                    EeSpacing.HintBarHeight
                                                } else {
                                                    0.dp
                                                },
                                            )
                                            .background(EeColor.Background),
                                    )
                                }
                                textModeHoldBitmap?.let { hold ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(EeColor.Background),
                                    ) {
                                        Image(
                                            bitmap = hold.asImageBitmap(),
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.FillBounds,
                                        )
                                    }
                                }
                                if (pendingMediaPermission != null && !hideBrowserChrome) {
                                    val pending = pendingMediaPermission
                                    if (pending != null) {
                                        val host = geolocationHost(pending.origin)
                                        MediaPermissionHintBar(
                                            message = EeStr.value.mediaUi.message(
                                                host,
                                                WebMediaPermissions.wantsCamera(pending.resources),
                                                WebMediaPermissions.wantsMicrophone(pending.resources),
                                            ),
                                            onAllow = {
                                                val needed = WebMediaPermissions.androidPermissionsFor(pending.resources)
                                                val missing = needed.filter { permission ->
                                                    ContextCompat.checkSelfPermission(
                                                        context,
                                                        permission,
                                                    ) != PackageManager.PERMISSION_GRANTED
                                                }
                                                if (missing.isEmpty()) {
                                                    finishMediaPermission(allow = true)
                                                } else {
                                                    mediaPermissionLauncher.launch(missing.toTypedArray())
                                                }
                                            },
                                            onDeny = { finishMediaPermission(allow = false) },
                                            modifier = Modifier.align(Alignment.BottomCenter),
                                        )
                                    }
                                } else if (pendingGeolocation != null && !hideBrowserChrome) {
                                    val pending = pendingGeolocation
                                    if (pending != null) {
                                        GeolocationHintBar(
                                            host = geolocationHost(pending.origin),
                                            onAllow = {
                                                if (hasLocationPermission()) {
                                                    finishGeolocation(allow = true, retain = !pending.isPrivate)
                                                } else {
                                                    locationPermissionLauncher.launch(
                                                        arrayOf(
                                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                                        ),
                                                    )
                                                }
                                            },
                                            onDeny = {
                                                finishGeolocation(allow = false, retain = !pending.isPrivate)
                                            },
                                            modifier = Modifier.align(Alignment.BottomCenter),
                                        )
                                    }
                                } else if (captureActive && captureTabId == selectedTabId && !hideBrowserChrome) {
                                    CaptureHintBar(
                                        recording = captureRecording,
                                        onDetails = { overlay = OverlayPanel.Capture },
                                        onTogglePause = {
                                            if (webViewManager.isNetworkCaptureRecording()) {
                                                webViewManager.pauseNetworkCapture()
                                            } else {
                                                webViewManager.resumeNetworkCapture()
                                            }
                                            captureRecording = webViewManager.isNetworkCaptureRecording()
                                        },
                                        onStop = {
                                            webViewManager.pauseNetworkCapture()
                                            captureRecording = false
                                            captureExitOnReturn = true
                                            overlay = OverlayPanel.Capture
                                        },
                                        modifier = Modifier.align(Alignment.BottomCenter),
                                    )
                                } else if (currentState.slowLoadHint &&
                                    (currentState.isLoading || currentState.awaitingFirstPaint)
                                ) {
                                    SlowLoadHint(
                                        onStop = { webViewManager.stopLoading() },
                                        onReload = { webViewManager.reload() },
                                        modifier = Modifier.align(Alignment.BottomCenter),
                                    )
                                }
                            }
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
                        pageSearchEnabled = !currentState.isHome && !showingManagerTab,
                        textMode = settings.textMode,
                        onDismissRequest = { showMenu = false },
                        onAction = { action ->
                            showMenu = false
                            when (action) {
                                BrowserMenuAction.BookmarksHistory -> {
                                    libraryTab = LibraryTab.Bookmarks
                                    overlay = OverlayPanel.Library
                                }
                                BrowserMenuAction.History -> {
                                    libraryTab = LibraryTab.History
                                    overlay = OverlayPanel.Library
                                }
                                BrowserMenuAction.PageSearch -> {
                                    if (!currentState.isHome) {
                                        closeMarkPicker()
                                        isEditing = false
                                        findInPageOpen = true
                                    }
                                }
                                BrowserMenuAction.MarkAd -> {
                                    if (!currentState.isHome) {
                                        closeFindInPage()
                                        isEditing = false
                                        markPickerOpen = true
                                        markCount = webViewManager.elementMarkCount()
                                        webViewManager.startElementMarkPicker()
                                    }
                                }
                                BrowserMenuAction.TextMode -> {
                                    if (!currentState.isHome) {
                                        val enable = !settings.textMode
                                        if (enable) {
                                            textModeAnchorTab = selectedTabId
                                            textModeAnchorUrl = currentState.url
                                        } else {
                                            textModeAnchorTab = null
                                            textModeAnchorUrl = null
                                        }
                                        scope.launch { settingsStore.setTextMode(enable) }
                                        webViewManager.setTextMode(enable, reloadPages = true)
                                    }
                                }
                                BrowserMenuAction.ImageMode -> {
                                    if (!currentState.isHome) {
                                        closeFindInPage()
                                        closeMarkPicker()
                                        isEditing = false
                                        webViewManager.collectPageImages { urls, userAgent, referer ->
                                            if (urls.isEmpty()) {
                                                Toast.makeText(
                                                    context,
                                                    EeStr.value.imageModeEmpty,
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            } else {
                                                imageGalleryUserAgent = userAgent
                                                imageGalleryReferer = referer
                                                imageModeAnchorTab = selectedTabId
                                                imageModeAnchorUrl = currentState.url
                                                imageGalleryUrls = urls
                                            }
                                        }
                                    }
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
                                BrowserMenuAction.ResourceSniff -> {
                                    if (!currentState.isHome) {
                                        closeFindInPage()
                                        closeMarkPicker()
                                        isEditing = false
                                        overlay = OverlayPanel.Sniffer
                                        webViewManager.collectPageResources { sniffResources = it }
                                    }
                                }
                                BrowserMenuAction.Scripts -> {
                                    openScriptsTab()
                                }
                                BrowserMenuAction.Cookies -> {
                                    openCookiesTab()
                                }
                                BrowserMenuAction.PageSource -> {
                                    if (!currentState.isHome) {
                                        closeFindInPage()
                                        closeMarkPicker()
                                        isEditing = false
                                        pageSourceHtml = ""
                                        pageSourceLoading = true
                                        overlay = OverlayPanel.PageSource
                                        webViewManager.collectPageSource { html ->
                                            pageSourceHtml = html
                                            pageSourceLoading = false
                                        }
                                    }
                                }
                                BrowserMenuAction.NetworkCapture -> {
                                    if (!currentState.isHome) {
                                        closeFindInPage()
                                        closeMarkPicker()
                                        isEditing = false
                                        overlay = OverlayPanel.None
                                        if (captureActive && captureTabId != selectedTabId) {
                                            stopCaptureSession()
                                        }
                                        webViewManager.clearNetworkCapture(selectedTabId)
                                        webViewManager.startNetworkCapture(selectedTabId)
                                        captureRequests = emptyList()
                                        captureRecording = true
                                        captureActive = true
                                        captureTabId = selectedTabId
                                        captureExitOnReturn = false
                                    }
                                }
                                BrowserMenuAction.Fullscreen -> {
                                    closeFindInPage()
                                    closeMarkPicker()
                                    isEditing = false
                                    pageFullscreen = true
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
                        appLabel = targetExternalUri?.let { externalAppNavigator.label(it) }.orEmpty(),
                        urlPreview = targetExternalUri?.toString().orEmpty(),
                        onAllow = { rememberChoice ->
                            val uri = pendingExternalUri
                            pendingExternalUri = null
                            if (uri != null) {
                                if (rememberChoice) externalAppNavigator.remember(uri, allow = true)
                                launchExternalUri(uri)
                            }
                        },
                        onDeny = { rememberChoice ->
                            val uri = pendingExternalUri
                            pendingExternalUri = null
                            if (uri != null && rememberChoice) {
                                externalAppNavigator.remember(uri, allow = false)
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
                                referer = currentState.url,
                            )
                        },
                    )
                }
            }
            if (!currentScanResult.isNullOrBlank() && overlay == OverlayPanel.None && !hideBrowserChrome) {
                ScanResultHintBar(
                    onCopy = {
                        copyToClipboard("scan_result", currentScanResult.orEmpty(), EeStr.value.textCopied)
                    },
                    onSearch = { searchScanResult(currentScanResult.orEmpty()) },
                    onVisit = {
                        val payload = currentScanResult.orEmpty()
                        if (payload.isNotBlank()) navigate(payload)
                    },
                    containerColor = if (chromeTone != null) chromeColor else EeColor.Background,
                    contentColor = chromeTone?.content ?: Color.Unspecified,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        if (overlay == OverlayPanel.None && !hideBrowserChrome) {
            val showFindBar = findInPageOpen && !showMenu && !currentState.isHome
            val showMarkBar = markPickerOpen && !showMenu && !currentState.isHome
            if (showFindBar) {
                FindInPageBar(
                    query = findQuery,
                    activeMatch = findActiveMatch,
                    matchCount = findMatchCount,
                    onQueryChange = { findQuery = it },
                    onFindNext = { webViewManager.findNextInPage(forward = true) },
                    onFindPrev = { webViewManager.findNextInPage(forward = false) },
                    onClose = { closeFindInPage() },
                    containerColor = if (chromeTone != null) chromeColor else Color.Unspecified,
                    contentColor = chromeTone?.content ?: Color.Unspecified,
                    mutedColor = chromeTone?.muted ?: Color.Unspecified,
                )
            }
            if (showMarkBar) {
                ElementMarkBar(
                    markCount = markCount,
                    onRelease = { confirmReleaseMarks = true },
                    onDone = { closeMarkPicker() },
                    containerColor = if (chromeTone != null) chromeColor else Color.Unspecified,
                    contentColor = chromeTone?.content ?: Color.Unspecified,
                    mutedColor = chromeTone?.muted ?: Color.Unspecified,
                )
            }
            if (!imeVisible) {
                BottomToolbar(
                        containerColor = if (chromeTone != null) chromeColor else Color.Unspecified,
                        contentColor = chromeTone?.muted ?: Color.Unspecified,
                        mode = if (showMenu) {
                            BottomToolbarMode.Menu(
                        isNightMode = settings.uiNightMode,
                        pageActionsEnabled = !currentState.isHome && !showingManagerTab,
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
                        canGoBack = currentState.canGoBack || !currentState.isHome || showingScanResult || showingManagerTab,
                        canGoForward = currentState.canGoForward,
                        tabCount = tabs.size.coerceAtLeast(1),
                        isPrivateTab = currentTab?.isPrivate == true,
                        onBack = { handleBrowseBack() },
                        onForward = { webViewManager.goForward() },
                        onHome = {
                            showTabs = false
                            scanResults.remove(selectedTabId)
                            if (showingManagerTab) {
                                leaveManagerTabToHome()
                            } else {
                                webViewManager.setActiveTab(selectedTabId)
                                webViewManager.goHome(allowReturnToPage = true)
                                isEditing = false
                            }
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
    }

        if (hideBrowserChrome) {
            BrowserIconButton(
                imageVector = EeIcons.FullscreenExit,
                contentDescription = EeStr.value.exitFullscreen,
                onClick = { pageFullscreen = false },
                tint = EeColor.TextPrimary,
                iconSize = 20.dp,
                hitSize = 40.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .clip(CircleShape)
                    .background(EeColor.SurfaceContainerLowest.copy(alpha = 0.82f)),
            )
        }

        if (searchFlyProgress >= 0f) {
            HomeSearchFlyOverlay(
                progress = searchFlyProgress,
                start = homeSearchBounds,
                end = topOmniboxBounds,
            )
        }
    }

    pendingDownload?.let { pending ->
        DownloadConfirmDialog(
            pending = pending,
            onCopyUrl = { url ->
                if (url.length > 64 * 1024) {
                    UiFeedback.toast(context, EeStr.value.linkTooLongToCopy)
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
                    referer = pending.referer,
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

    if (confirmReleaseMarks) {
        BrowserDialog(
            title = EeStr.value.releaseAdMarksTitle,
            message = EeStr.value.releaseAdMarksMessage,
            confirmText = EeStr.value.releaseAdMarks,
            confirmDestructive = true,
            onConfirm = {
                webViewManager.clearElementMarks()
                markCount = 0
                confirmReleaseMarks = false
            },
            onDismiss = { confirmReleaseMarks = false },
        )
    }

    imageGalleryUrls?.let { urls ->
        PageImageGallery(
            urls = urls,
            userAgent = imageGalleryUserAgent,
            referer = imageGalleryReferer,
            onClose = { exitImageMode() },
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
