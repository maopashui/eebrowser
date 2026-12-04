package com.ee.browser.core.navigation

/**
 * Unified browser control surface. UI must not touch WebView directly.
 */
interface BrowserController {
    fun loadUrl(url: String, searchEngineUrl: String = UrlRouter.DEFAULT_SEARCH)
    fun goBack(): Boolean
    fun goForward(): Boolean
    fun reload()
    fun stopLoading()
    /** @param allowReturnToPage when true (Home button), Back can restore the covered page. */
    fun goHome(allowReturnToPage: Boolean = true)
}
