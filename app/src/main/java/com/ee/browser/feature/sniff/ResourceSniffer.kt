package com.ee.browser.feature.sniff

import android.net.Uri
import android.webkit.URLUtil
import android.webkit.WebResourceRequest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory, per-tab collector of downloadable page resources.
 * Observation only — never consumes or replaces the WebView response.
 */
class ResourceSniffer {
    private val byTab = ConcurrentHashMap<String, TabBucket>()

    fun observe(tabId: String, pageUrl: String?, request: WebResourceRequest?) {
        if (request == null || request.isForMainFrame) return
        val method = request.method?.uppercase(Locale.US).orEmpty()
        if (method.isNotEmpty() && method != "GET" && method != "HEAD") return
        val url = request.url?.toString().orEmpty()
        add(tabId, pageUrl.orEmpty(), url, SniffSource.Network, mimeHint = null)
    }

    fun addDomUrls(tabId: String, pageUrl: String, urls: List<String>) {
        urls.forEach { url ->
            add(tabId, pageUrl, url, SniffSource.Dom, mimeHint = null)
        }
    }

    fun snapshot(tabId: String): List<SniffedResource> {
        val bucket = byTab[tabId] ?: return emptyList()
        synchronized(bucket) {
            return bucket.items.values.toList()
        }
    }

    fun clear(tabId: String) {
        byTab.remove(tabId)
    }

    fun clearAll() {
        byTab.clear()
    }

    private fun add(
        tabId: String,
        pageUrl: String,
        rawUrl: String,
        source: SniffSource,
        mimeHint: String?,
    ) {
        val url = normalize(rawUrl) ?: return
        val kind = classify(url, mimeHint) ?: return
        val bucket = byTab.getOrPut(tabId) { TabBucket() }
        synchronized(bucket) {
            if (bucket.items.size >= MAX_PER_TAB && url !in bucket.items) return
            val existing = bucket.items[url]
            bucket.items[url] = SniffedResource(
                url = url,
                pageUrl = pageUrl.ifBlank { existing?.pageUrl.orEmpty() },
                kind = existing?.kind ?: kind,
                mimeType = existing?.mimeType ?: mimeHint?.substringBefore(',')?.trim(),
                contentLength = existing?.contentLength ?: -1L,
                source = when {
                    existing == null -> source
                    existing.source == source -> source
                    else -> SniffSource.Network
                },
                fileNameHint = existing?.fileNameHint?.ifBlank { null }
                    ?: guessName(url, kind),
            )
        }
    }

