package com.ee.browser.core.webview

import android.webkit.WebChromeClient
import android.webkit.WebView

class EeWebChromeClient(
    private val tabId: String,
    private val onEvent: (WebViewEvent) -> Unit,
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        onEvent(
            WebViewEvent.Progress(
                tabId = tabId,
                progress = (newProgress / 100f).coerceIn(0f, 1f),
                isLoading = newProgress in 0 until 100,
            ),
        )
        if (newProgress >= 100) {
            onEvent(WebViewEvent.NavigationCapability(tabId, view?.canGoBack() == true, view?.canGoForward() == true))
        }
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        onEvent(WebViewEvent.TitleChanged(tabId, title.orEmpty()))
    }
}
