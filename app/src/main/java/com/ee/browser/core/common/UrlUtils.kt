package com.ee.browser.core.common

/**
 * Shared URL / title helpers used by WebView, tabs, bookmarks, and history.
 */
object UrlUtils {
    fun isBlankNavigation(url: String): Boolean =
        url.isBlank() || url == "about:blank" || url.startsWith("about:blank?")

    fun isRealPageUrl(url: String): Boolean =
        url.isNotBlank() && !isBlankNavigation(url)

    /** Prefer a non-blank title; otherwise fall back to [url]. */
    fun displayTitle(title: String?, url: String): String {
        val trimmed = title?.trim().orEmpty()
        return trimmed.ifBlank { url }
    }
}

object TabTitles {
    const val HOME = "主页"
    const val PRIVATE_HOME = "无痕标签页"

    fun home(isPrivate: Boolean): String = if (isPrivate) PRIVATE_HOME else HOME
}
