package com.ee.browser.core.webview

import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.ee.browser.core.security.SslState
import java.io.ByteArrayInputStream

class EeWebViewClient(
    private val tabId: String,
    private val onEvent: (WebViewEvent) -> Unit,
    private val shouldBlock: (android.net.Uri) -> Boolean = { false },
    private val onPageReady: (WebView, String) -> Unit = { _, _ -> },
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        return false
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?,
    ): WebResourceResponse? {
        val uri = request?.url ?: return super.shouldInterceptRequest(view, request)
        if (shouldBlock(uri)) {
            return EMPTY_RESPONSE
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        val u = url.orEmpty()
        onEvent(
            WebViewEvent.PageStarted(
                tabId = tabId,
                url = u,
                sslState = sslFromUrl(u),
            ),
        )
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
        val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            error?.description?.toString().orEmpty()
        } else {
            "页面加载失败"
        }
        onEvent(
            WebViewEvent.Error(
                tabId = tabId,
                url = request.url?.toString().orEmpty(),
                message = description.ifBlank { "页面加载失败" },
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
        onEvent(
            WebViewEvent.Error(
                tabId = tabId,
                url = failingUrl.orEmpty(),
                message = description ?: "页面加载失败",
            ),
        )
    }

    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
        handler?.cancel()
        onEvent(
            WebViewEvent.Error(
                tabId = tabId,
                url = error?.url.orEmpty(),
                message = "SSL 证书错误，已取消加载",
            ),
        )
        onEvent(
            WebViewEvent.SslChanged(tabId, SslState.Insecure),
        )
    }

    private fun sslFromUrl(url: String): SslState = when {
        url.isBlank() || url == "about:blank" -> SslState.None
        url.startsWith("https://") -> SslState.Secure
        url.startsWith("http://") -> SslState.Insecure
        else -> SslState.None
    }

    companion object {
        private val EMPTY_RESPONSE = WebResourceResponse(
            "text/plain",
            "utf-8",
            ByteArrayInputStream(ByteArray(0)),
        )
    }
}
