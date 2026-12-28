package com.ee.browser.feature.download

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.ee.browser.data.db.entity.DownloadEntity
import com.ee.browser.data.db.entity.DownloadStatus
import com.ee.browser.ui.util.UiFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Built-in HTTP & data-URI download engine (independent of system DownloadManager).
 * Streams via HttpURLConnection with WebView cookies/UA (or decodes data: URIs)
 * and saves to public Downloads (MediaStore on Android 10+, app downloads dir on older).
 */
class DownloadCoordinator(
    context: Context,
    private val repository: DownloadRepository,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val taskSeq = AtomicLong(System.currentTimeMillis())
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    fun guessFileName(
        url: String,
        contentDisposition: String?,
        mimeType: String?,
    ): String {
        if (url.startsWith("data:", ignoreCase = true)) {
            val headerMime = url.substring(5).substringBefore(',').substringBefore(';').trim()
            val effectiveMime = headerMime.ifBlank { mimeType.orEmpty() }
            val ext = extensionForMime(effectiveMime)
            val prefix = if (effectiveMime.startsWith("image/")) "image" else "file"
            return sanitizeFileName("${prefix}_${System.currentTimeMillis()}.$ext")
        }
        val safeUrl = if (url.length > 2048) url.take(2048) else url
        return sanitizeFileName(URLUtil.guessFileName(safeUrl, contentDisposition, mimeType))
    }

    fun enqueue(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
        customFileName: String? = null,
        referer: String? = null,
    ): Long {
        val fileName = sanitizeFileName(
            customFileName?.takeIf { it.isNotBlank() }
                ?: guessFileName(url, contentDisposition, mimeType),
        )
        val taskId = taskSeq.incrementAndGet()
        val storedUrl = if (url.startsWith("data:", ignoreCase = true)) {
            url.substringBefore(',').take(128)
        } else {
            url.take(2048)
        }
        val job = scope.launch(Dispatchers.IO) {
            val entity = DownloadEntity(
                systemId = taskId,
                url = storedUrl,
                fileName = fileName,
                mimeType = mimeType.orEmpty(),
                status = DownloadStatus.Queued,
                bytesDownloaded = 0,
                totalBytes = contentLength,
            )
            val rowId = repository.insert(entity)
            val savedEntity = entity.copy(id = rowId)
            if (url.startsWith("data:", ignoreCase = true)) {
                runDataUriDownload(savedEntity, url, mimeType)
            } else {
                runHttpDownload(savedEntity, url, userAgent, mimeType, referer)
            }
        }
        activeJobs[taskId] = job
        job.invokeOnCompletion { activeJobs.remove(taskId) }
        return taskId
    }

    fun cancel(systemId: Long) {
        activeJobs.remove(systemId)?.cancel()
        scope.launch(Dispatchers.IO) {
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

    suspend fun refreshAll() = withContext(Dispatchers.IO) {
        repository.activeDownloads().forEach { entity ->
            if (!activeJobs.containsKey(entity.systemId)) {
                repository.update(
                    entity.copy(
                        status = DownloadStatus.Failed,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    /**
     * Opens a completed download with an external viewer app.
     * Supports MediaStore content:// URIs (Android 10+) and file:// URIs via FileProvider.
     */
    fun openFile(context: Context, entity: DownloadEntity): Boolean {
        val contentUri = resolveShareableUri(context, entity) ?: return false
        val mime = resolveOpenMimeType(entity.fileName, entity.mimeType)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // Prefer Activity context — FLAG_ACTIVITY_NEW_TASK under edge-to-edge
        // can push the system status bar when the chooser opens.
        return UiFeedback.startChooser(context, intent, entity.fileName)
    }

    fun isApk(entity: DownloadEntity): Boolean {
        val name = entity.fileName.lowercase()
        val mime = entity.mimeType.lowercase()
        return name.endsWith(".apk") ||
            mime == "application/vnd.android.package-archive" ||
            mime == "application/apk"
    }

    /**
     * Installs a completed APK. On Android 8+, may redirect the user to grant
     * "install unknown apps" permission for this package first.
     *
     * @return true if an install intent (or permission settings) was launched.
     */
    fun installApk(context: Context, entity: DownloadEntity): Boolean {
        if (!isApk(entity)) return openFile(context, entity)
        val contentUri = resolveShareableUri(context, entity) ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canInstall = context.packageManager.canRequestPackageInstalls()
            if (!canInstall) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                )
                return UiFeedback.startActivitySafely(context, settingsIntent)
            }
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return UiFeedback.startActivitySafely(context, intent)
    }

    fun shareFile(context: Context, entity: DownloadEntity): Boolean {
        val contentUri = resolveShareableUri(context, entity) ?: return false
        val mime = resolveOpenMimeType(entity.fileName, entity.mimeType)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return UiFeedback.startChooser(context, intent, entity.fileName)
    }

    suspend fun renameFile(entity: DownloadEntity, rawNewName: String): Boolean =
        withContext(Dispatchers.IO) {
            val newName = sanitizeFileName(rawNewName)
            if (newName == entity.fileName) return@withContext true
            var updatedUri = entity.localUri
            if (entity.localUri.isNotBlank()) {
                val uri = runCatching { Uri.parse(entity.localUri) }.getOrNull()
                if (uri != null) {
                    if (uri.scheme == "file") {
                        val oldFile = uri.path?.let(::File)
                        if (oldFile != null && oldFile.exists()) {
                            val newFile = uniqueFile(oldFile.parentFile ?: oldFile, newName)
                            if (oldFile.renameTo(newFile)) {
                                updatedUri = Uri.fromFile(newFile).toString()
                            }
                        }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        runCatching {
                            val values = ContentValues().apply {
                                put(MediaStore.Downloads.DISPLAY_NAME, newName)
                            }
                            appContext.contentResolver.update(uri, values, null, null)
                        }
                    }
                }
            }
            repository.update(
                entity.copy(
                    fileName = newName,
                    localUri = updatedUri,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            true
        }

    suspend fun delete(
        entity: DownloadEntity,
        deleteLocalFile: Boolean = true,
    ) = withContext(Dispatchers.IO) {
        activeJobs.remove(entity.systemId)?.cancel()
        if (deleteLocalFile) {
            deleteLocalFile(entity)
        }
        repository.delete(entity.id)
    }

    suspend fun clearAll(deleteLocalFiles: Boolean) = withContext(Dispatchers.IO) {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        if (deleteLocalFiles) {
            repository.all().forEach(::deleteLocalFile)
        }
        repository.clear()
    }

    fun localFileAvailable(entity: DownloadEntity): Boolean = openLocalInput(entity)?.use { true } == true

    fun localFileSize(entity: DownloadEntity): Long {
        if (entity.localUri.isBlank()) return entity.bytesDownloaded
        val uri = runCatching { Uri.parse(entity.localUri) }.getOrNull() ?: return entity.bytesDownloaded
        if (uri.scheme == "file") {
            val length = uri.path?.let(::File)?.length() ?: -1L
            return if (length >= 0L) length else entity.bytesDownloaded
        }
        val queried = runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (index >= 0) cursor.getLong(index) else -1L
                    } else {
                        -1L
                    }
                }
        }.getOrNull()
        return queried?.takeIf { it >= 0L } ?: entity.bytesDownloaded
    }

    fun openLocalInput(entity: DownloadEntity): InputStream? {
        if (entity.status != DownloadStatus.Successful || entity.localUri.isBlank()) return null
        val uri = runCatching { Uri.parse(entity.localUri) }.getOrNull() ?: return null
        return if (uri.scheme == "file") {
            val file = uri.path?.let(::File) ?: return null
            if (!file.exists() || !file.isFile) return null
            runCatching { file.inputStream() }.getOrNull()
        } else {
            runCatching { appContext.contentResolver.openInputStream(uri) }.getOrNull()
        }
    }

    suspend fun importUploadedFile(
        rawFileName: String,
        mimeType: String,
        input: InputStream,
    ): DownloadEntity? = withContext(Dispatchers.IO) {
        val leafName = rawFileName.substringAfterLast('/').substringAfterLast('\\')
        val fileName = sanitizeFileName(leafName)
        val resolvedMime = mimeType.substringBefore(';').trim()
            .ifBlank {
                val ext = fileName.substringAfterLast('.', "").lowercase()
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext).orEmpty()
            }
            .ifBlank { "application/octet-stream" }
        var target: OutputTarget? = null
        try {
            target = createOutputTarget(fileName, resolvedMime)
            var written = 0L
            val buffer = ByteArray(16 * 1024)
            target.stream.use { output ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    written += read
                    if (written > MAX_LAN_UPLOAD_BYTES) {
                        throw IllegalStateException("Upload too large")
                    }
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
            target.onComplete()
            val entity = DownloadEntity(
                systemId = taskSeq.incrementAndGet(),
                url = "lan://upload",
                fileName = fileName,
                mimeType = resolvedMime,
                localUri = target.uriString,
                status = DownloadStatus.Successful,
                bytesDownloaded = written,
                totalBytes = written,
            )
            val rowId = repository.insert(entity)
            entity.copy(id = rowId)
        } catch (_: Throwable) {
            target?.onAbort()
            null
        }
    }

    private fun deleteLocalFile(entity: DownloadEntity) {
        if (entity.localUri.isBlank()) return
        val uri = runCatching { Uri.parse(entity.localUri) }.getOrNull() ?: return
        if (uri.scheme == "file") {
            uri.path?.let { runCatching { File(it).delete() } }
        } else {
            runCatching { appContext.contentResolver.delete(uri, null, null) }
        }
    }

    private fun resolveShareableUri(context: Context, entity: DownloadEntity): Uri? {
        if (entity.status != DownloadStatus.Successful || entity.localUri.isBlank()) return null
        val rawUri = runCatching { Uri.parse(entity.localUri) }.getOrNull() ?: return null
        return if (rawUri.scheme == "file") {
            val file = rawUri.path?.let(::File) ?: return null
            if (!file.exists()) return null
            runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }.getOrNull()
        } else {
            rawUri
        }
    }

    private fun resolveOpenMimeType(fileName: String, storedMime: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val fromExt = when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            "pdf" -> "application/pdf"
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "txt", "log", "md", "json", "xml", "csv" -> "text/plain"
            "html", "htm" -> "text/html"
            "apk" -> "application/vnd.android.package-archive"
            "zip" -> "application/zip"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        }
        if (!fromExt.isNullOrBlank()) return fromExt
        if (storedMime.isNotBlank() && storedMime != "application/octet-stream") return storedMime
        return "*/*"
    }

    private suspend fun runDataUriDownload(
        initial: DownloadEntity,
        dataUri: String,
        fallbackMime: String?,
    ) {
        var current = initial.copy(
            status = DownloadStatus.Running,
            updatedAt = System.currentTimeMillis(),
        )
        repository.update(current)

        var target: OutputTarget? = null
        try {
            val comma = dataUri.indexOf(',')
            if (comma < 0) throw IllegalArgumentException("Invalid data URI")
            val meta = dataUri.substring(5, comma)
            val isBase64 = meta.contains(";base64", ignoreCase = true)
            val resolvedMime = meta.substringBefore(';').trim()
                .ifBlank { fallbackMime.orEmpty() }
                .ifBlank { "application/octet-stream" }
            val payload = dataUri.substring(comma + 1)
            val bytes = if (isBase64) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.UTF_8)
            }

            target = createOutputTarget(current.fileName, resolvedMime)
            current = current.copy(
                mimeType = resolvedMime,
                totalBytes = bytes.size.toLong(),
                localUri = target.uriString,
            )
            repository.update(current)

            target.stream.use { output ->
                output.write(bytes)
                output.flush()
            }
            target.onComplete()
            repository.update(
                current.copy(
                    status = DownloadStatus.Successful,
                    bytesDownloaded = bytes.size.toLong(),
                    totalBytes = bytes.size.toLong(),
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        } catch (ce: CancellationException) {
            target?.onAbort()
            repository.update(
                current.copy(
                    status = DownloadStatus.Cancelled,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            throw ce
        } catch (_: Throwable) {
            target?.onAbort()
            repository.update(
                current.copy(
                    status = DownloadStatus.Failed,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun runHttpDownload(
        initial: DownloadEntity,
        rawUrl: String,
        userAgent: String?,
        mimeType: String?,
        referer: String?,
    ) {
        var current = initial.copy(
            status = DownloadStatus.Running,
            updatedAt = System.currentTimeMillis(),
        )
        repository.update(current)

        var connection: HttpURLConnection? = null
        var target: OutputTarget? = null
        try {
            connection = openConnectionFollowingRedirects(rawUrl, userAgent, referer)
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }

            val total = connection.contentLengthLong.takeIf { it > 0 } ?: current.totalBytes
            val resolvedMime = mimeType?.takeIf { it.isNotBlank() }
                ?: connection.contentType?.substringBefore(';')?.trim().orEmpty()
                .ifBlank { "application/octet-stream" }

            target = createOutputTarget(current.fileName, resolvedMime)
            current = current.copy(totalBytes = total, mimeType = resolvedMime, localUri = target.uriString)
            repository.update(current)

            var downloaded = 0L
            var lastReportMs = 0L
            val buffer = ByteArray(16 * 1024)

            connection.inputStream.use { input ->
                target.stream.use { output ->
                    while (true) {
                        if (!kotlinx.coroutines.currentCoroutineContext().isActive) {
                            throw CancellationException("Download cancelled")
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastReportMs >= 300L) {
                            lastReportMs = now
                            current = current.copy(
                                bytesDownloaded = downloaded,
                                updatedAt = now,
                            )
                            repository.update(current)
                        }
                    }
                    output.flush()
                }
            }

            target.onComplete()
            repository.update(
                current.copy(
                    status = DownloadStatus.Successful,
                    bytesDownloaded = downloaded,
                    totalBytes = if (total > 0) total else downloaded,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        } catch (ce: CancellationException) {
            target?.onAbort()
            repository.update(
                current.copy(
                    status = DownloadStatus.Cancelled,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            throw ce
        } catch (_: Throwable) {
            target?.onAbort()
            repository.update(
                current.copy(
                    status = DownloadStatus.Failed,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun openConnectionFollowingRedirects(
        startUrl: String,
        userAgent: String?,
        referer: String?,
        maxRedirects: Int = 5,
    ): HttpURLConnection {
        var urlStr = startUrl
        repeat(maxRedirects + 1) {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                if (!userAgent.isNullOrBlank()) {
                    setRequestProperty("User-Agent", userAgent)
                }
                val cookies = CookieManager.getInstance().getCookie(urlStr)
                if (!cookies.isNullOrBlank()) {
                    setRequestProperty("Cookie", cookies)
                }
                if (!referer.isNullOrBlank()) {
                    setRequestProperty("Referer", referer)
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) return conn
                urlStr = URL(URL(urlStr), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private data class OutputTarget(
        val stream: OutputStream,
        val uriString: String,
        val onComplete: () -> Unit,
        val onAbort: () -> Unit,
    )

    private fun createOutputTarget(fileName: String, mimeType: String): OutputTarget {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create MediaStore download entry")
            val stream = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("Unable to open MediaStore output stream")
            return OutputTarget(
                stream = stream,
                uriString = uri.toString(),
                onComplete = {
                    val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                },
                onAbort = {
                    runCatching { resolver.delete(uri, null, null) }
                },
            )
        }

        val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(appContext.filesDir, "downloads")
        dir.mkdirs()
        val file = uniqueFile(dir, fileName)
        return OutputTarget(
            stream = FileOutputStream(file),
            uriString = Uri.fromFile(file).toString(),
            onComplete = {},
            onAbort = { runCatching { file.delete() } },
        )
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($i)$ext")
            i++
        }
        return candidate
    }

    private fun extensionForMime(mime: String): String {
        val mapped = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime.lowercase())
        if (!mapped.isNullOrBlank()) return mapped
        return when (mime.lowercase()) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/svg+xml" -> "svg"
            else -> "bin"
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        return cleaned.ifBlank { "download.bin" }
    }

    companion object {
        private const val MAX_LAN_UPLOAD_BYTES = 512L * 1024L * 1024L
    }
}