    private fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.US)
        if (lower.startsWith("javascript:") ||
            lower.startsWith("blob:") ||
            lower.startsWith("about:") ||
            lower.startsWith("data:")
        ) {
            return null
        }
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
        return trimmed.substringBefore('#')
    }

    private fun classify(url: String, mimeHint: String?): SniffKind? {
        val mime = mimeHint.orEmpty().lowercase(Locale.US)
        when {
            mime.startsWith("video/") || mime.contains("mpegurl") || mime.contains("dash+xml") ->
                return SniffKind.Video
            mime.startsWith("audio/") -> return SniffKind.Audio
            mime.startsWith("image/") -> return SniffKind.Image
        }

        val path = pathOf(url)
        val ext = path.substringAfterLast('.', missingDelimiterValue = "")
            .substringBefore('/')
            .lowercase(Locale.US)
        if (ext in SKIP_EXT) return null
        KIND_BY_EXT[ext]?.let { return it }

        val hay = url.lowercase(Locale.US)
        return when {
            VIDEO_HINTS.any { hay.contains(it) } -> SniffKind.Video
            AUDIO_HINTS.any { hay.contains(it) } -> SniffKind.Audio
            else -> null
        }
    }

    private fun pathOf(url: String): String {
        val noQuery = url.substringBefore('?')
        val scheme = noQuery.indexOf("://")
        if (scheme < 0) return noQuery.lowercase(Locale.US)
        val slash = noQuery.indexOf('/', scheme + 3)
        return if (slash >= 0) noQuery.substring(slash).lowercase(Locale.US) else "/"
    }

    private fun guessName(url: String, kind: SniffKind): String {
        val guessed = runCatching {
            URLUtil.guessFileName(url.take(2048), null, mimeFor(kind, url))
        }.getOrDefault("")
        if (guessed.isNotBlank() && guessed != "downloadfile.bin") return guessed
        val last = runCatching { Uri.parse(url).lastPathSegment }.getOrNull().orEmpty()
        return last.ifBlank { kind.name.lowercase(Locale.US) }
    }

    private fun mimeFor(kind: SniffKind, url: String): String? {
        val ext = pathOf(url).substringAfterLast('.', "")
        return when (ext) {
            "m3u8" -> "application/vnd.apple.mpegurl"
            "mpd" -> "application/dash+xml"
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "pdf" -> "application/pdf"
            else -> when (kind) {
                SniffKind.Video -> "video/*"
                SniffKind.Audio -> "audio/*"
                SniffKind.Image -> "image/*"
                SniffKind.Document -> null
            }
        }
    }

    private class TabBucket {
        val items = LinkedHashMap<String, SniffedResource>()
    }

    companion object {
        private const val MAX_PER_TAB = 200

        const val COLLECT_JS = """
            (function(){
              var urls = [];
              var seen = {};
              function add(u){
                if (!u) return;
                u = String(u).trim();
                if (!u || seen[u]) return;
                if (u.indexOf('javascript:') === 0 || u.indexOf('blob:') === 0 || u.indexOf('data:') === 0) return;
                seen[u] = 1;
                urls.push(u);
              }
              document.querySelectorAll('video,audio').forEach(function(el){
                add(el.currentSrc || el.src);
              });
              document.querySelectorAll('source[src]').forEach(function(el){ add(el.src); });
              document.querySelectorAll('a[href]').forEach(function(a){
                var href = a.href || '';
                if (/\.(m3u8|mpd|mp4|webm|mkv|mov|flv|mp3|m4a|aac|ogg|flac|wav|pdf|zip|rar|7z|apk|docx?|xlsx?|pptx?)(\?|#|$)/i.test(href)) {
                  add(href);
                }
              });
              return JSON.stringify(urls);
            })();
        """

        private val SKIP_EXT = setOf(
            "html", "htm", "shtml", "css", "js", "mjs", "map", "json",
            "woff", "woff2", "ttf", "otf", "eot",
            "ts", "m4s",
        )

        private val KIND_BY_EXT = mapOf(
            "m3u8" to SniffKind.Video,
            "mpd" to SniffKind.Video,
            "mp4" to SniffKind.Video,
            "webm" to SniffKind.Video,
            "mkv" to SniffKind.Video,
            "mov" to SniffKind.Video,
            "flv" to SniffKind.Video,
            "m4v" to SniffKind.Video,
            "3gp" to SniffKind.Video,
            "mp3" to SniffKind.Audio,
            "m4a" to SniffKind.Audio,
            "aac" to SniffKind.Audio,
            "ogg" to SniffKind.Audio,
            "oga" to SniffKind.Audio,
            "flac" to SniffKind.Audio,
            "wav" to SniffKind.Audio,
            "opus" to SniffKind.Audio,
            "jpg" to SniffKind.Image,
            "jpeg" to SniffKind.Image,
            "png" to SniffKind.Image,
            "gif" to SniffKind.Image,
            "webp" to SniffKind.Image,
            "bmp" to SniffKind.Image,
            "avif" to SniffKind.Image,
            "svg" to SniffKind.Image,
            "pdf" to SniffKind.Document,
            "zip" to SniffKind.Document,
            "rar" to SniffKind.Document,
            "7z" to SniffKind.Document,
            "apk" to SniffKind.Document,
            "doc" to SniffKind.Document,
            "docx" to SniffKind.Document,
            "xls" to SniffKind.Document,
            "xlsx" to SniffKind.Document,
            "ppt" to SniffKind.Document,
            "pptx" to SniffKind.Document,
            "txt" to SniffKind.Document,
            "csv" to SniffKind.Document,
        )

        private val VIDEO_HINTS = listOf(
            ".m3u8",
            "/m3u8",
            "mime=video",
            "mime_type=video",
            "video_mp4",
            "/playlist.m3u",
            "application/vnd.apple.mpegurl",
        )

        private val AUDIO_HINTS = listOf(
            "mime=audio",
            "mime_type=audio",
        )
    }
}
