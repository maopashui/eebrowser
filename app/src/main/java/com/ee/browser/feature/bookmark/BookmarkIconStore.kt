package com.ee.browser.feature.bookmark

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.ee.browser.data.db.dao.BookmarkDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Persists site favicons for bookmarks under app files (not cache), so
 * [com.ee.browser.feature.privacy.BrowsingDataCleaner.clearCache] never removes them.
 * Icons are only written when a page is visited (via WebView), never fetched proactively.
 */
class BookmarkIconStore(
    context: Context,
    private val bookmarkDao: BookmarkDao,
) {
    private val dir = File(context.applicationContext.filesDir, DIR_NAME).also { it.mkdirs() }
    private val _revisions = MutableStateFlow(0L)
    val revisions: StateFlow<Long> = _revisions.asStateFlow()

    fun fileFor(bookmarkId: Long): File = File(dir, "$bookmarkId.png")

    fun pathIfExists(bookmarkId: Long): String? {
        val file = fileFor(bookmarkId)
        return file.takeIf { it.isFile && it.length() > 0L }?.absolutePath
    }

    suspend fun saveFromVisit(pageUrl: String, icon: Bitmap) = withContext(Dispatchers.IO) {
        val host = normalizeHost(pageUrl) ?: return@withContext
        val targets = bookmarkDao.getAll().filter { normalizeHost(it.url) == host }
        if (targets.isEmpty()) return@withContext

        val scaled = scaleDown(icon, MAX_EDGE_PX)
        try {
            var wrote = false
            targets.forEach { bookmark ->
                val out = fileFor(bookmark.id)
                runCatching {
                    FileOutputStream(out).use { stream ->
                        scaled.compress(Bitmap.CompressFormat.PNG, 100, stream)
                    }
                    wrote = true
                }
            }
            if (wrote) {
                _revisions.value = _revisions.value + 1L
            }
        } finally {
            if (scaled !== icon && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
    }

    suspend fun delete(bookmarkId: Long) = withContext(Dispatchers.IO) {
        val file = fileFor(bookmarkId)
        if (file.exists() && file.delete()) {
            _revisions.value = _revisions.value + 1L
        }
    }

    companion object {
        private const val DIR_NAME = "bookmark_icons"
        private const val MAX_EDGE_PX = 128

        fun normalizeHost(url: String): String? {
            val raw = url.trim()
            if (raw.isEmpty()) return null
            val host = runCatching {
                val parsed = Uri.parse(raw)
                val withScheme = if (parsed.scheme.isNullOrBlank()) {
                    Uri.parse("https://$raw")
                } else {
                    parsed
                }
                withScheme.host
            }.getOrNull()?.lowercase()?.trim().orEmpty()
            if (host.isEmpty()) return null
            return host.removePrefix("www.")
        }

        private fun scaleDown(source: Bitmap, maxEdge: Int): Bitmap {
            val w = source.width
            val h = source.height
            if (w <= maxEdge && h <= maxEdge) return source
            val scale = maxEdge.toFloat() / maxOf(w, h).toFloat()
            val tw = (w * scale).toInt().coerceAtLeast(1)
            val th = (h * scale).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(source, tw, th, true)
        }
    }
}
