package com.ee.browser.feature.lanshare

import android.content.Context
import com.ee.browser.data.db.entity.DownloadStatus
import com.ee.browser.feature.download.DownloadCoordinator
import com.ee.browser.feature.download.DownloadRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import java.io.InputStream

class LanShareController(
    context: Context,
    private val repository: DownloadRepository,
    private val coordinator: DownloadCoordinator,
) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(LanShareState())
    val state: StateFlow<LanShareState> = _state.asStateFlow()

    private var server: LanShareHttpServer? = null

    fun start(): StartResult {
        if (_state.value.running) return StartResult.AlreadyRunning
        val ip = LanAddress.ipv4(appContext) ?: return StartResult.NoLanAddress
        val http = LanShareHttpServer(
            listFiles = { listShareFiles() },
            openFile = { id -> openShareFile(id) },
            uploadEnabled = { _state.value.uploadEnabled },
            saveUpload = { name, mime, input -> saveUpload(name, mime, input) },
        )
        return try {
            val port = http.start()
            server = http
            _state.value = LanShareState(
                running = true,
                url = "http://$ip:$port",
                uploadEnabled = false,
            )
            StartResult.Started
        } catch (_: Exception) {
            http.stop()
            StartResult.Failed
        }
    }

    fun stop() {
        server?.stop()
        server = null
        _state.value = LanShareState()
    }

    fun setUploadEnabled(enabled: Boolean) {
        val current = _state.value
        if (!current.running) return
        _state.value = current.copy(uploadEnabled = enabled)
    }

    private fun listShareFiles(): List<LanShareFile> = runBlocking {
        repository.all()
            .filter { it.status == DownloadStatus.Successful && coordinator.localFileAvailable(it) }
            .map { entity ->
                LanShareFile(
                    id = entity.id,
                    name = entity.fileName,
                    size = coordinator.localFileSize(entity),
                    mimeType = entity.mimeType,
                )
            }
    }

    private fun openShareFile(id: Long): LanShareStream? = runBlocking {
        val entity = repository.findById(id) ?: return@runBlocking null
        if (entity.status != DownloadStatus.Successful) return@runBlocking null
        val input = coordinator.openLocalInput(entity) ?: return@runBlocking null
        LanShareStream(
            input = input,
            size = coordinator.localFileSize(entity),
            mimeType = entity.mimeType.ifBlank { "application/octet-stream" },
            fileName = entity.fileName,
        )
    }

    private fun saveUpload(fileName: String, mimeType: String, input: InputStream): Boolean =
        runBlocking {
            coordinator.importUploadedFile(fileName, mimeType, input) != null
        }

    enum class StartResult {
        Started,
        AlreadyRunning,
        NoLanAddress,
        Failed,
    }
}
