package com.ee.browser.feature.download

import com.ee.browser.data.db.dao.DownloadDao
import com.ee.browser.data.db.entity.DownloadEntity
import com.ee.browser.data.db.entity.DownloadStatus
import kotlinx.coroutines.flow.Flow

class DownloadRepository(
    private val dao: DownloadDao,
) {
    val downloads: Flow<List<DownloadEntity>> = dao.observeAll()

    suspend fun insert(entity: DownloadEntity): Long = dao.insert(entity)

    suspend fun update(entity: DownloadEntity) = dao.update(entity)

    suspend fun findBySystemId(systemId: Long): DownloadEntity? = dao.findBySystemId(systemId)

    suspend fun findById(id: Long): DownloadEntity? = dao.findById(id)

    suspend fun activeDownloads(): List<DownloadEntity> =
        dao.findByStatuses(
            listOf(DownloadStatus.Queued, DownloadStatus.Running, DownloadStatus.Paused),
        )

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun all(): List<DownloadEntity> = dao.getAll()

    suspend fun clear() = dao.clearAll()
}
