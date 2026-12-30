package com.ee.browser.core.webview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import com.ee.browser.core.common.TabTitles
import com.ee.browser.core.common.UrlUtils
import com.ee.browser.core.navigation.BrowserController
import com.ee.browser.core.navigation.UrlRouter
import com.ee.browser.core.security.SslState
import com.ee.browser.feature.adblock.AdBlockEngine
import com.ee.browser.feature.adblock.ElementMarkHelper
import com.ee.browser.feature.night.NightModeController
import com.ee.browser.feature.capture.CapturedRequest
import com.ee.browser.feature.capture.NetworkCapture
import com.ee.browser.feature.pagemode.PageTextModeController
import com.ee.browser.feature.sniff.ResourceSniffer
import com.ee.browser.feature.sniff.SniffedResource
import com.ee.browser.feature.ua.UaManager
import com.ee.browser.feature.cookie.ImportedCookieStore
import com.ee.browser.feature.userscript.UserScriptStore
import com.ee.browser.ui.theme.EeStr
import org.json.JSONArray
import org.json.JSONTokener

/**
 * Owns WebView instances (one per tab). UI talks through [BrowserController]
 * and observes [TabWebState] snapshots via [onStateChanged].
 */
class WebViewManager(
    context: Context,
    private val onStateChanged: (TabWebState) -> Unit,
    private val uaManager: UaManager,
    private val adBlockEngine: AdBlockEngine,
    private val nightModeController: NightModeController,
    private val userScriptStore: UserScriptStore,
    private val importedCookieStore: ImportedCookieStore,
) : BrowserController {

    private val elementMarkHelper = ElementMarkHelper(context)
    private val resourceSniffer = ResourceSniffer()
    private val networkCapture = NetworkCapture()
    private val pageTextModeController = PageTextModeController().also { controller ->
        controller.onReaderNavigated = { tabId, url, title ->
            if (states[tabId]?.isHome != true) {
                updateState(tabId) {
                    it.copy(
                        url = url,
                        title = title.ifBlank { it.title },
                        isHome = false,
                    )
                }
            }
        }
    }

    private val appContext = context.applicationContext
    private val webViews = linkedMapOf<String, WebView>()
    private val states = linkedMapOf<String, TabWebState>()
    private val useDesktopUaByTab = mutableMapOf<String, Boolean>()
    private val hiddenOldUrls = mutableMapOf<String, String>()
    private val revealRunnables = mutableMapOf<String, Runnable>()
    private val slowHintRunnables = mutableMapOf<String, Runnable>()
    /** Last progress sample used to detect a stalled load ("仍未变化"). */
    private val lastProgressSample = mutableMapOf<String, Float>()
    /**
     * WebView history indices after which the user visited Home before loading the next page.
     * For example, Home -> Page1 (idx 0) -> Home -> Page2 (idx 1) records marker 0.
     */
    private val homeMarkers = mutableMapOf<String, MutableSet<Int>>()
    /**
     * When the tab is currently displaying an intermediate Home screen sitting between
     * history index [marker] and [marker + 1], this holds [marker].
     */
    private val activeHomeMarker = mutableMapOf<String, Int>()
    /**
     * Home opened via the Home button while a page is still loaded in the WebView.
     * Back dismisses Home and reveals that same page (no WebView.goBack()).
     */
    private val homeOverlayReturn = mutableMapOf<String, Boolean>()
    @Volatile
    var activeTabId: String? = null
        private set

    /** Invoked when WebView requests a download. */
    var onDownloadRequested: (
        (
            url: String,
            userAgent: String?,
            contentDisposition: String?,
            mimeType: String?,
            contentLength: Long,
        ) -> Unit
    )? = null

    /** Invoked when HTML5 video enters or exits fullscreen. */
    var onEnterFullscreen: ((View, WebChromeClient.CustomViewCallback) -> Unit)? = null
    var onExitFullscreen: (() -> Unit)? = null

    /** Invoked when a non-http(s) external scheme (e.g. tg://, intent://, mailto:) is tapped. */
    var onExternalUri: ((Uri) -> Unit)? = null

    /** Invoked when the user long-presses an image or hyperlink in the page. */
    var onContextMenu: ((WebContextMenu) -> Unit)? = null

    /**
     * Invoked for `<input type="file">`. Return true if the host will deliver a result
     * (or cancellation) to [ValueCallback]; false to let WebView use the default (none).
     */
    var onShowFileChooser: (
        (
            filePathCallback: ValueCallback<Array<Uri>>,
            fileChooserParams: WebChromeClient.FileChooserParams,
        ) -> Boolean
    )? = null

    /** Invoked when a page requests HTML5 geolocation for [origin]. */
    var onGeolocationPrompt: (
        (
            tabId: String,
            origin: String,
            callback: GeolocationPermissions.Callback,
        ) -> Unit
    )? = null

    var onGeolocationHidePrompt: (() -> Unit)? = null

    /** Invoked when a page requests camera, microphone, or other WebView resources. */
    var onMediaPermissionRequest: (
        (
            tabId: String,
            request: PermissionRequest,
        ) -> Unit
    )? = null

    var onMediaPermissionCanceled: ((request: PermissionRequest) -> Unit)? = null

    /**
     * Site favicon from a real page visit. Caller owns [Bitmap] and should recycle
     * after persisting. Not invoked for private tabs.
     */
    var onFaviconReceived: ((pageUrl: String, icon: Bitmap) -> Unit)? = null

    /**
     * `window.open` / target=_blank. Host must create a tab WebView, assign it to
     * [Message.obj] as [WebView.WebViewTransport], then [Message.sendToTarget].
     */
    var onCreatePopupWindow: (
        (
            openerTabId: String,
            isUserGesture: Boolean,
            resultMsg: Message,
        ) -> Boolean
    )? = null

    /** `window.close()` from a popup WebView. */
    var onClosePopupWindow: ((tabId: String) -> Unit)? = null

    /** Find-in-page results for the active tab. [activeMatchOrdinal] is 0-based. */
    var onFindResult: (
        (
            activeMatchOrdinal: Int,
            numberOfMatches: Int,
            isDoneCounting: Boolean,
        ) -> Unit
    )? = null

    /**
     * Video-play gesture followed by a main-frame navigation (ad jump).
     * Return true if a new tab was opened for [url].
     */
    var onOpenUrlInNewTab: ((openerTabId: String, url: String) -> Boolean)? = null

    fun getState(tabId: String): TabWebState =
        states[tabId] ?: TabWebState(tabId = tabId)

    fun getWebView(tabId: String): WebView? = webViews[tabId]

    fun activePageUrl(): String =
        activeTabId?.let { id -> states[id]?.url?.ifBlank { null } ?: webViews[id]?.url }.orEmpty()

    fun allWebViews(): Collection<WebView> = webViews.values

    fun findAllInPage(query: String) {
        val webView = activeTabId?.let { webViews[it] } ?: return
        if (query.isBlank()) {
            webView.clearMatches()
            onFindResult?.invoke(0, 0, true)
            return
        }
        webView.findAllAsync(query)
    }

    fun findNextInPage(forward: Boolean) {
        activeTabId?.let { webViews[it] }?.findNext(forward)
    }

    fun clearFindMatches() {
        webViews.values.forEach { it.clearMatches() }
        onFindResult?.invoke(0, 0, true)
    }

    fun startElementMarkPicker() {
        val tabId = activeTabId ?: return
        val webView = webViews[tabId] ?: return
        val privateSession = states[tabId]?.isPrivate == true
        elementMarkHelper.bindPending(webView, privateSession)
        elementMarkHelper.startPicker(webView)
    }

    fun stopElementMarkPicker() {
        elementMarkHelper.stopPicker(null)
        webViews.values.forEach { elementMarkHelper.stopPicker(it) }
    }

    fun elementMarkCount(): Int {
        val tabId = activeTabId ?: return 0
        val webView = webViews[tabId] ?: return 0
        return elementMarkHelper.markCount(webView.url, states[tabId]?.isPrivate == true)
    }

    fun clearElementMarks() {
        val tabId = activeTabId ?: return
        val webView = webViews[tabId] ?: return
        elementMarkHelper.clearMarks(webView, webView.url, states[tabId]?.isPrivate == true)
    }

    fun setOnElementMarked(listener: (() -> Unit)?) {
        elementMarkHelper.onMarked = listener
    }

    fun scrollFocusedInputIntoView() {
        val webView = activeTabId?.let { webViews[it] } ?: return
        scrollFocusedInputIntoView(webView)
    }

    private fun scrollFocusedInputIntoView(webView: WebView) {
        webView.evaluateJavascript(SCROLL_FOCUSED_INPUT_JS, null)
    }

    fun setActiveTab(tabId: String) {
        activeTabId = tabId
        states[tabId]?.let(onStateChanged)
    }

    fun ensureTab(tabId: String, isPrivate: Boolean) {
        if (!states.containsKey(tabId)) {
            val initial = TabWebState(tabId = tabId, isPrivate = isPrivate, isHome = true)
            states[tabId] = initial
            onStateChanged(initial)
        } else if (states[tabId]?.isPrivate != isPrivate) {
            updateState(tabId) { it.copy(isPrivate = isPrivate) }
        }
    }

    /**
     * Leave the Compose Home surface before a child/popup navigation so
     * [handleEvent] does not drop WebView callbacks (which are ignored while isHome).
     * Used for window.open (URL arrives via WebViewTransport) and video-ad new tabs.
     */
    fun leaveHomeForNavigation(tabId: String, provisionalUrl: String? = null) {
        val webView = webViews[tabId]
        if (webView != null) {
            cancelPendingReveal(tabId, webView)
            hiddenOldUrls[tabId] = webView.url.orEmpty()
            webView.visibility = View.INVISIBLE
        }
        val url = provisionalUrl?.trim().orEmpty()
        updateState(tabId) {
            it.copy(
                isHome = false,
                errorMessage = null,
                url = url.ifBlank { it.url },
                title = when {
                    url.isNotBlank() -> url
                    it.title.isNotBlank() && !it.isHome -> it.title
                    else -> "打开的页面"
                },
                isLoading = true,
                progress = 0f,
                awaitingFirstPaint = true,
                slowLoadHint = false,
            )
        }
        armSlowLoadHint(tabId)
    }

    fun applyUserAgent(tabId: String, useDesktopUa: Boolean) {
        useDesktopUaByTab[tabId] = useDesktopUa
        val webView = webViews[tabId] ?: return
        uaManager.applyTo(webView, useDesktopUa)
    }

    fun reapplyUserAgents(desktopByTab: Map<String, Boolean>) {
        desktopByTab.forEach { (tabId, useDesktop) ->
            useDesktopUaByTab[tabId] = useDesktop
        }
        webViews.forEach { (tabId, webView) ->
            uaManager.applyTo(webView, useDesktopUaByTab[tabId] == true)
        }
    }

    fun reapplyPageNightToAll() {
        webViews.values.forEach { nightModeController.applyPageNightIfNeeded(it) }
    }

    fun isTextModeEnabled(): Boolean = pageTextModeController.enabled

    fun isTextModeKeepingUrl(): Boolean = pageTextModeController.keepingUrlChange

    fun setOnTextModeHold(listener: ((Bitmap?) -> Unit)?) {
        pageTextModeController.captureHoldFrame = { captureActiveWebView() }
        pageTextModeController.onHoldFrame = listener
    }

    private fun captureActiveWebView(): Bitmap? {
        val webView = activeTabId?.let { webViews[it] } ?: return null
        val width = webView.width
        val height = webView.height
        if (width <= 0 || height <= 0) return null
        return runCatching {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                webView.draw(Canvas(bitmap))
            }
        }.getOrNull()
    }

    fun setTextMode(enabled: Boolean, reloadPages: Boolean) {
        pageTextModeController.enabled = enabled
        webViews.forEach { (tabId, view) ->
            pageTextModeController.applyPageIfNeeded(view)
            val state = states[tabId]
            if (reloadPages && state != null && !state.isHome && !view.url.isNullOrBlank()) {
                view.reload()
            }
        }
    }

    fun collectPageImages(onResult: (urls: List<String>, userAgent: String, referer: String) -> Unit) {
        val webView = activeTabId?.let { webViews[it] }
        if (webView == null) {
            onResult(emptyList(), "", "")
            return
        }
        val userAgent = webView.settings.userAgentString.orEmpty()
        val referer = webView.url.orEmpty()
        webView.evaluateJavascript(PageTextModeController.COLLECT_IMAGES_JS) { raw ->
            onResult(parseImageUrls(raw), userAgent, referer)
        }
    }

    fun collectPageSource(onResult: (String) -> Unit) {
        val tabId = activeTabId
        val webView = tabId?.let { webViews[it] }
        if (webView == null) {
            onResult("")
            return
        }
        webView.evaluateJavascript(PAGE_SOURCE_PREPARE_JS) { rawLength ->
            val length = decodeJsNumber(rawLength)
            if (length <= 0) {
                webView.evaluateJavascript(PAGE_SOURCE_CLEAR_JS, null)
                onResult("")
                return@evaluateJavascript
            }
            readPageSourceChunks(webView, length, StringBuilder(length.coerceAtMost(256 * 1024)), 0, onResult)
        }
    }

    fun collectPageResources(onResult: (List<SniffedResource>) -> Unit) {
        val tabId = activeTabId
        if (tabId == null) {
            onResult(emptyList())
            return
        }
        val webView = webViews[tabId]
        if (webView == null) {
            onResult(resourceSniffer.snapshot(tabId))
            return
        }
        val pageUrl = webView.url.orEmpty()
        webView.evaluateJavascript(ResourceSniffer.COLLECT_JS) { raw ->
            resourceSniffer.addDomUrls(tabId, pageUrl, parseImageUrls(raw))
            onResult(resourceSniffer.snapshot(tabId))
        }
    }

    fun startNetworkCapture(tabId: String) {
        networkCapture.start(tabId)
    }

    fun pauseNetworkCapture() {
        networkCapture.pause()
    }

    fun resumeNetworkCapture() {
        networkCapture.resume()
    }

    fun stopNetworkCapture() {
        networkCapture.stop()
    }

    fun isNetworkCaptureRecording(): Boolean = networkCapture.recording

    fun networkCaptureSnapshot(tabId: String): List<CapturedRequest> =
        networkCapture.snapshot(tabId)

    fun clearNetworkCapture(tabId: String) {
        networkCapture.clear(tabId)
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun onHostPaused() {
        webViews.values.forEach { view ->
            runCatching { view.onPause() }
        }
    }

    fun onHostResumed() {
        webViews.values.forEach { view ->
            runCatching { view.onResume() }
        }
    }

    fun obtainWebView(
        tabId: String,
        isPrivate: Boolean,
        useDesktopUa: Boolean = useDesktopUaByTab[tabId] == true,
    ): WebView {
        ensureTab(tabId, isPrivate)
        val uaChanged = useDesktopUaByTab[tabId] != useDesktopUa
        useDesktopUaByTab[tabId] = useDesktopUa
        webViews[tabId]?.let { existing ->
            if (uaChanged) {
                uaManager.applyTo(existing, useDesktopUa)
            }
            pageTextModeController.applySettings(existing)
            return existing
        }

        val webView = WebView(appContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            // Crisper scroll feel: no glow/stretch chrome at the edges.
            overScrollMode = View.OVER_SCROLL_NEVER
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = !isPrivate
            settings.cacheMode = if (isPrivate) {
                WebSettings.LOAD_NO_CACHE
            } else {
                WebSettings.LOAD_DEFAULT
            }
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            // Allow custom/async JS players to call video.play() after tapping overlay controls.
            settings.mediaPlaybackRequiresUserGesture = false
            settings.allowContentAccess = true
            settings.allowFileAccess = true
            settings.setGeolocationEnabled(true)
            settings.setSupportMultipleWindows(true)
            // Needed so gesture-triggered window.open (ad / share popups) reaches onCreateWindow.
            settings.javaScriptCanOpenWindowsAutomatically = true

            CookieManager.getInstance().setAcceptThirdPartyCookies(this, !isPrivate)

            uaManager.applyTo(this, useDesktopUa)
            nightModeController.applyBaseSettings(this)
            pageTextModeController.applySettings(this)

            addJavascriptInterface(VideoNavHelper.bridgeFor(tabId), "EeVideoNav")
            addJavascriptInterface(elementMarkHelper.bridge(), "EeAdMark")
            addJavascriptInterface(pageTextModeController.bridgeFor(tabId), "EeTextMode")
            adBlockEngine.setupWebView(this)
            addOnLayoutChangeListener { view, _, _, _, bottom, _, _, _, oldBottom ->
                if (bottom < oldBottom && view.hasFocus()) {
                    view.post { scrollFocusedInputIntoView(view as WebView) }
                }
            }

            webViewClient = EeWebViewClient(
                tabId = tabId,
                onEvent = ::handleEvent,
                interceptRequest = { view, request ->
                    val blocked = adBlockEngine.intercept(view, request)
                    // shouldInterceptRequest runs off the main thread; never touch WebView here.
                    val pageUrl = states[tabId]?.url
                    networkCapture.observe(tabId, pageUrl, request, blocked != null)
                    if (blocked == null) {
                        resourceSniffer.observe(tabId, pageUrl, request)
                    }
                    blocked
                },
                onBeforeMainFrameNavigation = { url ->
                    importedCookieStore.applyForUrl(url, states[tabId]?.isPrivate == true)
                },
                onPageStartedFilter = { view, url ->
                    importedCookieStore.applyForUrl(url, states[tabId]?.isPrivate == true)
                    adBlockEngine.performScript(view, url)
                },
                onPageReady = { view, url ->
                    nightModeController.applyPageNightIfNeeded(view)
                    pageTextModeController.applyPageIfNeeded(view)
                    userScriptStore.injectInto(view, url)
                    VideoNavHelper.installHooks(view)
                    PageZoomHelper.enable(view)
                    val privateSession = states[tabId]?.isPrivate == true
                    elementMarkHelper.applySavedMarks(view, url, privateSession)
                    if (elementMarkHelper.pickerActive && tabId == activeTabId) {
                        elementMarkHelper.bindPending(view, privateSession)
                        elementMarkHelper.startPicker(view)
                    }
                },
                onExternalUri = { uri ->
                    onExternalUri?.invoke(uri)
                },
                onOpenInNewTab = { url ->
                    onOpenUrlInNewTab?.invoke(tabId, url) == true
                },
            )
            webChromeClient = EeWebChromeClient(
                tabId = tabId,
                onEvent = ::handleEvent,
                onEnterFullscreen = { view, callback ->
                    onEnterFullscreen?.invoke(view, callback)
                },
                onExitFullscreen = {
                    onExitFullscreen?.invoke()
                },
                onShowFileChooser = { callback, params ->
                    onShowFileChooser?.invoke(callback, params) == true
                },
                onCreateWindow = { _, isUserGesture, resultMsg ->
                    if (pageTextModeController.enabled) {
                        false
                    } else {
                        onCreatePopupWindow?.invoke(tabId, isUserGesture, resultMsg) == true
                    }
                },
                onCloseWindow = {
                    onClosePopupWindow?.invoke(tabId)
                },
                onGeolocationPrompt = { origin, callback ->
                    val handler = onGeolocationPrompt
                    if (handler == null) {
                        callback.invoke(origin, false, false)
                    } else {
                        handler(tabId, origin, callback)
                    }
                },
                onGeolocationHidePrompt = {
                    onGeolocationHidePrompt?.invoke()
                },
                onMediaPermissionRequest = { request ->
                    val handler = onMediaPermissionRequest
                    if (handler == null) {
                        request.deny()
                    } else {
                        handler(tabId, request)
                    }
                },
                onMediaPermissionCanceled = { request ->
                    onMediaPermissionCanceled?.invoke(request)
                },
            )
            setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
                if (tabId == activeTabId) {
                    onFindResult?.invoke(activeMatchOrdinal, numberOfMatches, isDoneCounting)
                }
            }
            setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
                onDownloadRequested?.invoke(
                    url,
                    userAgent,
                    contentDisposition,
                    mimeType,
                    contentLength,
                )
            }
            setOnLongClickListener { view ->
                handleLongClick(view as WebView)
            }
            isLongClickable = true
        }
        webViews[tabId] = webView
        return webView
    }

    private fun handleLongClick(webView: WebView): Boolean {
        val result = webView.hitTestResult
        val extra = result.extra?.trim().orEmpty()
        return when (result.type) {
            WebView.HitTestResult.IMAGE_TYPE -> {
                if (extra.isBlank()) return false
                onContextMenu?.invoke(WebContextMenu.Image(imageUrl = extra))
                true
            }
            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                if (extra.isBlank()) return false
                val href = requestFocusNode(webView)
                onContextMenu?.invoke(
                    WebContextMenu.Image(
                        imageUrl = extra,
                        linkUrl = href.url?.takeIf { it.isNotBlank() && it != extra },
                    ),
                )
                true
            }
            WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                val href = requestFocusNode(webView)
                val url = href.url?.takeIf { it.isNotBlank() } ?: extra.takeIf { it.isNotBlank() }
                if (url.isNullOrBlank()) return false
                val text = href.title?.trim().orEmpty().ifBlank { url }
                onContextMenu?.invoke(WebContextMenu.Link(url = url, text = text))
                true
            }
            else -> false
        }
    }

    private data class FocusNodeHref(
        val url: String?,
        val title: String?,
        val src: String?,
    )

    private fun requestFocusNode(webView: WebView): FocusNodeHref {
        val handler = Handler(Looper.getMainLooper())
        val message = Message.obtain(handler)
        return runCatching {
            webView.requestFocusNodeHref(message)
            val data = message.data
            FocusNodeHref(
                url = data.getString("url"),
                title = data.getString("title"),
                src = data.getString("src"),
            )
        }.getOrElse { FocusNodeHref(null, null, null) }
    }

    fun destroyTab(tabId: String) {
        cancelSlowLoadHint(tabId)
        val webView = webViews.remove(tabId)
        if (webView != null) {
            cancelPendingReveal(tabId, webView)
        }
        hiddenOldUrls.remove(tabId)
        lastProgressSample.remove(tabId)
        homeMarkers.remove(tabId)
        activeHomeMarker.remove(tabId)
        homeOverlayReturn.remove(tabId)
        VideoNavHelper.clear(tabId)
        resourceSniffer.clear(tabId)
        networkCapture.clear(tabId)
        if (networkCapture.recordingTabId == tabId) {
            networkCapture.stop()
        }
        val wasPrivate = states[tabId]?.isPrivate == true
        states.remove(tabId)
        useDesktopUaByTab.remove(tabId)
        webView?.apply {
            stopLoading()
            if (wasPrivate) {
                clearCache(true)
            }
            loadUrl("about:blank")
            clearHistory()
            removeAllViews()
            destroy()
        }
        if (activeTabId == tabId) {
            activeTabId = null
        }
    }

    /** True when the active WebView has a non-blank history entry to go back to. */
    fun canGoBackInPage(): Boolean {
        val tabId = activeTabId ?: return false
        val webView = webViews[tabId] ?: return false
        return hasHistorySkippingBlanks(webView, forward = false)
    }

    fun destroyAll() {
        webViews.keys.toList().forEach(::destroyTab)
    }

    override fun loadUrl(url: String, searchEngineUrl: String) {
        val tabId = activeTabId ?: return
        val isPrivate = states[tabId]?.isPrivate == true
        val target = UrlRouter.resolve(url, searchEngineUrl)
        if (target.isEmpty()) return
        val wasHome = states[tabId]?.isHome == true
        val recoveringFromError = !states[tabId]?.errorMessage.isNullOrBlank()
        val webView = obtainWebView(tabId, isPrivate)
        cancelPendingReveal(tabId, webView)
        val shouldMask = wasHome || nightModeController.pageNightEnabled || recoveringFromError
        if (shouldMask) {
            // Physically hide WebView before it re-attaches / commits so Chromium never blits
            // a stale previous-page / error-document frame while loading.
            hiddenOldUrls[tabId] = webView.url.orEmpty()
            if (wasHome) {
                val currentIdx = webView.copyBackForwardList().currentIndex
                if (currentIdx >= 0) {
                    homeMarkers.getOrPut(tabId) { mutableSetOf() }.add(currentIdx)
                }
            }
            activeHomeMarker.remove(tabId)
            homeOverlayReturn.remove(tabId)
            webView.visibility = View.INVISIBLE
        } else {
            hiddenOldUrls.remove(tabId)
            activeHomeMarker.remove(tabId)
            homeOverlayReturn.remove(tabId)
            webView.visibility = View.VISIBLE
        }
        updateState(tabId) {
            it.copy(
                isHome = false,
                errorMessage = null,
                url = target,
                title = if (wasHome || recoveringFromError) target else it.title,
                isLoading = true,
                progress = 0f,
                awaitingFirstPaint = shouldMask,
                slowLoadHint = false,
            )
        }
        armSlowLoadHint(tabId)
        importedCookieStore.applyForUrl(target, isPrivate)
        webView.loadUrl(target)
    }

    override fun goBack(): Boolean = navigateHistory(forward = false)

    override fun goForward(): Boolean = navigateHistory(forward = true)

    private fun navigateHistory(forward: Boolean): Boolean {
        val tabId = activeTabId ?: return false
        val webView = webViews[tabId] ?: return false
        val state = states[tabId] ?: return false

        if (!forward) {
            // Currently on Home: either dismiss Home-button overlay, or step past a marker.
            if (state.isHome) {
                if (homeOverlayReturn.remove(tabId) == true) {
                    // Home button overlay: WebView is still on the previous page.
                    revealWebViewNow(tabId)
                    val currentUrl = webView.url.orEmpty()
                    val currentTitle = webView.title.orEmpty().ifBlank { currentUrl }
                    updateState(tabId) {
                        it.copy(
                            isHome = false,
                            url = currentUrl,
                            title = currentTitle,
                            canGoBack = webView.canGoBack(),
                            canGoForward = webView.canGoForward(),
                            errorMessage = null,
                            awaitingFirstPaint = false,
                        )
                    }
                    return true
                }
                val marker = activeHomeMarker.remove(tabId) ?: return false
                revealWebViewNow(tabId)
                if (webView.canGoBack()) {
                    webView.goBack()
                }
                val currentUrl = webView.url.orEmpty()
                val currentTitle = webView.title.orEmpty().ifBlank { currentUrl }
                updateState(tabId) {
                    it.copy(
                        isHome = false,
                        url = currentUrl,
                        title = currentTitle,
                        canGoBack = webView.canGoBack() || marker > 0,
                        canGoForward = true,
                        errorMessage = null,
                        awaitingFirstPaint = false,
                    )
                }
                return true
            }

            // Currently on a web page: if stepping back crosses a Home marker, show Home first.
            val backStep = historyStepSkippingBlanks(webView, forward = false) ?: return false
            val prevIdx = webView.copyBackForwardList().currentIndex - 1
            if (homeMarkers[tabId]?.contains(prevIdx) == true) {
                activeHomeMarker[tabId] = prevIdx
                homeOverlayReturn.remove(tabId)
                goHomeInternal(tabId, canGoBack = true, canGoForward = true)
                return true
            }
            // Mask briefly to avoid flashing the outgoing page / Chromium error docs.
            // BFCache and SPA same-document history often skip PageFinished — always arm a
            // reveal fallback so awaitingFirstPaint cannot stick (white screen).
            beginHistoryRestoreMask(tabId)
            webView.goBackOrForward(backStep)
            updateState(tabId) {
                it.copy(
                    canGoBack = hasHistorySkippingBlanks(webView, forward = false),
                    canGoForward = hasHistorySkippingBlanks(webView, forward = true),
                )
            }
            return true
        }

        // Forward from an intermediate Home screen returns to the page after the marker.
        if (state.isHome) {
            if (homeOverlayReturn[tabId] == true) return false
            if (activeHomeMarker.remove(tabId) == null) return false
            revealWebViewNow(tabId)
            val currentUrl = webView.url.orEmpty()
            val currentTitle = webView.title.orEmpty().ifBlank { currentUrl }
            updateState(tabId) {
                it.copy(
                    isHome = false,
                    url = currentUrl,
                    title = currentTitle,
                    canGoBack = true,
                    canGoForward = hasHistorySkippingBlanks(webView, forward = true),
                    errorMessage = null,
                    awaitingFirstPaint = false,
                )
            }
            return true
        }

        val forwardStep = historyStepSkippingBlanks(webView, forward = true) ?: return false
        beginHistoryRestoreMask(tabId)
        webView.goBackOrForward(forwardStep)
        updateState(tabId) {
            it.copy(
                canGoBack = hasHistorySkippingBlanks(webView, forward = false),
                canGoForward = hasHistorySkippingBlanks(webView, forward = true),
            )
        }
        return true
    }

    /**
     * Hide the WebView for a history restore, clear stale [hiddenOldUrls] (which can block
     * [WebViewEvent.PageCommitVisible] reveal), and schedule a hard unveil deadline for
     * SPA / BFCache paths that never fire PageFinished.
     */
    private fun beginHistoryRestoreMask(tabId: String) {
        hiddenOldUrls.remove(tabId)
        webViews[tabId]?.let { view ->
            cancelPendingReveal(tabId, view)
            view.visibility = View.INVISIBLE
        }
        updateState(tabId) {
            it.copy(
                errorMessage = null,
                awaitingFirstPaint = true,
                isLoading = true,
                progress = 0f,
                slowLoadHint = false,
            )
        }
        armSlowLoadHint(tabId)
        scheduleRevealWebView(tabId, delayMs = HISTORY_RESTORE_REVEAL_FALLBACK_MS)
    }

    override fun reload() {
        val tabId = activeTabId ?: return
        val webView = webViews[tabId] ?: return
        val recoveringFromError = !states[tabId]?.errorMessage.isNullOrBlank()
        cancelPendingReveal(tabId, webView)
        if (recoveringFromError || nightModeController.pageNightEnabled) {
            hiddenOldUrls[tabId] = webView.url.orEmpty()
            webView.visibility = View.INVISIBLE
            updateState(tabId) {
                it.copy(
                    errorMessage = null,
                    isLoading = true,
                    progress = 0f,
                    awaitingFirstPaint = true,
                    slowLoadHint = false,
                    title = if (recoveringFromError) it.url else it.title,
                )
            }
        } else {
            revealWebViewNow(tabId)
            updateState(tabId) {
                it.copy(errorMessage = null, isLoading = true, slowLoadHint = false)
            }
        }
        armSlowLoadHint(tabId)
        importedCookieStore.applyForUrl(
            webView.url ?: states[tabId]?.url,
            states[tabId]?.isPrivate == true,
        )
        webView.reload()
    }

    override fun stopLoading() {
        val tabId = activeTabId ?: return
        cancelSlowLoadHint(tabId)
        webViews[tabId]?.stopLoading()
        revealWebViewNow(tabId)
        updateState(tabId) {
            it.copy(isLoading = false, awaitingFirstPaint = false, slowLoadHint = false)
        }
    }

    override fun goHome(allowReturnToPage: Boolean) {
        val tabId = activeTabId ?: return
        val state = states[tabId] ?: return
        if (state.isHome) return

        val webView = webViews[tabId]
        val url = webView?.url.orEmpty()
        val hasPage = UrlUtils.isRealPageUrl(url)
        // Home button: Back can restore this page. Back-to-home fallback: terminal Home (exit next).
        val canReturn = allowReturnToPage && hasPage
        homeOverlayReturn[tabId] = canReturn
        activeHomeMarker.remove(tabId)
        goHomeInternal(tabId, canGoBack = canReturn, canGoForward = false)
    }

    private fun goHomeInternal(tabId: String, canGoBack: Boolean, canGoForward: Boolean) {
        cancelSlowLoadHint(tabId)
        webViews[tabId]?.let { view ->
            cancelPendingReveal(tabId, view)
            view.stopLoading()
            // Keep WebView invisible while on Home so re-attach cannot flash the old page.
            view.visibility = View.INVISIBLE
        }
        hiddenOldUrls.remove(tabId)
        lastProgressSample.remove(tabId)
        updateState(tabId) {
            it.copy(
                isHome = true,
                url = "",
                title = TabTitles.home(it.isPrivate),
                progress = 0f,
                isLoading = false,
                errorMessage = null,
                sslState = SslState.None,
                awaitingFirstPaint = false,
                slowLoadHint = false,
                canGoBack = canGoBack,
                canGoForward = canGoForward,
            )
        }
    }

    private fun scheduleRevealWebView(tabId: String, delayMs: Long = 80L) {
        val webView = webViews[tabId] ?: return
        if (webView.visibility == View.VISIBLE && states[tabId]?.awaitingFirstPaint != true) return
        cancelPendingReveal(tabId, webView)
        val runnable = Runnable {
            revealRunnables.remove(tabId)
            if (states[tabId]?.isHome == true) return@Runnable
            hiddenOldUrls.remove(tabId)
            webView.visibility = View.VISIBLE
            updateState(tabId) { it.copy(awaitingFirstPaint = false) }
            // Page painted; if load already finished, drop the tip.
            if (states[tabId]?.isLoading != true) {
                clearSlowLoadHint(tabId)
            }
        }
        revealRunnables[tabId] = runnable
        webView.postDelayed(runnable, delayMs)
    }

    private fun revealWebViewNow(tabId: String) {
        val webView = webViews[tabId]
        if (webView != null) {
            cancelPendingReveal(tabId, webView)
            webView.visibility = View.VISIBLE
        }
        hiddenOldUrls.remove(tabId)
        if (states[tabId]?.awaitingFirstPaint == true) {
            updateState(tabId) { it.copy(awaitingFirstPaint = false) }
        }
    }

    private fun cancelPendingReveal(tabId: String, webView: WebView) {
        revealRunnables.remove(tabId)?.let { webView.removeCallbacks(it) }
    }

    /**
     * After [SLOW_LOAD_HINT_MS] with no finish and no progress movement, show a light tip.
     * Progress bumps re-arm the timer so a slowly advancing page stays quiet.
     */
    private fun armSlowLoadHint(tabId: String) {
        cancelSlowLoadHint(tabId)
        lastProgressSample[tabId] = states[tabId]?.progress ?: 0f
        val webView = webViews[tabId] ?: return
        val runnable = Runnable {
            slowHintRunnables.remove(tabId)
            val state = states[tabId] ?: return@Runnable
            if (state.isHome) return@Runnable
            if (!state.isLoading && !state.awaitingFirstPaint) return@Runnable
            updateState(tabId) { it.copy(slowLoadHint = true) }
        }
        slowHintRunnables[tabId] = runnable
        webView.postDelayed(runnable, SLOW_LOAD_HINT_MS)
    }

    private fun cancelSlowLoadHint(tabId: String) {
        val webView = webViews[tabId]
        slowHintRunnables.remove(tabId)?.let { webView?.removeCallbacks(it) }
    }

    private fun clearSlowLoadHint(tabId: String) {
        cancelSlowLoadHint(tabId)
        lastProgressSample.remove(tabId)
        if (states[tabId]?.slowLoadHint == true) {
            updateState(tabId) { it.copy(slowLoadHint = false) }
        }
    }

    companion object {
        private const val SLOW_LOAD_HINT_MS = 3_500L
        private const val PAGE_SOURCE_CHUNK = 48 * 1024
        private const val PAGE_SOURCE_CLEAR_JS =
            "(function(){try{delete window.__eePageSource;}catch(e){window.__eePageSource='';}})()"
        private val PAGE_SOURCE_PREPARE_JS = """
            (function(){
              try {
                var prefix = '';
                var dt = document.doctype;
                if (dt) {
                  prefix = '<!DOCTYPE ' + dt.name;
                  if (dt.publicId) prefix += ' PUBLIC "' + dt.publicId + '"';
                  if (dt.systemId) prefix += (dt.publicId ? '' : ' SYSTEM') + ' "' + dt.systemId + '"';
                  prefix += '>\n';
                }
                var html = prefix + (document.documentElement ? document.documentElement.outerHTML : '');
                window.__eePageSource = html;
                return html.length;
              } catch (e) {
                return -1;
              }
            })()
        """.trimIndent()
        /** SPA / BFCache history restore may never fire PageFinished — force unveil. */
        private const val HISTORY_RESTORE_REVEAL_FALLBACK_MS = 350L
        private val SCROLL_FOCUSED_INPUT_JS = """
            (function(){
              function focused(doc){
                var el = doc && doc.activeElement;
                while (el && (el.tagName === 'IFRAME' || el.tagName === 'FRAME')) {
                  try {
                    var inner = el.contentDocument;
                    if (!inner) break;
                    el = inner.activeElement;
                  } catch (e) { break; }
                }
                return el;
              }
              var el = focused(document);
              if (!el || el === document.body || el === document.documentElement) return;
              var tag = (el.tagName || '').toLowerCase();
              var editable = !!el.isContentEditable || tag === 'input' || tag === 'textarea' || tag === 'select';
              if (!editable) return;
              try {
                el.scrollIntoView({block:'center', inline:'nearest'});
              } catch (e) {
                el.scrollIntoView(true);
              }
              var rect = el.getBoundingClientRect();
              var viewH = (window.visualViewport && window.visualViewport.height) || window.innerHeight;
              if (rect.bottom > viewH - 8 || rect.top < 8) {
                var delta = rect.top - Math.max(24, (viewH - rect.height) / 2);
                window.scrollBy(0, delta);
              }
            })();
        """.trimIndent()
    }

    private fun handleEvent(event: WebViewEvent) {
        // Ignore stale async WebView callbacks (e.g. PageFinished after stopLoading())
        // once the tab has explicitly navigated back to Home.
        if (states[event.tabId]?.isHome == true) return

        when (event) {
            is WebViewEvent.PageStarted -> {
                // about:blank is skipped in navigateHistory / PageFinished; ignore callbacks here.
                if (isBlankNavigation(event.url)) return
                resourceSniffer.clear(event.tabId)
                val previous = states[event.tabId]
                val recoveringFromError = !previous?.errorMessage.isNullOrBlank()
                val maskForNight = nightModeController.pageNightEnabled &&
                    previous?.url != event.url
                val wasAwaitingPaint = previous?.awaitingFirstPaint == true
                val shouldMask = maskForNight || recoveringFromError || wasAwaitingPaint
                if (shouldMask) {
                    webViews[event.tabId]?.let { view ->
                        cancelPendingReveal(event.tabId, view)
                        view.visibility = View.INVISIBLE
                    }
                }
                updateState(event.tabId) {
                    it.copy(
                        url = event.url,
                        isLoading = true,
                        progress = 0f,
                        sslState = event.sslState,
                        errorMessage = null,
                        isHome = false,
                        awaitingFirstPaint = it.awaitingFirstPaint || shouldMask,
                        slowLoadHint = false,
                        title = when {
                            recoveringFromError -> event.url
                            ChromiumErrorTitles.isErrorDocumentTitle(it.title) -> event.url
                            else -> it.title
                        },
                    )
                }
                armSlowLoadHint(event.tabId)
                // BFCache treats PageStarted as restore-complete; PageFinished may never arrive.
                // Reschedule unveil after cancelPendingReveal above so the mask cannot stick.
                if (wasAwaitingPaint && !recoveringFromError) {
                    scheduleRevealWebView(event.tabId, delayMs = 80L)
                }
            }
            is WebViewEvent.PageCommitVisible -> {
                if (isBlankNavigation(event.url)) return
                if (!states[event.tabId]?.errorMessage.isNullOrBlank()) return
                val oldUrl = hiddenOldUrls[event.tabId]
                if (oldUrl == null || event.url != oldUrl) {
                    scheduleRevealWebView(event.tabId, delayMs = 80L)
                } else if (states[event.tabId]?.awaitingFirstPaint == true) {
                    // Stale hide-for-url matched; still unveil so history restore cannot stick.
                    hiddenOldUrls.remove(event.tabId)
                    scheduleRevealWebView(event.tabId, delayMs = 80L)
                }
            }
            is WebViewEvent.PageFinished -> {
                if (isBlankNavigation(event.url)) {
                    skipBlankHistoryEntry(event.tabId)
                    return
                }
                val webView = webViews[event.tabId]
                val hasError = !states[event.tabId]?.errorMessage.isNullOrBlank()
                val chromiumErrorTitle = ChromiumErrorTitles.isErrorDocumentTitle(event.title)
                if (hasError || chromiumErrorTitle) {
                    // Chromium finished its error document (or history restored it) —
                    // keep Compose ErrorPage; never reveal the native page / English title.
                    // Do NOT load about:blank here: it pollutes back-forward history and
                    // causes a blank page when the user continues browsing then presses Back.
                    webView?.let { view ->
                        cancelPendingReveal(event.tabId, view)
                        view.visibility = View.INVISIBLE
                    }
                    clearSlowLoadHint(event.tabId)
                    updateState(event.tabId) {
                        it.copy(
                            url = event.url.ifBlank { it.url },
                            isLoading = false,
                            progress = 1f,
                            canGoBack = webView?.let { hasHistorySkippingBlanks(it, forward = false) }
                                ?: event.canGoBack,
                            canGoForward = webView?.let { hasHistorySkippingBlanks(it, forward = true) }
                                ?: event.canGoForward,
                            title = EeStr.value.pageLoadFailedTitle,
                            errorMessage = it.errorMessage
                                ?: EeStr.value.pageLoadFailedMessage,
                            isHome = false,
                            awaitingFirstPaint = true,
                            slowLoadHint = false,
                        )
                    }
                    return
                }
                val oldUrl = hiddenOldUrls[event.tabId]
                if (oldUrl == null || event.url != oldUrl || event.url == states[event.tabId]?.url) {
                    scheduleRevealWebView(event.tabId, delayMs = 40L)
                }
                val safeTitle = sanitizePageTitle(event.title, event.url)
                clearSlowLoadHint(event.tabId)
                updateState(event.tabId) {
                    it.copy(
                        url = event.url,
                        title = safeTitle,
                        isLoading = false,
                        progress = 1f,
                        canGoBack = webView?.let { hasHistorySkippingBlanks(it, forward = false) }
                            ?: event.canGoBack,
                        canGoForward = webView?.let { hasHistorySkippingBlanks(it, forward = true) }
                            ?: event.canGoForward,
                        sslState = event.sslState,
                        isHome = false,
                        slowLoadHint = false,
                    )
                }
            }
            is WebViewEvent.Progress -> {
                val tabId = event.tabId
                val previous = lastProgressSample[tabId] ?: -1f
                // Meaningful progress advance resets the "no change" timer.
                if (event.isLoading && event.progress - previous >= 0.05f) {
                    lastProgressSample[tabId] = event.progress
                    if (states[tabId]?.slowLoadHint != true) {
                        armSlowLoadHint(tabId)
                    }
                }
                updateState(tabId) {
                    if (!it.errorMessage.isNullOrBlank()) {
                        it.copy(progress = event.progress)
                    } else {
                        it.copy(progress = event.progress, isLoading = event.isLoading)
                    }
                }
                if (!event.isLoading && states[tabId]?.awaitingFirstPaint != true) {
                    clearSlowLoadHint(tabId)
                }
            }
            is WebViewEvent.TitleChanged -> updateState(event.tabId) {
                when {
                    event.title.isBlank() -> it
                    !it.errorMessage.isNullOrBlank() -> it.copy(title = EeStr.value.pageLoadFailedTitle)
                    ChromiumErrorTitles.isErrorDocumentTitle(event.title) -> {
                        it.copy(title = it.url.ifBlank { EeStr.value.pageLoadFailedTitle })
                    }
                    else -> it.copy(title = event.title)
                }
            }
            is WebViewEvent.NavigationCapability -> {
                val webView = webViews[event.tabId]
                updateState(event.tabId) {
                    it.copy(
                        canGoBack = webView?.let { view -> hasHistorySkippingBlanks(view, forward = false) }
                            ?: event.canGoBack,
                        canGoForward = webView?.let { view -> hasHistorySkippingBlanks(view, forward = true) }
                            ?: event.canGoForward,
                    )
                }
            }
            is WebViewEvent.SslChanged -> updateState(event.tabId) {
                it.copy(sslState = event.sslState)
            }
            is WebViewEvent.Error -> {
                val webView = webViews[event.tabId]
                if (webView != null) {
                    cancelPendingReveal(event.tabId, webView)
                    webView.visibility = View.INVISIBLE
                    // Stop further subresource noise; keep the failed URL in history so Back
                    // returns to a real page (not about:blank). Compose ErrorPage covers the
                    // Chromium error document; loadUrl/reload already mask until first paint.
                    runCatching { webView.stopLoading() }
                }
                val failUrl = event.url.ifBlank { states[event.tabId]?.url.orEmpty() }
                clearSlowLoadHint(event.tabId)
                updateState(event.tabId) {
                    it.copy(
                        isLoading = false,
                        errorMessage = event.message,
                        url = failUrl,
                        title = EeStr.value.pageLoadFailedTitle,
                        isHome = false,
                        awaitingFirstPaint = true,
                        slowLoadHint = false,
                        progress = 1f,
                        canGoBack = webView?.let { hasHistorySkippingBlanks(it, forward = false) }
                            ?: it.canGoBack,
                        canGoForward = webView?.let { hasHistorySkippingBlanks(it, forward = true) }
                            ?: it.canGoForward,
                    )
                }
            }
            is WebViewEvent.IconReceived -> {
                val private = states[event.tabId]?.isPrivate == true
                if (private) {
                    if (!event.icon.isRecycled) event.icon.recycle()
                    return
                }
                val sink = onFaviconReceived
                if (sink == null) {
                    if (!event.icon.isRecycled) event.icon.recycle()
                    return
                }
                sink(event.pageUrl, event.icon)
            }
        }
    }

    /**
     * Steps for [WebView.goBackOrForward], skipping about:blank entries left by older
     * error-scrubbing or tab teardown. Null when no non-blank entry exists in that direction.
     */
    private fun historyStepSkippingBlanks(webView: WebView, forward: Boolean): Int? {
        val list = webView.copyBackForwardList()
        val current = list.currentIndex
        if (current < 0 || list.size <= 0) return null
        val delta = if (forward) 1 else -1
        var idx = current + delta
        while (idx in 0 until list.size) {
            val url = list.getItemAtIndex(idx)?.url.orEmpty()
            if (!isBlankNavigation(url)) return idx - current
            idx += delta
        }
        return null
    }

    private fun hasHistorySkippingBlanks(webView: WebView, forward: Boolean): Boolean =
        historyStepSkippingBlanks(webView, forward) != null

    private val skippingBlankTabs = mutableSetOf<String>()

    /** If history restores onto about:blank, jump to the nearest real page. */
    private fun skipBlankHistoryEntry(tabId: String) {
        if (!skippingBlankTabs.add(tabId)) return
        try {
            val webView = webViews[tabId] ?: return
            val step = historyStepSkippingBlanks(webView, forward = false)
                ?: historyStepSkippingBlanks(webView, forward = true)
                ?: return
            webView.goBackOrForward(step)
        } finally {
            skippingBlankTabs.remove(tabId)
        }
    }

    private fun isBlankNavigation(url: String): Boolean = UrlUtils.isBlankNavigation(url)

    private fun sanitizePageTitle(title: String, url: String): String {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return url
        if (ChromiumErrorTitles.isErrorDocumentTitle(trimmed)) {
            return url.ifBlank { EeStr.value.pageLoadFailedTitle }
        }
        return trimmed
    }

    private fun updateState(tabId: String, transform: (TabWebState) -> TabWebState) {
        val current = states[tabId] ?: TabWebState(tabId = tabId)
        val next = transform(current)
        if (next == current) return
        states[tabId] = next
        onStateChanged(next)
    }

    private fun readPageSourceChunks(
        webView: WebView,
        total: Int,
        out: StringBuilder,
        offset: Int,
        onResult: (String) -> Unit,
    ) {
        if (offset >= total) {
            webView.evaluateJavascript(PAGE_SOURCE_CLEAR_JS, null)
            onResult(out.toString())
            return
        }
        val end = (offset + PAGE_SOURCE_CHUNK).coerceAtMost(total)
        val js = "(function(){var s=window.__eePageSource||'';return s.substring($offset,$end);})()"
        webView.evaluateJavascript(js) { raw ->
            out.append(decodeJsString(raw))
            readPageSourceChunks(webView, total, out, end, onResult)
        }
    }

    private fun decodeJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            when (val value = JSONTokener(raw).nextValue()) {
                is String -> value
                else -> raw
            }
        }.getOrDefault(raw)
    }

    private fun decodeJsNumber(raw: String?): Int {
        if (raw.isNullOrBlank() || raw == "null") return -1
        return runCatching {
            when (val value = JSONTokener(raw).nextValue()) {
                is Number -> value.toInt()
                is String -> value.toIntOrNull() ?: -1
                else -> raw.toIntOrNull() ?: -1
            }
        }.getOrDefault(-1)
    }

    private fun parseImageUrls(raw: String?): List<String> {
        if (raw.isNullOrBlank() || raw == "null") return emptyList()
        val decoded = runCatching {
            when (val value = JSONTokener(raw).nextValue()) {
                is String -> value
                is JSONArray -> return jsonArrayToList(value)
                else -> raw
            }
        }.getOrDefault(raw)
        val array = runCatching { JSONArray(decoded) }.getOrNull() ?: return emptyList()
        return jsonArrayToList(array)
    }

    private fun jsonArrayToList(array: JSONArray): List<String> {
        val urls = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val url = array.optString(i).trim()
            if (url.isNotEmpty()) urls.add(url)
        }
        return urls
    }
}
