package com.ee.browser.feature.bookmark

import com.ee.browser.data.db.dao.BookmarkDao
import com.ee.browser.data.db.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow

class BookmarkRepository(
    private val dao: BookmarkDao,
    private val iconStore: BookmarkIconStore? = null,
) {
    val bookmarks: Flow<List<BookmarkEntity>> = dao.observeAll()
    val shortcuts: Flow<List<BookmarkEntity>> = dao.observeShortcuts()

    suspend fun addOrUpdate(
        title: String,
        url: String,
        asShortcut: Boolean = false,
    ): BookmarkEntity {
        val existing = dao.findByUrl(url)
        val now = System.currentTimeMillis()
        return if (existing != null) {
            val updated = existing.copy(
                title = title.ifBlank { existing.title },
                isShortcut = existing.isShortcut || asShortcut,
                shortcutOrder = if (!existing.isShortcut && asShortcut) {
                    dao.maxShortcutOrder() + 1
                } else {
                    existing.shortcutOrder
                },
                updatedAt = now,
            )
            dao.update(updated)
            updated
        } else {
            val entity = BookmarkEntity(
                title = title.ifBlank { url },
                url = url,
                isShortcut = asShortcut,
                shortcutOrder = if (asShortcut) dao.maxShortcutOrder() + 1 else 0,
                createdAt = now,
                updatedAt = now,
            )
            val id = dao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun update(id: Long, title: String, url: String) {
        val existing = dao.findById(id) ?: return
        dao.update(
            existing.copy(
                title = title.ifBlank { existing.title },
                url = url.ifBlank { existing.url },
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun setShortcut(id: Long, enabled: Boolean) {
        val existing = dao.findById(id) ?: return
        val nextOrder = when {
            !enabled -> 0
            existing.isShortcut -> existing.shortcutOrder
            else -> dao.maxShortcutOrder() + 1
        }
        dao.update(
            existing.copy(
                isShortcut = enabled,
                shortcutOrder = nextOrder,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun reorderShortcuts(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, id ->
            val existing = dao.findById(id) ?: return@forEachIndexed
            if (existing.shortcutOrder != index) {
                dao.update(existing.copy(shortcutOrder = index))
            }
        }
    }

    suspend fun delete(id: Long) {
        dao.deleteById(id)
        iconStore?.delete(id)
    }

    suspend fun isBookmarked(url: String): Boolean = dao.findByUrl(url) != null
}
