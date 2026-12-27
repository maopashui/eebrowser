package com.ee.browser.feature.capture

import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * In-memory HTTP(S) request log for the current WebView tab.
 * Observation only — never replaces the WebView response.
 */
class NetworkCapture {
    private val seq = AtomicLong(System.currentTimeMillis())
    private val byTab = ConcurrentHashMap<String, TabLog>()

    @Volatile
    var recordingTabId: String? = null
        private set

    @Volatile
    var paused: Boolean = false
        private set

    val recording: Boolean
        get() = recordingTabId != null && !paused

    fun start(tabId: String) {
        recordingTabId = tabId
        paused = false
        byTab.getOrPut(tabId) { TabLog() }
    }

    fun pause() {
        paused = true
    }

    fun resume() {
        if (recordingTabId != null) paused = false
    }

    fun stop() {
        recordingTabId = null
        paused = false
    }

    fun observe(
        tabId: String,
        pageUrl: String?,
        request: WebResourceRequest?,
        blocked: Boolean,
    ) {
        if (!recording || request == null) return
        if (recordingTabId != tabId) return
        val url = request.url?.toString()?.trim().orEmpty()
        if (url.isEmpty()) return
        val headers = LinkedHashMap<String, String>()
        request.requestHeaders?.forEach { (key, value) ->
            if (!key.isNullOrBlank()) headers[key] = value.orEmpty()
        }
        // WebView hides Cookie / Accept-Encoding from shouldInterceptRequest.
        attachCookieIfMissing(url, headers)
        val item = CapturedRequest(
            id = seq.incrementAndGet(),
            tabId = tabId,
            pageUrl = pageUrl.orEmpty(),
            url = url,
            method = request.method?.ifBlank { "GET" } ?: "GET",
            requestHeaders = headers,
            isMainFrame = request.isForMainFrame,
            blocked = blocked,
            startedAt = System.currentTimeMillis(),
            resourceType = classify(url, request.isForMainFrame, headers),
        )
        val log = byTab.getOrPut(tabId) { TabLog() }
        synchronized(log) {
            log.items.addLast(item)
            while (log.items.size > MAX_PER_TAB) {
                log.items.removeFirst()
            }
        }
    }

    fun snapshot(tabId: String): List<CapturedRequest> {
        val log = byTab[tabId] ?: return emptyList()
        synchronized(log) {
            return log.items.toList()
        }
    }

    fun clear(tabId: String) {
        byTab[tabId]?.let { log ->
            synchronized(log) { log.items.clear() }
        }
    }

    fun clearAll() {
        byTab.clear()
    }

    private fun attachCookieIfMissing(url: String, headers: MutableMap<String, String>) {
        if (headers.keys.any { it.equals("Cookie", ignoreCase = true) }) return
        val cookie = runCatching { CookieManager.getInstance().getCookie(url) }
            .getOrNull()
            ?.trim()
            .orEmpty()
        if (cookie.isNotEmpty()) {
            headers["Cookie"] = cookie
        }
    }

    private fun classify(
        url: String,
        mainFrame: Boolean,
        headers: Map<String, String>,
    ): CaptureType {
        if (mainFrame) return CaptureType.Document
        val path = url.substringBefore('#').substringBefore('?').lowercase(Locale.US)
        val ext = path.substringAfterLast('.', "")
        when (ext) {
            "js", "mjs" -> return CaptureType.Script
            "css" -> return CaptureType.Style
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "avif", "svg", "ico" ->
                return CaptureType.Image
            "mp4", "webm", "mkv", "mov", "flv", "m3u8", "mpd", "ts", "m4s",
            "mp3", "m4a", "aac", "ogg", "flac", "wav", "opus",
            -> return CaptureType.Media
            "woff", "woff2", "ttf", "otf", "eot" -> return CaptureType.Font
            "json" -> return CaptureType.Xhr
        }
        val accept = headers.entries
            .firstOrNull { it.key.equals("Accept", ignoreCase = true) }
            ?.value
            .orEmpty()
            .lowercase(Locale.US)
        return when {
            accept.contains("text/css") -> CaptureType.Style
            accept.contains("javascript") -> CaptureType.Script
            accept.startsWith("image/") -> CaptureType.Image
            accept.contains("application/json") ||
                headers.keys.any { it.equals("X-Requested-With", ignoreCase = true) } ->
                CaptureType.Xhr
            else -> CaptureType.Other
        }
    }

    private class TabLog {
        val items = ArrayDeque<CapturedRequest>()
    }

    companion object {
        private const val MAX_PER_TAB = 500

        val SENSITIVE_HEADERS = setOf(
            "cookie",
            "authorization",
            "proxy-authorization",
            "set-cookie",
        )

        fun maskHeaders(
            headers: Map<String, String>,
            revealSensitive: Boolean,
        ): Map<String, String> {
            if (revealSensitive) return headers
            return headers.mapValues { (key, value) ->
                if (key.lowercase(Locale.US) in SENSITIVE_HEADERS) "••••" else value
            }
        }

        fun toCurl(item: CapturedRequest, includeCookies: Boolean): String {
            val parts = mutableListOf("curl", "-X", item.method, quote(item.url))
            item.requestHeaders.forEach { (key, value) ->
                val sensitive = key.lowercase(Locale.US) in SENSITIVE_HEADERS
                if (sensitive && !includeCookies) return@forEach
                parts += "-H"
                parts += quote("$key: $value")
            }
            return parts.joinToString(" ")
        }

        private fun quote(value: String): String =
            "'" + value.replace("'", "'\\''") + "'"
    }
}
