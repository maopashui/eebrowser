package com.ee.browser.feature.capture

enum class CaptureType {
    Document,
    Script,
    Style,
    Image,
    Media,
    Font,
    Xhr,
    Other,
}

data class CapturedRequest(
    val id: Long,
    val tabId: String,
    val pageUrl: String,
    val url: String,
    val method: String,
    val requestHeaders: Map<String, String>,
    val isMainFrame: Boolean,
    val blocked: Boolean,
    val startedAt: Long,
    val resourceType: CaptureType,
)
