package com.ee.browser.feature.sniff

enum class SniffKind {
    Video,
    Audio,
    Image,
    Document,
}

enum class SniffSource {
    Network,
    Dom,
}

data class SniffedResource(
    val url: String,
    val pageUrl: String,
    val kind: SniffKind,
    val mimeType: String? = null,
    val contentLength: Long = -1L,
    val source: SniffSource = SniffSource.Network,
    val fileNameHint: String = "",
)
