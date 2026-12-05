package com.ee.browser.core.webview

/**
 * Result of a WebView long-press HitTest, used to show image / link action sheets.
 */
sealed class WebContextMenu {
    data class Image(
        val imageUrl: String,
        val linkUrl: String? = null,
    ) : WebContextMenu()

    data class Link(
        val url: String,
        val text: String,
    ) : WebContextMenu()
}
