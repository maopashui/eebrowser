package com.ee.browser.ui.pages

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.ee.browser.feature.capture.CaptureType
import com.ee.browser.feature.capture.CapturedRequest
import com.ee.browser.feature.capture.NetworkCapture
import com.ee.browser.ui.components.BrowserPanelScaffold
import com.ee.browser.ui.components.EmptyState
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CaptureFilter {
    All,
    Document,
    Script,
    Style,
    Image,
    Media,
    Blocked,
}

@Composable
fun CapturePanel(
    requests: List<CapturedRequest>,
    recording: Boolean,
    showPause: Boolean = true,
    onClose: () -> Unit,
    onTogglePause: () -> Unit,
    onClear: () -> Unit,
    onReloadPage: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onCopyCurl: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val str = LocalEeStrings.current
    var filter by remember { mutableStateOf(CaptureFilter.All) }
    var selected by remember { mutableStateOf<CapturedRequest?>(null) }
    val visible = remember(requests, filter) {
        requests.filter { item ->
            when (filter) {
                CaptureFilter.All -> true
                CaptureFilter.Document -> item.resourceType == CaptureType.Document
                CaptureFilter.Script -> item.resourceType == CaptureType.Script
                CaptureFilter.Style -> item.resourceType == CaptureType.Style
                CaptureFilter.Image -> item.resourceType == CaptureType.Image
                CaptureFilter.Media -> item.resourceType == CaptureType.Media
                CaptureFilter.Blocked -> item.blocked
            }
        }.asReversed()
    }

    val current = selected
    if (current != null) {
        BackHandler { selected = null }
        CaptureDetail(
            item = current,
            onBack = { selected = null },
            onCopyUrl = onCopyUrl,
            onCopyCurl = onCopyCurl,
            onOpenUrl = onOpenUrl,
        )
        return
    }

    BrowserPanelScaffold(
        title = str.networkCapture,
        onBack = onClose,
        trailing = {
            if (showPause) {
                Text(
                    text = if (recording) str.capturePause else str.captureResume,
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                    modifier = Modifier
                        .clickable(onClick = onTogglePause)
                        .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (recording) str.captureRecording else str.capturePaused,
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(EeSpacing.Md)) {
                    Text(
                        text = str.reload,
                        style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                        modifier = Modifier.clickable(onClick = onReloadPage),
                    )
                    Text(
                        text = str.clear,
                        style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                        modifier = Modifier.clickable(onClick = onClear),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Xs),
                horizontalArrangement = Arrangement.spacedBy(EeSpacing.Md),
            ) {
                CaptureChip(str.sniffAll, filter == CaptureFilter.All) { filter = CaptureFilter.All }
                CaptureChip(str.captureDocument, filter == CaptureFilter.Document) {
                    filter = CaptureFilter.Document
                }
                CaptureChip(str.captureScript, filter == CaptureFilter.Script) {
                    filter = CaptureFilter.Script
                }
                CaptureChip(str.captureStyle, filter == CaptureFilter.Style) {
                    filter = CaptureFilter.Style
                }
                CaptureChip(str.sniffImage, filter == CaptureFilter.Image) {
                    filter = CaptureFilter.Image
                }
                CaptureChip(str.sniffVideo, filter == CaptureFilter.Media) {
                    filter = CaptureFilter.Media
                }
                CaptureChip(str.captureBlocked, filter == CaptureFilter.Blocked) {
                    filter = CaptureFilter.Blocked
                }
            }
            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (visible.isEmpty()) {
                    EmptyState(
                        title = str.captureEmpty,
                        subtitle = str.captureEmptyHint,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(visible, key = { it.id }) { item ->
                            CaptureRow(item = item, onClick = { selected = item })
                            HorizontalDivider(
                                thickness = EeSpacing.Hairline,
                                color = EeColor.Hairline,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptureDetail(
    item: CapturedRequest,
    onBack: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onCopyCurl: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val str = LocalEeStrings.current
    var revealSensitive by remember { mutableStateOf(false) }
    val headers = remember(item, revealSensitive) {
        NetworkCapture.maskHeaders(item.requestHeaders, revealSensitive)
    }
    val cookieValue = remember(item) {
        item.requestHeaders.entries
            .firstOrNull { it.key.equals("Cookie", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }
    }
    BrowserPanelScaffold(
        title = str.captureDetail,
        onBack = onBack,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(EeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
        ) {
            DetailLine(str.captureMethod, item.method)
            DetailLine(str.urlLabel, item.url)
            DetailLine(str.capturePage, item.pageUrl.ifBlank { "—" })
            DetailLine(str.captureType, typeLabel(item.resourceType, str))
            DetailLine(
                str.captureStatus,
                if (item.blocked) str.captureBlocked else str.captureAllowed,
            )
            DetailLine(str.captureTime, formatTime(item.startedAt))
            DetailLine(str.captureCookie, cookieValue ?: str.captureNoCookie)
            Row(horizontalArrangement = Arrangement.spacedBy(EeSpacing.Md)) {
                Text(
                    text = str.copyUrl,
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                    modifier = Modifier.clickable { onCopyUrl(item.url) },
                )
                Text(
                    text = str.captureCopyCurl,
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                    modifier = Modifier.clickable {
                        onCopyCurl(NetworkCapture.toCurl(item, includeCookies = revealSensitive))
                    },
                )
                Text(
                    text = str.sniffOpen,
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                    modifier = Modifier.clickable { onOpenUrl(item.url) },
                )
            }
            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = str.captureHeaders,
                    style = EeTypography.titleSmall.copy(color = EeColor.TextPrimary),
                )
                Text(
                    text = if (revealSensitive) str.captureHideSensitive else str.captureShowSensitive,
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                    modifier = Modifier.clickable { revealSensitive = !revealSensitive },
                )
            }
            if (headers.isEmpty()) {
                Text(
                    text = str.captureNoHeaders,
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                )
            } else {
                headers.forEach { (key, value) ->
                    Text(
                        text = "$key: $value",
                        style = EeTypography.bodySmall.copy(color = EeColor.TextPrimary),
                    )
                }
            }
        }
    }
}

@Composable
private fun CaptureRow(
    item: CapturedRequest,
    onClick: () -> Unit,
) {
    val str = LocalEeStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(EeSpacing.Xs),
    ) {
        Text(
            text = "${item.method}  ${typeLabel(item.resourceType, str)}" +
                if (item.blocked) "  ${str.captureBlocked}" else "",
            style = EeTypography.labelMedium.copy(
                color = if (item.blocked) EeColor.TextMuted else EeColor.TextPrimary,
            ),
        )
        Text(
            text = item.url,
            style = EeTypography.bodySmall.copy(
                color = if (item.blocked) EeColor.TextMuted else EeColor.TextPrimary,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(EeSpacing.Xs)) {
        Text(
            text = label,
            style = EeTypography.labelMedium.copy(color = EeColor.TextMuted),
        )
        Text(
            text = value,
            style = EeTypography.bodySmall.copy(color = EeColor.TextPrimary),
        )
    }
}

@Composable
private fun CaptureChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        style = EeTypography.bodyMedium.copy(
            color = if (selected) EeColor.TextPrimary else EeColor.TextMuted,
        ),
        modifier = Modifier
            .clickable(onClick = onClick)
            .background(if (selected) EeColor.SurfaceContainerHigh else EeColor.Background)
            .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
    )
}

private fun typeLabel(type: CaptureType, str: com.ee.browser.ui.theme.EeStrings) = when (type) {
    CaptureType.Document -> str.captureDocument
    CaptureType.Script -> str.captureScript
    CaptureType.Style -> str.captureStyle
    CaptureType.Image -> str.sniffImage
    CaptureType.Media -> str.sniffVideo
    CaptureType.Font -> str.captureFont
    CaptureType.Xhr -> str.captureXhr
    CaptureType.Other -> str.captureOther
}

private fun formatTime(time: Long): String =
    SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(time))
