package com.ee.browser.feature.privacy

import android.webkit.CookieManager
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import com.ee.browser.core.webview.WebViewManager

/**
 * Privacy tab session cleanup and isolation helpers.
 *
 * Isolation strategy (pragmatic):
 * - Never write history from private tabs (caller responsibility).
 * - Private WebViews: no DOM storage, no HTTP cache.
 * - On close: clear form/ssl/cache/history for that WebView.
 * - Multi-profile: AndroidX WebView exposes [ProfileStore], but binding a WebView to a
 *   non-default profile is not yet available via stable [androidx.webkit.WebViewBuilder]
 *   in the current dependency — settings explain this boundary. When the API lands,
 *   private tabs should be created under [PRIVATE_PROFILE_NAME].
 */
class PrivacySessionManager(
    private val webViewManager: WebViewManager,
) {
    val multiProfileSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    fun onPrivateTabClosed(tabId: String) {
        val webView = webViewManager.getWebView(tabId)
        if (webView != null) {
            scrubWebView(webView)
        }
        webViewManager.destroyTab(tabId)
        maybeScrubPrivateProfile()
    }

    fun onPrivateTabsClosed(tabIds: List<String>) {
        tabIds.forEach(::onPrivateTabClosed)
    }

    fun scrubWebView(webView: WebView) {
        webView.stopLoading()
        webView.clearFormData()
        webView.clearSslPreferences()
        webView.clearCache(true)
        webView.clearHistory()
        // Best-effort page-local cookie wipe without touching process-global CookieManager wholesale.
        runCatching {
            webView.evaluateJavascript(
                """
                (function(){
                  try {
                    document.cookie.split(';').forEach(function(c){
                      var n = c.split('=')[0];
                      document.cookie = n + '=;expires=Thu, 01 Jan 1970 00:00:00 GMT;path=/';
                    });
                    if (window.localStorage) localStorage.clear();
                    if (window.sessionStorage) sessionStorage.clear();
                  } catch (e) {}
                })();
                """.trimIndent(),
                null,
            )
        }
        webView.loadUrl("about:blank")
        runCatching { CookieManager.getInstance().flush() }
    }

    private fun maybeScrubPrivateProfile() {
        if (!multiProfileSupported) return
        runCatching {
            val store = ProfileStore.getInstance()
            val profile = store.getProfile(PRIVATE_PROFILE_NAME) ?: return
            profile.cookieManager.removeAllCookies(null)
            profile.webStorage.deleteAllData()
        }
    }

    companion object {
        const val PRIVATE_PROFILE_NAME = "ee_private"

        fun noteIsolationLimits(): String =
            "无痕模式：不写历史；关闭标签时清理该页缓存/表单/页面存储。" +
                "CookieManager 在无多 Profile 绑定时仍是进程级共享——" +
                "设置页会显示当前 WebView 是否具备多 Profile 能力。"
    }
}
