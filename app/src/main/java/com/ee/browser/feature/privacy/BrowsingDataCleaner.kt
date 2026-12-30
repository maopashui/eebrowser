package com.ee.browser.feature.privacy

import android.content.Context
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import com.ee.browser.core.webview.WebViewManager
import com.ee.browser.feature.cookie.ImportedCookieStore
import com.ee.browser.feature.history.HistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Clears browsing data (history / cache / passwords / cookies) on demand or on exit.
 *
 * Boundaries (match Chrome-style expectations):
 * - History: visit list in Room only — never cookies / site storage
 * - Cache: HTTP / code cache only — must not log the user out
 * - Cookies: CookieManager + WebStorage (localStorage / IndexedDB, etc.)
 * - Passwords: saved HTTP auth / form data helpers
 */
class BrowsingDataCleaner(
    private val context: Context,
    private val webViewManager: WebViewManager,
    private val historyRepository: HistoryRepository,
    private val importedCookieStore: ImportedCookieStore,
) {
    private val appContext = context.applicationContext

    suspend fun clearHistory() {
        historyRepository.clear()
    }

    /** Total size of directories cleared by [clearCache], in bytes. */
    suspend fun measureCacheBytes(): Long = withContext(Dispatchers.IO) {
        cacheTargets().sumOf { dirSize(it) }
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
        // Ensure Chromium HTTP cache is wiped even when no WebView is currently alive.
        runCatching {
            WebView(appContext).apply {
                clearCache(true)
                destroy()
            }
        }
        // Do NOT call WebStorage.deleteAllData() or wipe app_webview wholesale —
        // those hold cookies / localStorage and would sign the user out of sites.
        withContext(Dispatchers.IO) {
            cacheTargets().forEach { target ->
                runCatching {
                    if (!target.exists()) return@runCatching
                    if (target.isFile) {
                        target.delete()
                    } else {
                        target.deleteRecursively()
                    }
                }
            }
        }
    }

    /**
     * HTTP / code-cache locations only. Avoid the WebView profile root (Cookies,
     * Local Storage, IndexedDB live there).
     */
    private fun cacheTargets(): List<File> = buildList {
        add(appContext.cacheDir)
        appContext.externalCacheDir?.let(::add)
        add(appContext.codeCacheDir)

        val dataDir = appContext.dataDir
        val webViewRoots = listOf(
            appContext.getDir("webview", Context.MODE_PRIVATE),
            File(dataDir, "app_webview"),
            File(dataDir, "webview"),
        )
        val cacheChildNames = listOf(
            "Cache",
            "Code Cache",
            "GPUCache",
            "GrShaderCache",
            "ShaderCache",
            "HTTP Cache",
        )
        for (root in webViewRoots) {
            if (!root.exists()) continue
            // Legacy flat cache folder used by some WebView builds.
            add(File(root, "cache"))
            add(File(dataDir, "cache/WebView"))
            // Chromium profile layout: app_webview/Default/Cache, …
            root.walkTopDown()
                .maxDepth(3)
                .filter { it.isDirectory && it.name in cacheChildNames }
                .forEach { add(it) }
        }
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

    /**
     * Cookies and site data (localStorage / IndexedDB / etc.). This is what signs
     * the user out of websites — keep it off the History / Cache paths.
     */
    suspend fun clearCookies() = withContext(Dispatchers.Main) {
        val cookieManager = CookieManager.getInstance()
        suspendCancellableCoroutine { cont ->
            cookieManager.removeAllCookies { cont.resume(Unit) }
        }
        cookieManager.flush()
        runCatching { WebStorage.getInstance().deleteAllData() }
        runCatching { GeolocationPermissions.getInstance().clearAll() }
        webViewManager.allWebViews().forEach { view ->
            runCatching { view.clearFormData() }
        }
        importedCookieStore.reapplyAll()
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
