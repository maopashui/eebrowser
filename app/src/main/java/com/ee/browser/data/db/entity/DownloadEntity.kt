package com.ee.browser.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class DownloadStatus {
    Queued,
    Running,
    Paused,
    Successful,
    Failed,
    Cancelled,
}

@Entity(
    tableName = "downloads",
    indices = [Index(value = ["systemId"], unique = true)],
)
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val systemId: Long,
    val url: String,
    val fileName: String,
    val mimeType: String = "",
    val localUri: String = "",
    val status: DownloadStatus = DownloadStatus.Queued,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long = -1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
