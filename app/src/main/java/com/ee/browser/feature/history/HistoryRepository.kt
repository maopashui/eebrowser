package com.ee.browser.feature.history

import com.ee.browser.data.db.dao.HistoryDao
import com.ee.browser.data.db.entity.HistoryEntity
import kotlinx.coroutines.flow.Flow

class HistoryRepository(
    private val dao: HistoryDao,
) {
    val entries: Flow<List<HistoryEntity>> = dao.observeAll()

    /**
     * Record a visit for normal tabs only. Same URL is upserted to the latest visit.
     */
    suspend fun record(title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:")) return
        dao.deleteByUrl(url)
        dao.insert(
            HistoryEntity(
                title = title.ifBlank { url },
                url = url,
                visitedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun clear() = dao.clearAll()
}
