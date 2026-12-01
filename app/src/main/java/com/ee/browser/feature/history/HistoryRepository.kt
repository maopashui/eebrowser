package com.ee.browser.feature.history

import com.ee.browser.data.db.dao.HistoryDao
import com.ee.browser.data.db.entity.HistoryEntity
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.atomic.AtomicReference

class HistoryRepository(
    private val dao: HistoryDao,
) {
    val entries: Flow<List<HistoryEntity>> = dao.observeAll()

    private data class LastRecord(val url: String, val title: String, val atMs: Long)

    private val lastRecord = AtomicReference<LastRecord?>(null)

    /**
     * Record a visit for normal tabs only. Same URL is upserted; identical
     * url+title within [DEDUP_WINDOW_MS] is skipped to cut Room churn.
     */
    suspend fun record(title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:")) return
        val cleanTitle = title.ifBlank { url }
        val now = System.currentTimeMillis()
        val previous = lastRecord.get()
        if (
            previous != null &&
            previous.url == url &&
            previous.title == cleanTitle &&
            now - previous.atMs < DEDUP_WINDOW_MS
        ) {
            return
        }
        val updated = dao.updateVisit(url = url, title = cleanTitle, visitedAt = now)
        if (updated == 0) {
            dao.insert(
                HistoryEntity(
                    title = cleanTitle,
                    url = url,
                    visitedAt = now,
                ),
            )
        }
        lastRecord.set(LastRecord(url = url, title = cleanTitle, atMs = now))
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun clear() = dao.clearAll()

    companion object {
        private const val DEDUP_WINDOW_MS = 2_000L
    }
}
