package com.ee.browser.feature.ua

import android.content.Context
import android.webkit.WebSettings
import android.webkit.WebView

/**
 * Resolves and applies User-Agent strings to WebViews.
 * Desktop vs mobile is decided per tab via [useDesktopUa]; settings hold Custom UA text.
 */
class UaManager(
    context: Context,
) {
    private val appContext = context.applicationContext

    @Volatile
    private var mode: UaMode = UaMode.Default

    @Volatile
    private var customUa: String = ""

    @Volatile
    private var defaultUa: String = ""

    fun update(mode: UaMode, customUa: String) {
        this.mode = mode
        this.customUa = customUa.trim()
    }

    fun captureDefaultFrom(webView: WebView) {
        if (defaultUa.isBlank()) {
            defaultUa = webView.settings.userAgentString.orEmpty()
        }
    }

    fun resolve(useDesktopUa: Boolean): String {
        ensureDefaultUa()
        if (useDesktopUa) return DESKTOP_UA
        return when (mode) {
            UaMode.Custom -> customUa.ifBlank { defaultUa }
            else -> defaultUa
        }
    }

    fun applyTo(webView: WebView, useDesktopUa: Boolean) {
        captureDefaultFrom(webView)
        webView.settings.userAgentString = resolve(useDesktopUa)
    }

    private fun ensureDefaultUa() {
        if (defaultUa.isNotBlank()) return
        defaultUa = runCatching {
            WebSettings.getDefaultUserAgent(appContext)
        }.getOrDefault(DEFAULT_FALLBACK_UA).ifBlank { DEFAULT_FALLBACK_UA }
    }

    companion object {
        const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        private const val DEFAULT_FALLBACK_UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
