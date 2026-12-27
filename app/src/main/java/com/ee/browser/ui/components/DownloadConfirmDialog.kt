package com.ee.browser.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings
import java.util.Locale

data class PendingDownload(
    val url: String,
    val userAgent: String?,
    val contentDisposition: String?,
    val mimeType: String?,
    val contentLength: Long,
    val suggestedFileName: String,
    val referer: String? = null,
)

@Composable
fun DownloadConfirmDialog(
    pending: PendingDownload,
    onCopyUrl: (String) -> Unit,
    onConfirm: (fileName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val str = LocalEeStrings.current
    var fileName by remember(pending.url, pending.suggestedFileName) {
        mutableStateOf(pending.suggestedFileName)
    }

    BrowserDialog(
        title = str.downloads,
        onDismiss = onDismiss,
        actions = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrowserDialogAction(
                    text = str.copyUrl,
                    onClick = { onCopyUrl(pending.url) },
                    muted = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrowserDialogAction(
                        text = str.cancel,
                        onClick = onDismiss,
                        muted = true,
                    )
                    BrowserDialogAction(
                        text = str.downloads,
                        onClick = {
                            val clean = fileName.trim().ifBlank { pending.suggestedFileName }
                            onConfirm(clean)
                        },
                    )
                }
            }
        },
    ) {
        BrowserTextField(
            label = str.nameLabel,
            value = fileName,
            onValueChange = { fileName = it },
        )
        val urlPreview = when {
            pending.url.startsWith("data:", ignoreCase = true) -> {
                val header = pending.url.substringBefore(',', missingDelimiterValue = "data:").take(64)
                "$header (inline data)"
            }
            pending.url.length > 200 -> pending.url.take(200) + "…"
            else -> pending.url
        }
        val meta = buildString {
            if (pending.contentLength > 0) {
                append(formatSize(pending.contentLength))
                append(" · ")
            }
            append(urlPreview)
        }
        Text(
            text = meta,
            style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "${bytes}B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1fKB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1fMB", mb)
    return String.format(Locale.US, "%.1fGB", mb / 1024.0)
}
