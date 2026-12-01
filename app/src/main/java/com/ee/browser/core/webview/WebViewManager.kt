package com.ee.browser.core.webview

import android.annotation.SuppressLint
import android.content.Context
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import com.ee.browser.core.navigation.BrowserController
import com.ee.browser.core.navigation.UrlRouter
import com.ee.browser.core.security.SslState

/**
 * Owns WebView instances (one per tab). UI talks through [BrowserController]
 * and observes [TabWebState] snapshots via [onStateChanged].
 */
class WebViewManager(
    context: Context,
    private val onStateChanged: (TabWebState) -> Unit,
) : BrowserController {

    private val appContext = context.applicationContext
    private val webViews = linkedMapOf<String, WebView>()
    private val states = linkedMapOf<String, TabWebState>()

    @Volatile
    var activeTabId: String? = null
        private set

    fun getState(tabId: String): TabWebState =
        states[tabId] ?: TabWebState(tabId = tabId)

    fun getWebView(tabId: String): WebView? = webViews[tabId]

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

    @SuppressLint("SetJavaScriptEnabled")
    fun obtainWebView(tabId: String, isPrivate: Boolean): WebView {
        ensureTab(tabId, isPrivate)
        webViews[tabId]?.let { return it }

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

            // CookieManager is process-global — do not flip setAcceptCookie for private tabs.
            // Phase 6 will use WebView Profile for true isolation; for now private uses no cache/DOM storage
            // and is cleared on destroy.
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, !isPrivate)

            webViewClient = EeWebViewClient(tabId, ::handleEvent)
            webChromeClient = EeWebChromeClient(tabId, ::handleEvent)
        }
        webViews[tabId] = webView
        return webView
    }

    fun destroyTab(tabId: String) {
        val webView = webViews.remove(tabId)
        val wasPrivate = states[tabId]?.isPrivate == true
        states.remove(tabId)
        webView?.apply {
            stopLoading()
            if (wasPrivate) {
                // Avoid WebStorage.deleteAllData() — it would wipe normal tabs too.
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

    fun destroyAll() {
        webViews.keys.toList().forEach(::destroyTab)
    }

    override fun loadUrl(url: String) {
        val tabId = activeTabId ?: return
        val isPrivate = states[tabId]?.isPrivate == true
        val target = UrlRouter.resolve(url)
        if (target.isEmpty()) return
        val webView = obtainWebView(tabId, isPrivate)
        updateState(tabId) {
            it.copy(
                isHome = false,
                errorMessage = null,
                url = target,
                isLoading = true,
                progress = 0f,
            )
        }
        webView.loadUrl(target)
    }

    override fun goBack(): Boolean {
        val tabId = activeTabId ?: return false
        val webView = webViews[tabId] ?: return false
        if (!webView.canGoBack()) return false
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

    override fun goForward(): Boolean {
        val tabId = activeTabId ?: return false
        val webView = webViews[tabId] ?: return false
        if (!webView.canGoForward()) return false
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
        updateState(tabId) { it.copy(errorMessage = null, isLoading = true) }
        webView.reload()
    }

    override fun stopLoading() {
        val tabId = activeTabId ?: return
        webViews[tabId]?.stopLoading()
        updateState(tabId) { it.copy(isLoading = false) }
    }

    override fun goHome() {
        val tabId = activeTabId ?: return
        webViews[tabId]?.stopLoading()
        updateState(tabId) {
            it.copy(
                isHome = true,
                url = "",
                title = if (it.isPrivate) "无痕标签页" else "主页",
                progress = 0f,
                isLoading = false,
                errorMessage = null,
                sslState = SslState.None,
                canGoBack = webViews[tabId]?.canGoBack() == true,
                canGoForward = webViews[tabId]?.canGoForward() == true,
            )
        }
    }

    private fun handleEvent(event: WebViewEvent) {
        when (event) {
            is WebViewEvent.PageStarted -> updateState(event.tabId) {
                it.copy(
                    url = event.url,
                    isLoading = true,
                    progress = 0f,
                    sslState = event.sslState,
                    errorMessage = null,
                    isHome = false,
                )
            }
            is WebViewEvent.PageFinished -> updateState(event.tabId) {
                it.copy(
                    url = event.url,
                    title = event.title.ifBlank { event.url },
                    isLoading = false,
                    progress = 1f,
                    canGoBack = event.canGoBack,
                    canGoForward = event.canGoForward,
                    sslState = event.sslState,
                    isHome = false,
                )
            }
            is WebViewEvent.Progress -> updateState(event.tabId) {
                it.copy(progress = event.progress, isLoading = event.isLoading)
            }
            is WebViewEvent.TitleChanged -> updateState(event.tabId) {
                if (event.title.isBlank()) it else it.copy(title = event.title)
            }
            is WebViewEvent.NavigationCapability -> updateState(event.tabId) {
                it.copy(canGoBack = event.canGoBack, canGoForward = event.canGoForward)
            }
            is WebViewEvent.SslChanged -> updateState(event.tabId) {
                it.copy(sslState = event.sslState)
            }
            is WebViewEvent.Error -> updateState(event.tabId) {
                it.copy(
                    isLoading = false,
                    errorMessage = event.message,
                    url = event.url.ifBlank { it.url },
                    isHome = false,
                )
            }
        }
    }

    private fun updateState(tabId: String, transform: (TabWebState) -> TabWebState) {
        val current = states[tabId] ?: TabWebState(tabId = tabId)
        val next = transform(current)
        states[tabId] = next
        onStateChanged(next)
    }
}
