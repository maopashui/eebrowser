package com.ee.browser.feature.privacy

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import com.ee.browser.core.webview.WebViewManager
import com.ee.browser.feature.history.HistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Clears browsing data (history / cache / passwords / cookies) on demand or on exit.
 */
class BrowsingDataCleaner(
    private val context: Context,
    private val webViewManager: WebViewManager,
    private val historyRepository: HistoryRepository,
) {
    private val appContext = context.applicationContext

    suspend fun clearHistory() {
        historyRepository.clear()
    }

    /** Total size of directories cleared by [clearCache], in bytes. */
    suspend fun measureCacheBytes(): Long = withContext(Dispatchers.IO) {
        cacheDirectories().sumOf { dirSize(it) }
    }

    fun formatCacheSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    suspend fun clearCache() = withContext(Dispatchers.Main) {
        webViewManager.allWebViews().forEach { view ->
            runCatching { view.clearCache(true) }
        }
        // Ensure Chromium cache is wiped even when no WebView is currently alive.
        runCatching {
            WebView(appContext).apply {
                clearCache(true)
                destroy()
            }
        }
        runCatching { WebStorage.getInstance().deleteAllData() }
        withContext(Dispatchers.IO) {
            cacheDirectories().forEach { dir ->
                runCatching {
                    if (dir.exists()) dir.deleteRecursively()
                }
            }
        }
    }

    private fun cacheDirectories(): List<File> = buildList {
        add(appContext.cacheDir)
        appContext.externalCacheDir?.let(::add)
        add(appContext.codeCacheDir)
        add(appContext.getDir("webview", Context.MODE_PRIVATE))
        // Some WebView builds keep HTTP cache under these sibling folders.
        val dataDir = appContext.dataDir
        add(File(dataDir, "app_webview"))
        add(File(dataDir, "cache/WebView"))
    }.distinctBy { it.absolutePath }

    private fun dirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length().coerceAtLeast(0L)
        val children = file.listFiles() ?: return 0L
        return children.sumOf { child ->
            runCatching { dirSize(child) }.getOrDefault(0L)
        }
    }

    suspend fun clearPasswords() = withContext(Dispatchers.Main) {
        webViewManager.allWebViews().forEach { view ->
            runCatching { view.clearFormData() }
        }
        runCatching {
            WebViewDatabase.getInstance(appContext).clearHttpAuthUsernamePassword()
        }
    }

    suspend fun clearCookies() = withContext(Dispatchers.Main) {
        val cookieManager = CookieManager.getInstance()
        suspendCancellableCoroutine { cont ->
            cookieManager.removeAllCookies { cont.resume(Unit) }
        }
        cookieManager.flush()
        webViewManager.allWebViews().forEach { view ->
            runCatching { view.clearFormData() }
        }
    }

    suspend fun clearSelected(
        history: Boolean,
        cache: Boolean,
        passwords: Boolean,
        cookies: Boolean,
    ) {
        if (history) clearHistory()
        if (cache) clearCache()
        if (passwords) clearPasswords()
        if (cookies) clearCookies()
    }
}
