package com.ee.browser.core.webview

/**
 * Chromium built-in error document titles (locale-dependent). We never surface these
 * in the omnibox — the Compose [ErrorPage] + localized [com.ee.browser.ui.theme.EeStrings]
 * copy is the source of truth.
 */
object ChromiumErrorTitles {
    fun isErrorDocumentTitle(title: String): Boolean {
        val t = title.trim()
        if (t.isEmpty()) return false
        val lower = t.lowercase()
        return lower == "webpage not available" ||
            lower.startsWith("webpage not available") ||
            t == "无法打开网页" ||
            t == "无法显示网页" ||
            t == "無法開啟網頁" ||
            t == "無法顯示網頁" ||
            t == "网页无法打开" ||
            t == "无法打开此网页" ||
            t.contains("ERR_", ignoreCase = true)
    }
}
