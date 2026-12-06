package com.ee.browser.core.webview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import com.ee.browser.core.navigation.BrowserController
import com.ee.browser.core.navigation.UrlRouter
import com.ee.browser.core.security.SslState
import com.ee.browser.feature.adblock.AdBlockEngine
import com.ee.browser.feature.night.NightModeController
import com.ee.browser.feature.ua.UaManager
import com.ee.browser.ui.theme.EeStr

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
) : BrowserController {

    private val appContext = context.applicationContext
    private val webViews = linkedMapOf<String, WebView>()
    private val states = linkedMapOf<String, TabWebState>()
    private val useDesktopUaByTab = mutableMapOf<String, Boolean>()
    private val hiddenOldUrls = mutableMapOf<String, String>()
    private val revealRunnables = mutableMapOf<String, Runnable>()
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
    /**
     * After a main-frame error we load about:blank to scrub Chromium's error document.
     * Ignore the resulting navigation callbacks so they don't clear [TabWebState.errorMessage].
     */
    private val suppressBlankAfterError = mutableSetOf<String>()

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

    /**
     * Video-play gesture followed by a main-frame navigation (ad jump).
     * Return true if a new tab was opened for [url].
     */
    var onOpenUrlInNewTab: ((openerTabId: String, url: String) -> Boolean)? = null

    fun getState(tabId: String): TabWebState =
        states[tabId] ?: TabWebState(tabId = tabId)

    fun getWebView(tabId: String): WebView? = webViews[tabId]

    fun allWebViews(): Collection<WebView> = webViews.values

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
            )
        }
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
            return existing
        }

        val webView = WebView(appContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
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
            settings.setSupportMultipleWindows(true)
            // Needed so gesture-triggered window.open (ad / share popups) reaches onCreateWindow.
            settings.javaScriptCanOpenWindowsAutomatically = true

            CookieManager.getInstance().setAcceptThirdPartyCookies(this, !isPrivate)

            uaManager.applyTo(this, useDesktopUa)
            nightModeController.applyBaseSettings(this)

            addJavascriptInterface(VideoNavHelper.bridgeFor(tabId), "EeVideoNav")

            webViewClient = EeWebViewClient(
                tabId = tabId,
                onEvent = ::handleEvent,
                shouldBlock = { uri -> adBlockEngine.shouldBlock(uri) },
                onPageReady = { view, _ ->
                    nightModeController.applyPageNightIfNeeded(view)
                    VideoNavHelper.installHooks(view)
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
                    onCreatePopupWindow?.invoke(tabId, isUserGesture, resultMsg) == true
                },
                onCloseWindow = {
                    onClosePopupWindow?.invoke(tabId)
                },
            )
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
        val webView = webViews.remove(tabId)
        if (webView != null) {
            cancelPendingReveal(tabId, webView)
        }
        hiddenOldUrls.remove(tabId)
        homeMarkers.remove(tabId)
        activeHomeMarker.remove(tabId)
        homeOverlayReturn.remove(tabId)
        suppressBlankAfterError.remove(tabId)
        VideoNavHelper.clear(tabId)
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

    /** True when the active WebView has in-page history to go back to. */
    fun canGoBackInPage(): Boolean {
        val tabId = activeTabId ?: return false
        return webViews[tabId]?.canGoBack() == true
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
        suppressBlankAfterError.remove(tabId)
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
            )
        }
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
            if (webView.canGoBack()) {
                val prevIdx = webView.copyBackForwardList().currentIndex - 1
                if (homeMarkers[tabId]?.contains(prevIdx) == true) {
                    activeHomeMarker[tabId] = prevIdx
                    homeOverlayReturn.remove(tabId)
                    goHomeInternal(tabId, canGoBack = true, canGoForward = true)
                    return true
                }
                revealWebViewNow(tabId)
                webView.goBack()
                updateState(tabId) {
                    it.copy(
                        canGoBack = webView.canGoBack(),
                        canGoForward = webView.canGoForward(),
                        errorMessage = null,
                    )
                }
                return true
            }
            return false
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
                    canGoForward = webView.canGoForward(),
                    errorMessage = null,
                    awaitingFirstPaint = false,
                )
            }
            return true
        }

        if (!webView.canGoForward()) return false
        revealWebViewNow(tabId)
        webView.goForward()
        updateState(tabId) {
            it.copy(
                canGoBack = webView.canGoBack(),
                canGoForward = webView.canGoForward(),
                errorMessage = null,
            )
        }
        return true
    }

    override fun reload() {
        val tabId = activeTabId ?: return
        val webView = webViews[tabId] ?: return
        val recoveringFromError = !states[tabId]?.errorMessage.isNullOrBlank()
        suppressBlankAfterError.remove(tabId)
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
                    title = if (recoveringFromError) it.url else it.title,
                )
            }
        } else {
            revealWebViewNow(tabId)
            updateState(tabId) { it.copy(errorMessage = null, isLoading = true) }
        }
        webView.reload()
    }

    override fun stopLoading() {
        val tabId = activeTabId ?: return
        webViews[tabId]?.stopLoading()
        revealWebViewNow(tabId)
        updateState(tabId) { it.copy(isLoading = false, awaitingFirstPaint = false) }
    }

    override fun goHome(allowReturnToPage: Boolean) {
        val tabId = activeTabId ?: return
        val state = states[tabId] ?: return
        if (state.isHome) return

        val webView = webViews[tabId]
        val url = webView?.url.orEmpty()
        val hasPage = url.isNotBlank() && url != "about:blank"
        // Home button: Back can restore this page. Back-to-home fallback: terminal Home (exit next).
        val canReturn = allowReturnToPage && hasPage
        homeOverlayReturn[tabId] = canReturn
        activeHomeMarker.remove(tabId)
        goHomeInternal(tabId, canGoBack = canReturn, canGoForward = false)
    }

    private fun goHomeInternal(tabId: String, canGoBack: Boolean, canGoForward: Boolean) {
        webViews[tabId]?.let { view ->
            cancelPendingReveal(tabId, view)
            view.stopLoading()
            // Keep WebView invisible while on Home so re-attach cannot flash the old page.
            view.visibility = View.INVISIBLE
        }
        hiddenOldUrls.remove(tabId)
        updateState(tabId) {
            it.copy(
                isHome = true,
                url = "",
                title = if (it.isPrivate) "无痕标签页" else "主页",
                progress = 0f,
                isLoading = false,
                errorMessage = null,
                sslState = SslState.None,
                awaitingFirstPaint = false,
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
    }

    private fun cancelPendingReveal(tabId: String, webView: WebView) {
        revealRunnables.remove(tabId)?.let { webView.removeCallbacks(it) }
    }

    private fun handleEvent(event: WebViewEvent) {
        // Ignore stale async WebView callbacks (e.g. PageFinished after stopLoading())
        // once the tab has explicitly navigated back to Home.
        if (states[event.tabId]?.isHome == true) return

        val eventUrl = when (event) {
            is WebViewEvent.PageStarted -> event.url
            is WebViewEvent.PageCommitVisible -> event.url
            is WebViewEvent.PageFinished -> event.url
            is WebViewEvent.Error -> event.url
            else -> null
        }
        if (
            eventUrl != null &&
            isBlankNavigation(eventUrl) &&
            event.tabId in suppressBlankAfterError
        ) {
            if (event is WebViewEvent.PageFinished || event is WebViewEvent.Error) {
                suppressBlankAfterError.remove(event.tabId)
            }
            return
        }

        when (event) {
            is WebViewEvent.PageStarted -> {
                if (isBlankNavigation(event.url)) return
                val previous = states[event.tabId]
                val recoveringFromError = !previous?.errorMessage.isNullOrBlank()
                val maskForNight = nightModeController.pageNightEnabled &&
                    previous?.url != event.url
                val shouldMask = maskForNight || recoveringFromError || previous?.awaitingFirstPaint == true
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
                        title = when {
                            recoveringFromError -> event.url
                            ChromiumErrorTitles.isErrorDocumentTitle(it.title) -> event.url
                            else -> it.title
                        },
                    )
                }
            }
            is WebViewEvent.PageCommitVisible -> {
                if (isBlankNavigation(event.url)) return
                if (!states[event.tabId]?.errorMessage.isNullOrBlank()) return
                val oldUrl = hiddenOldUrls[event.tabId]
                if (oldUrl == null || event.url != oldUrl) {
                    scheduleRevealWebView(event.tabId, delayMs = 80L)
                }
            }
            is WebViewEvent.PageFinished -> {
                if (isBlankNavigation(event.url)) return
                val hasError = !states[event.tabId]?.errorMessage.isNullOrBlank()
                val chromiumErrorTitle = ChromiumErrorTitles.isErrorDocumentTitle(event.title)
                if (hasError || chromiumErrorTitle) {
                    // Chromium finished its error document (or history restored it) —
                    // keep Compose ErrorPage; never reveal the native page / English title.
                    webViews[event.tabId]?.let { view ->
                        cancelPendingReveal(event.tabId, view)
                        view.visibility = View.INVISIBLE
                        if (!hasError) {
                            suppressBlankAfterError.add(event.tabId)
                            runCatching {
                                view.stopLoading()
                                view.loadUrl("about:blank")
                            }
                        }
                    }
                    updateState(event.tabId) {
                        it.copy(
                            url = event.url.ifBlank { it.url },
                            isLoading = false,
                            progress = 1f,
                            canGoBack = event.canGoBack,
                            canGoForward = event.canGoForward,
                            title = EeStr.value.pageLoadFailedTitle,
                            errorMessage = it.errorMessage
                                ?: EeStr.value.pageLoadFailedMessage,
                            isHome = false,
                            awaitingFirstPaint = true,
                        )
                    }
                    return
                }
                val oldUrl = hiddenOldUrls[event.tabId]
                if (oldUrl == null || event.url != oldUrl || event.url == states[event.tabId]?.url) {
                    scheduleRevealWebView(event.tabId, delayMs = 40L)
                }
                val safeTitle = sanitizePageTitle(event.title, event.url)
                updateState(event.tabId) {
                    it.copy(
                        url = event.url,
                        title = safeTitle,
                        isLoading = false,
                        progress = 1f,
                        canGoBack = event.canGoBack,
                        canGoForward = event.canGoForward,
                        sslState = event.sslState,
                        isHome = false,
                    )
                }
            }
            is WebViewEvent.Progress -> updateState(event.tabId) {
                if (!it.errorMessage.isNullOrBlank()) {
                    it.copy(progress = event.progress)
                } else {
                    it.copy(progress = event.progress, isLoading = event.isLoading)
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
            is WebViewEvent.NavigationCapability -> updateState(event.tabId) {
                it.copy(canGoBack = event.canGoBack, canGoForward = event.canGoForward)
            }
            is WebViewEvent.SslChanged -> updateState(event.tabId) {
                it.copy(sslState = event.sslState)
            }
            is WebViewEvent.Error -> {
                val webView = webViews[event.tabId]
                if (webView != null) {
                    cancelPendingReveal(event.tabId, webView)
                    webView.visibility = View.INVISIBLE
                    // Scrub Chromium's built-in error HTML so a later retry never flashes it.
                    suppressBlankAfterError.add(event.tabId)
                    runCatching {
                        webView.stopLoading()
                        webView.loadUrl("about:blank")
                    }
                }
                val failUrl = event.url.ifBlank { states[event.tabId]?.url.orEmpty() }
                updateState(event.tabId) {
                    it.copy(
                        isLoading = false,
                        errorMessage = event.message,
                        url = failUrl,
                        title = EeStr.value.pageLoadFailedTitle,
                        isHome = false,
                        awaitingFirstPaint = true,
                        progress = 1f,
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

    private fun isBlankNavigation(url: String): Boolean =
        url.isBlank() || url == "about:blank" || url.startsWith("about:blank?")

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
}
