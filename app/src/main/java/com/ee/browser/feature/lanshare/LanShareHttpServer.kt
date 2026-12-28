package com.ee.browser.feature.lanshare

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

internal class LanShareHttpServer(
    private val listFiles: () -> List<LanShareFile>,
    private val openFile: (Long) -> LanShareStream?,
    private val uploadEnabled: () -> Boolean,
    private val saveUpload: (fileName: String, mimeType: String, input: InputStream) -> Boolean,
) {
    private val running = AtomicBoolean(false)
    private val workers = Executors.newCachedThreadPool(
        object : ThreadFactory {
            private val seq = AtomicInteger()
            override fun newThread(r: Runnable): Thread =
                Thread(r, "ee-lan-share-${seq.incrementAndGet()}").also { it.isDaemon = true }
        },
    )
    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null

    fun start(preferredPort: Int = DEFAULT_PORT): Int {
        stop()
        var lastError: Exception? = null
        for (port in preferredPort until preferredPort + 10) {
            try {
                val socket = ServerSocket()
                socket.reuseAddress = true
                socket.bind(InetSocketAddress("0.0.0.0", port))
                serverSocket = socket
                running.set(true)
                acceptThread = Thread({ acceptLoop(socket) }, "ee-lan-share").also {
                    it.isDaemon = true
                    it.start()
                }
                return port
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw lastError ?: IOException("Unable to bind LAN share port")
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread = null
        clients.toList().forEach { runCatching { it.close() } }
        clients.clear()
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (running.get()) {
            val client = try {
                socket.accept()
            } catch (_: Exception) {
                break
            }
            clients.add(client)
            workers.execute { handleClient(client) }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.soTimeout = 120_000
        try {
            socket.use { client ->
                val input = BufferedInputStream(client.getInputStream())
                val output = BufferedOutputStream(client.getOutputStream())
                val request = readRequest(input) ?: run {
                    writeText(output, 400, "Bad Request", "Bad Request")
                    return
                }
                route(request, input, output)
                output.flush()
            }
        } catch (_: Exception) {
            runCatching { socket.close() }
        } finally {
            clients.remove(socket)
        }
    }

    private fun route(
        request: HttpRequest,
        input: InputStream,
        output: OutputStream,
    ) {
        val path = request.path.substringBefore('?')
        when {
            request.method == "GET" && (path == "/" || path.isEmpty()) -> writeListing(output)
            request.method == "GET" && path.startsWith("/d/") ->
                writeDownload(output, path.removePrefix("/d/"))
            request.method == "POST" && path == "/upload" -> handleUpload(request, input, output)
            request.method == "GET" && path == "/favicon.ico" ->
                writeBytes(output, 204, "image/x-icon", ByteArray(0))
            else -> writeText(output, 404, "Not Found", "Not Found")
        }
    }

    private fun writeListing(output: OutputStream) {
        val files = listFiles()
        val uploadOn = uploadEnabled()
        val rows = if (files.isEmpty()) {
            "<tr><td colspan=\"3\">No files</td></tr>"
        } else {
            files.joinToString("") { file ->
                val name = escape(file.name)
                val href = "/d/${file.id}"
                "<tr><td><a href=\"$href\">$name</a></td><td>${formatSize(file.size)}</td>" +
                    "<td><a href=\"$href\">Download</a></td></tr>"
            }
        }
        val uploadForm = if (uploadOn) {
            """
            <hr>
            <form method="post" action="/upload" enctype="multipart/form-data">
              <input type="file" name="file">
              <input type="submit" value="Upload">
            </form>
            """.trimIndent()
        } else {
            ""
        }
        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>Index of /</title>
            </head>
            <body>
              <h1>Index of /</h1>
              <p>Path: /</p>
              <table border="1" cellpadding="6" cellspacing="0">
                <tr><th>Name</th><th>Size</th><th></th></tr>
                $rows
              </table>
              $uploadForm
            </body>
            </html>
        """.trimIndent()
        writeBytes(output, 200, "text/html; charset=utf-8", html.toByteArray(StandardCharsets.UTF_8))
    }

    private fun writeDownload(output: OutputStream, rawId: String) {
        val id = rawId.toLongOrNull()
        if (id == null || rawId.contains("..") || rawId.contains('/')) {
            writeText(output, 404, "Not Found", "Not Found")
            return
        }
        val stream = openFile(id)
        if (stream == null) {
            writeText(output, 404, "Not Found", "Not Found")
            return
        }
        stream.input.use { input ->
            val mime = stream.mimeType.ifBlank { "application/octet-stream" }
            val encoded = URLEncoder.encode(stream.fileName, "UTF-8").replace("+", "%20")
            val headers = buildString {
                append("HTTP/1.1 200 OK\r\n")
                append("Content-Type: $mime\r\n")
                if (stream.size >= 0) append("Content-Length: ${stream.size}\r\n")
                append(
                    "Content-Disposition: attachment; filename=\"${asciiName(stream.fileName)}\"; " +
                        "filename*=UTF-8''$encoded\r\n",
                )
                append("Connection: close\r\n\r\n")
            }
            output.write(headers.toByteArray(StandardCharsets.US_ASCII))
            input.copyTo(output)
        }
    }

    private fun handleUpload(
        request: HttpRequest,
        input: InputStream,
        output: OutputStream,
    ) {
        if (!uploadEnabled()) {
            writeText(output, 403, "Forbidden", "Upload disabled")
            return
        }
        val contentType = request.headers["content-type"].orEmpty()
        val length = request.headers["content-length"]?.toLongOrNull() ?: -1L
        if (!contentType.contains("multipart/form-data", ignoreCase = true) || length <= 0L) {
            writeText(output, 400, "Bad Request", "Invalid upload")
            return
        }
        if (length > MAX_UPLOAD_BYTES) {
            writeText(output, 413, "Payload Too Large", "File too large")
            return
        }
        val boundary = boundaryOf(contentType)
        if (boundary.isNullOrBlank()) {
            writeText(output, 400, "Bad Request", "Missing boundary")
            return
        }
        val limited = LimitedInputStream(input, length)
        val saved = readAndSaveFirstFile(limited, boundary)
        when (saved) {
            SaveResult.Ok -> {
                val redirect =
                    "HTTP/1.1 303 See Other\r\nLocation: /\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                output.write(redirect.toByteArray(StandardCharsets.US_ASCII))
            }
            SaveResult.NoFile -> writeText(output, 400, "Bad Request", "No file")
            SaveResult.TooLarge -> writeText(output, 413, "Payload Too Large", "File too large")
            SaveResult.Failed -> writeText(output, 500, "Internal Server Error", "Upload failed")
        }
    }

    private fun readAndSaveFirstFile(input: InputStream, boundary: String): SaveResult {
        val marker = "--$boundary"
        val first = readLine(input) ?: return SaveResult.NoFile
        if (!first.startsWith(marker)) return SaveResult.NoFile
        while (true) {
            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLine(input) ?: return SaveResult.NoFile
                if (line.isEmpty()) break
                val idx = line.indexOf(':')
                if (idx > 0) {
                    headers[line.substring(0, idx).trim().lowercase()] =
                        line.substring(idx + 1).trim()
                }
            }
            val disposition = headers["content-disposition"].orEmpty()
            val fileName = filenameOf(disposition)
            val mime = headers["content-type"].orEmpty().ifBlank { "application/octet-stream" }
            val part = BoundaryInputStream(input, "\r\n$marker")
            if (!fileName.isNullOrBlank()) {
                if (part.exceededLimit()) return SaveResult.TooLarge
                val ok = runCatching { saveUpload(fileName, mime, part) }.getOrDefault(false)
                return if (ok && !part.exceededLimit() && part.foundBoundary()) {
                    SaveResult.Ok
                } else if (part.exceededLimit()) {
                    SaveResult.TooLarge
                } else {
                    SaveResult.Failed
                }
            }
            part.drain()
            if (part.foundBoundary()) {
                val suffix = readLine(input).orEmpty()
                if (suffix.startsWith("--")) return SaveResult.NoFile
            } else {
                return SaveResult.NoFile
            }
        }
    }

    private fun readRequest(input: InputStream): HttpRequest? {
        val headerBytes = ByteArrayOutputStream()
        var match = 0
        while (headerBytes.size() < MAX_HEADER_BYTES) {
            val next = input.read()
            if (next < 0) return null
            headerBytes.write(next)
            match = when {
                next == CR && (match == 0 || match == 2) -> match + 1
                next == LF && (match == 1 || match == 3) -> match + 1
                else -> 0
            }
            if (match == 4) break
        }
        if (match != 4) return null
        val headerText = headerBytes.toString(StandardCharsets.ISO_8859_1.name())
        val lines = headerText.split("\r\n")
        val requestLine = lines.firstOrNull()?.split(' ') ?: return null
        if (requestLine.size < 2) return null
        val headers = mutableMapOf<String, String>()
        lines.drop(1).forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
            }
        }
        val rawPath = requestLine[1]
        val path = runCatching { URLDecoder.decode(rawPath, "UTF-8") }.getOrDefault(rawPath)
        return HttpRequest(
            method = requestLine[0].uppercase(),
            path = path,
            headers = headers,
        )
    }

    private fun writeText(output: OutputStream, code: Int, status: String, body: String) {
        writeBytes(output, code, "text/plain; charset=utf-8", body.toByteArray(StandardCharsets.UTF_8), status)
    }

    private fun writeBytes(
        output: OutputStream,
        code: Int,
        contentType: String,
        body: ByteArray,
        status: String = reason(code),
    ) {
        val header = "HTTP/1.1 $code $status\r\n" +
            "Content-Type: $contentType\r\n" +
            "Content-Length: ${body.size}\r\n" +
            "Connection: close\r\n\r\n"
        output.write(header.toByteArray(StandardCharsets.US_ASCII))
        output.write(body)
    }

    private data class HttpRequest(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
    )

    private enum class SaveResult {
        Ok,
        NoFile,
        TooLarge,
        Failed,
    }

    private class LimitedInputStream(
        private val source: InputStream,
        private var remaining: Long,
    ) : InputStream() {
        override fun read(): Int {
            if (remaining <= 0L) return -1
            val value = source.read()
            if (value >= 0) remaining--
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (remaining <= 0L) return -1
            val toRead = minOf(len.toLong(), remaining).toInt()
            val read = source.read(b, off, toRead)
            if (read > 0) remaining -= read.toLong()
            return read
        }
    }

    private class BoundaryInputStream(
        private val source: InputStream,
        delimiter: String,
    ) : InputStream() {
        private val delim = delimiter.toByteArray(StandardCharsets.ISO_8859_1)
        private val window = ByteArray(delim.size)
        private var windowSize = 0
        private val pending = ArrayDeque<Byte>()
        private var eof = false
        private var boundaryFound = false
        private var produced = 0L
        private var overLimit = false

        fun foundBoundary(): Boolean = boundaryFound

        fun exceededLimit(): Boolean = overLimit

        fun drain() {
            val buf = ByteArray(4096)
            while (read(buf) >= 0) {
                // discard
            }
        }

        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n < 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            var written = 0
            while (written < len) {
                if (pending.isNotEmpty()) {
                    b[off + written] = pending.removeFirst()
                    written++
                    continue
                }
                if (boundaryFound || overLimit || (eof && windowSize == 0)) {
                    return if (written == 0) -1 else written
                }
                pump()
            }
            return written
        }

        private fun pump() {
            if (boundaryFound || overLimit) return
            val next = if (eof) -1 else source.read()
            if (next < 0) {
                eof = true
                for (i in 0 until windowSize) pending.addLast(window[i])
                windowSize = 0
                return
            }
            if (windowSize < delim.size) {
                window[windowSize++] = next.toByte()
                if (windowSize == delim.size && window.contentEquals(delim)) {
                    boundaryFound = true
                }
                return
            }
            pending.addLast(window[0])
            produced++
            if (produced > MAX_UPLOAD_BYTES) {
                overLimit = true
                pending.clear()
                windowSize = 0
                return
            }
            System.arraycopy(window, 1, window, 0, delim.size - 1)
            window[delim.size - 1] = next.toByte()
            if (window.contentEquals(delim)) {
                boundaryFound = true
            }
        }
    }

    companion object {
        const val DEFAULT_PORT = 17890
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val MAX_UPLOAD_BYTES = 512L * 1024L * 1024L
        private const val CR = '\r'.code
        private const val LF = '\n'.code

        private fun reason(code: Int): String = when (code) {
            200 -> "OK"
            204 -> "No Content"
            400 -> "Bad Request"
            403 -> "Forbidden"
            404 -> "Not Found"
            413 -> "Payload Too Large"
            else -> "Error"
        }

        private fun escape(value: String): String = buildString(value.length) {
            value.forEach { ch ->
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    else -> append(ch)
                }
            }
        }

        private fun formatSize(size: Long): String {
            if (size < 0) return "-"
            if (size < 1024) return "$size B"
            val kb = size / 1024.0
            if (kb < 1024) return String.format("%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024) return String.format("%.1f MB", mb)
            return String.format("%.1f GB", mb / 1024.0)
        }

        private fun asciiName(name: String): String =
            name.map { if (it.code in 32..126 && it != '"' && it != '\\') it else '_' }
                .joinToString("")
                .ifBlank { "download.bin" }

        private fun boundaryOf(contentType: String): String? {
            val part = contentType.split(';').map { it.trim() }
                .firstOrNull { it.startsWith("boundary=", ignoreCase = true) }
                ?: return null
            return part.substringAfter('=').trim().trim('"')
        }

        private fun filenameOf(disposition: String): String? {
            val star = Regex("filename\\*=UTF-8''([^;]+)", RegexOption.IGNORE_CASE)
                .find(disposition)?.groupValues?.getOrNull(1)
            if (!star.isNullOrBlank()) {
                return runCatching { URLDecoder.decode(star, "UTF-8") }.getOrNull()
            }
            val quoted = Regex("filename=\"([^\"]+)\"").find(disposition)?.groupValues?.getOrNull(1)
            if (!quoted.isNullOrBlank()) return quoted
            return Regex("filename=([^;]+)").find(disposition)?.groupValues?.getOrNull(1)?.trim()
        }

        private fun readLine(input: InputStream): String? {
            val out = ByteArrayOutputStream()
            while (true) {
                val next = input.read()
                if (next < 0) {
                    return if (out.size() == 0) null else out.toString(StandardCharsets.ISO_8859_1.name())
                }
                if (next == LF) break
                if (next != CR) out.write(next)
            }
            return out.toString(StandardCharsets.ISO_8859_1.name())
        }
    }
}
