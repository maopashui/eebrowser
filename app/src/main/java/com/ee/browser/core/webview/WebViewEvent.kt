package com.ee.browser.core.webview

import android.graphics.Bitmap
import com.ee.browser.core.security.SslState

sealed interface WebViewEvent {
    val tabId: String

    data class PageStarted(
        override val tabId: String,
        val url: String,
        val sslState: SslState,
    ) : WebViewEvent

    data class PageCommitVisible(
        override val tabId: String,
        val url: String,
    ) : WebViewEvent

    data class PageFinished(
        override val tabId: String,
        val url: String,
        val title: String,
        val canGoBack: Boolean,
        val canGoForward: Boolean,
        val sslState: SslState,
    ) : WebViewEvent

    data class Progress(
        override val tabId: String,
        val progress: Float,
        val isLoading: Boolean,
    ) : WebViewEvent

    data class TitleChanged(
        override val tabId: String,
        val title: String,
    ) : WebViewEvent

    data class NavigationCapability(
        override val tabId: String,
        val canGoBack: Boolean,
        val canGoForward: Boolean,
    ) : WebViewEvent

    data class SslChanged(
        override val tabId: String,
        val sslState: SslState,
    ) : WebViewEvent

    data class Error(
        override val tabId: String,
        val url: String,
        val message: String,
    ) : WebViewEvent

    /** Favicon delivered by Chromium while browsing — not a proactive fetch. */
    data class IconReceived(
        override val tabId: String,
        val pageUrl: String,
        val icon: Bitmap,
    ) : WebViewEvent
}
