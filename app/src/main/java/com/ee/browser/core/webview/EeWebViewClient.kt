package com.ee.browser.core.webview

import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.ee.browser.core.security.SslState
import com.ee.browser.ui.theme.EeStr
import com.ee.browser.ui.theme.ZhStrings

class EeWebViewClient(
    private val tabId: String,
    private val onEvent: (WebViewEvent) -> Unit,
    private val interceptRequest: (WebView?, WebResourceRequest?) -> WebResourceResponse? = { _, _ -> null },
    private val onPageStartedFilter: (WebView?, String?) -> Unit = { _, _ -> },
    private val onPageReady: (WebView, String) -> Unit = { _, _ -> },
    private val onExternalUri: (Uri) -> Unit = {},
    /**
     * When a main-frame navigation should open in a new tab (e.g. video-ad jump),
     * return true after handling. [url] is http(s) only.
     */
    private val onOpenInNewTab: (url: String) -> Boolean = { false },
    private val onBeforeMainFrameNavigation: (url: String) -> Unit = {},
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val uri = request?.url ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme !in WEB_SCHEMES) {
            onExternalUri(uri)
            return true
        }
        if (scheme != "http" && scheme != "https") return false
        if (request.isForMainFrame) {
            onBeforeMainFrameNavigation(uri.toString())
        }
        if (request.isForMainFrame &&
            !request.isRedirect &&
            request.hasGesture() &&
            VideoNavHelper.consumeRecentGesture(tabId)
        ) {
            val next = uri.toString()
            val current = view?.url.orEmpty()
            if (next.isNotBlank() && next != current && onOpenInNewTab(next)) {
                return true
            }
        }
        return false
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?,
    ): WebResourceResponse? {
        interceptRequest(view, request)?.let { return it }
        return super.shouldInterceptRequest(view, request)
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        onPageStartedFilter(view, url)
        val u = url.orEmpty()
        onEvent(
            WebViewEvent.PageStarted(
                tabId = tabId,
                url = u,
                sslState = sslFromUrl(u),
            ),
        )
        if (view != null) {
            onPageReady(view, u)
        }
    }

    override fun onPageCommitVisible(view: WebView?, url: String?) {
        val u = url.orEmpty()
        onEvent(WebViewEvent.PageCommitVisible(tabId = tabId, url = u))
        if (view != null) {
            onPageReady(view, u)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        val u = url.orEmpty()
        onEvent(
            WebViewEvent.PageFinished(
                tabId = tabId,
                url = u,
                title = view?.title.orEmpty(),
                canGoBack = view?.canGoBack() == true,
                canGoForward = view?.canGoForward() == true,
                sslState = sslFromUrl(u),
            ),
        )
        if (view != null) {
            onPageReady(view, u)
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?,
    ) {
        if (request?.isForMainFrame != true) return
        val errorCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            error?.errorCode ?: ERROR_UNKNOWN
        } else {
            ERROR_UNKNOWN
        }
        val rawDesc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            error?.description?.toString().orEmpty()
        } else {
            ""
        }
        // Ignore cancelled navigations (e.g. user clicked another link or pressed Home mid-load).
        if (rawDesc.contains("ERR_ABORTED", ignoreCase = true)) return
        onEvent(
            WebViewEvent.Error(
                tabId = tabId,
                url = request.url?.toString().orEmpty(),
                message = friendlyErrorMessage(errorCode, rawDesc),
            ),
        )
    }

    @Deprecated("Deprecated in Java")
    override fun onReceivedError(
        view: WebView?,
        errorCode: Int,
        description: String?,
        failingUrl: String?,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) return
        if (description?.contains("ERR_ABORTED", ignoreCase = true) == true) return
        onEvent(
            WebViewEvent.Error(
                tabId = tabId,
                url = failingUrl.orEmpty(),
                message = friendlyErrorMessage(errorCode, description.orEmpty()),
            ),
        )
    }

    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
        handler?.cancel()
        val isZh = EeStr.value === ZhStrings
        val msg = if (isZh) {
            "网站安全证书无效，已取消加载"
        } else {
            "SSL certificate error. Loading was cancelled."
        }
        onEvent(
            WebViewEvent.Error(
                tabId = tabId,
                url = error?.url.orEmpty(),
                message = msg,
            ),
        )
        onEvent(
            WebViewEvent.SslChanged(tabId, SslState.Insecure),
        )
    }

    private fun friendlyErrorMessage(errorCode: Int, rawDesc: String): String {
        val isZh = EeStr.value === ZhStrings
        val upper = rawDesc.uppercase()
        val reason = when {
            upper.contains("ERR_INTERNET_DISCONNECTED") || upper.contains("ERR_NETWORK_CHANGED") ->
                if (isZh) "网络未连接，请检查网络设置" else "No internet connection. Check your network."
            errorCode == ERROR_HOST_LOOKUP || upper.contains("ERR_NAME_NOT_RESOLVED") ->
                if (isZh) "找不到该网站，请检查网址或网络连接" else "Server address could not be found."
            errorCode == ERROR_TIMEOUT || upper.contains("ERR_CONNECTION_TIMED_OUT") || upper.contains("ERR_TIMED_OUT") ->
                if (isZh) "连接超时，服务器响应过慢" else "Connection timed out."
            errorCode == ERROR_CONNECT || upper.contains("ERR_CONNECTION_REFUSED") || upper.contains("ERR_CONNECTION_RESET") ->
                if (isZh) "无法连接到服务器，连接被拒绝或中断" else "Connection was refused or reset by the server."
            errorCode == ERROR_REDIRECT_LOOP || upper.contains("ERR_TOO_MANY_REDIRECTS") ->
                if (isZh) "页面重定向次数过多" else "Too many redirects."
            errorCode == ERROR_UNSUPPORTED_SCHEME || upper.contains("ERR_UNKNOWN_URL_SCHEME") ->
                if (isZh) "不支持该链接协议，且未找到对应应用" else "Unsupported link protocol."
            upper.contains("ERR_SSL") || upper.contains("ERR_CERT") ->
                if (isZh) "安全连接失败，证书或协议异常" else "Secure connection failed."
            else ->
                if (isZh) "页面加载失败，请稍后重试" else "Failed to load the page."
        }
        return if (rawDesc.isNotBlank()) "$reason\n($rawDesc)" else reason
    }

    private fun sslFromUrl(url: String): SslState = when {
        url.isBlank() || url == "about:blank" -> SslState.None
        url.startsWith("https://") -> SslState.Secure
        url.startsWith("http://") -> SslState.Insecure
        else -> SslState.None
    }

    companion object {
        private val WEB_SCHEMES = setOf("http", "https", "about", "data", "javascript", "blob")
    }
}
