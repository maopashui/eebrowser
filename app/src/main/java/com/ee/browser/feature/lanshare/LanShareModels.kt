package com.ee.browser.feature.lanshare

import java.io.InputStream

data class LanShareState(
    val running: Boolean = false,
    val url: String = "",
    val uploadEnabled: Boolean = false,
)

data class LanShareFile(
    val id: Long,
    val name: String,
    val size: Long,
    val mimeType: String,
)

data class LanShareStream(
    val input: InputStream,
    val size: Long,
    val mimeType: String,
    val fileName: String,
)
