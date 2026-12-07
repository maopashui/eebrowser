package com.ee.browser.ui.util

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri

/**
 * Handles non-http(s) deep links / intent:// with remember-allow/deny prefs.
 */
class ExternalAppNavigator(
    private val context: Context,
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
) {
    fun preferenceKey(uri: Uri): String {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "intent") {
            val pkg = runCatching {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).`package`
            }.getOrNull()
            if (!pkg.isNullOrBlank()) return "pkg:$pkg"
        }
        return "scheme:$scheme"
    }

    fun label(uri: Uri): String {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "intent") {
            val pkg = runCatching {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).`package`
            }.getOrNull()
            if (!pkg.isNullOrBlank()) return pkg
        }
        return scheme.ifBlank { uri.toString().take(32) }
    }

    fun rememberedDecision(uri: Uri): String? = prefs.getString(preferenceKey(uri), null)

    fun remember(uri: Uri, allow: Boolean) {
        prefs.edit().putString(preferenceKey(uri), if (allow) "allow" else "deny").apply()
    }

    /**
     * @return fallback browser URL when no app can handle the URI, or null on success / no fallback.
     */
    fun launch(uri: Uri): LaunchResult {
        val raw = uri.toString()
        val scheme = uri.scheme?.lowercase().orEmpty()
        val opened = runCatching {
            val intent = if (scheme == "intent") {
                Intent.parseUri(raw, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                }
            } else {
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            }
            UiFeedback.startActivitySafely(context, intent)
        }.getOrDefault(false)

        if (opened) return LaunchResult.Opened

        val fallback = if (scheme == "intent") {
            runCatching {
                Intent.parseUri(raw, Intent.URI_INTENT_SCHEME)
                    .getStringExtra("browser_fallback_url")
            }.getOrNull()
        } else {
            null
        }
        return if (!fallback.isNullOrBlank()) {
            LaunchResult.FallbackUrl(fallback)
        } else {
            LaunchResult.Failed
        }
    }

    sealed class LaunchResult {
        data object Opened : LaunchResult()
        data class FallbackUrl(val url: String) : LaunchResult()
        data object Failed : LaunchResult()
    }

    companion object {
        private const val PREFS_NAME = "ee_external_app_prefs"
    }
}
