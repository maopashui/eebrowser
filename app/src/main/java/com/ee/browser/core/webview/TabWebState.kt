package com.ee.browser.core.webview

import com.ee.browser.core.security.SslState

data class TabWebState(
    val tabId: String,
    val url: String = "",
    val title: String = "",
    val progress: Float = 0f,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val sslState: SslState = SslState.None,
    val errorMessage: String? = null,
    val isHome: Boolean = true,
    val isPrivate: Boolean = false,
    val awaitingFirstPaint: Boolean = false,
    /** True after ~3.5s with no finish / no meaningful progress — show a light refresh/stop tip. */
    val slowLoadHint: Boolean = false,
)
