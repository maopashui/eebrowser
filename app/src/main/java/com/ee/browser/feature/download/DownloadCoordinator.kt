package com.ee.browser.feature.download

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import com.ee.browser.data.db.entity.DownloadEntity
import com.ee.browser.data.db.entity.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Bridges WebView download requests to system [DownloadManager] and mirrors progress into Room.
 */
class DownloadCoordinator(
    context: Context,
    private val repository: DownloadRepository,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val downloadManager =
        appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private var pollJob: Job? = null

    fun enqueue(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
    ): Long {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(fileName)
            setDescription(url)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
            if (!mimeType.isNullOrBlank()) {
                setMimeType(mimeType)
            }
            if (!userAgent.isNullOrBlank()) {
                addRequestHeader("User-Agent", userAgent)
            }
            val cookies = CookieManager.getInstance().getCookie(url)
            if (!cookies.isNullOrBlank()) {
                addRequestHeader("Cookie", cookies)
            }
        }

        val systemId = downloadManager.enqueue(request)
        scope.launch {
            repository.insert(
                DownloadEntity(
                    systemId = systemId,
                    url = url,
                    fileName = fileName,
                    mimeType = mimeType.orEmpty(),
                    status = DownloadStatus.Queued,
                    bytesDownloaded = 0,
                    totalBytes = contentLength,
                ),
            )
            ensurePolling()
        }
        return systemId
    }

    fun cancel(systemId: Long) {
        downloadManager.remove(systemId)
        scope.launch {
            repository.findBySystemId(systemId)?.let { entity ->
                repository.update(
                    entity.copy(
                        status = DownloadStatus.Cancelled,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    fun ensurePolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val active = repository.activeDownloads()
                if (active.isEmpty()) break
                active.forEach { syncOne(it) }
                delay(800)
            }
        }
    }

    private suspend fun syncOne(entity: DownloadEntity) {
        val query = DownloadManager.Query().setFilterById(entity.systemId)
        val cursor = downloadManager.query(query) ?: return
        cursor.use { c ->
            if (!c.moveToFirst()) {
                repository.update(
                    entity.copy(
                        status = DownloadStatus.Failed,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                return
            }
            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val downloaded = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val localUri = c.getStringOrEmpty(DownloadManager.COLUMN_LOCAL_URI)
            val mapped = when (status) {
                DownloadManager.STATUS_PENDING -> DownloadStatus.Queued
                DownloadManager.STATUS_RUNNING -> DownloadStatus.Running
                DownloadManager.STATUS_PAUSED -> DownloadStatus.Paused
                DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.Successful
                DownloadManager.STATUS_FAILED -> DownloadStatus.Failed
                else -> entity.status
            }
            repository.update(
                entity.copy(
                    status = mapped,
                    bytesDownloaded = downloaded,
                    totalBytes = total,
                    localUri = localUri,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun refreshAll() = withContext(Dispatchers.IO) {
        repository.activeDownloads().forEach { syncOne(it) }
        ensurePolling()
    }
}

private fun Cursor.getStringOrEmpty(column: String): String {
    val index = getColumnIndex(column)
    if (index < 0 || isNull(index)) return ""
    return getString(index).orEmpty()
}
