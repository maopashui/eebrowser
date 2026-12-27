package com.ee.browser.ui.pages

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ee.browser.feature.sniff.SniffKind
import com.ee.browser.feature.sniff.SniffedResource
import com.ee.browser.ui.components.BottomDrawerScaffold
import com.ee.browser.ui.components.BrowserIcon
import com.ee.browser.ui.components.BrowserPanelScaffold
import com.ee.browser.ui.components.EmptyState
import com.ee.browser.ui.components.SheetActionRow
import com.ee.browser.ui.components.SimpleListItem
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

private enum class SniffFilter {
    All,
    Video,
    Audio,
    Image,
    File,
}

@Composable
fun SnifferPanel(
    resources: List<SniffedResource>,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
    onDownload: (SniffedResource) -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val str = LocalEeStrings.current
    var filter by remember { mutableStateOf(SniffFilter.All) }
    var actionTarget by remember { mutableStateOf<SniffedResource?>(null) }
    val visible = remember(resources, filter) {
        resources.filter { item ->
            when (filter) {
                SniffFilter.All -> true
                SniffFilter.Video -> item.kind == SniffKind.Video
                SniffFilter.Audio -> item.kind == SniffKind.Audio
                SniffFilter.Image -> item.kind == SniffKind.Image
                SniffFilter.File -> item.kind == SniffKind.Document
            }
        }
    }

    BrowserPanelScaffold(
        title = str.resourceSniff,
        onBack = onClose,
        trailing = {
            Text(
                text = str.reload,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                modifier = Modifier
                    .clickable(onClick = onRefresh)
                    .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
            )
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
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Sm),
                horizontalArrangement = Arrangement.spacedBy(EeSpacing.Md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(str.sniffAll, filter == SniffFilter.All) { filter = SniffFilter.All }
                FilterChip(str.sniffVideo, filter == SniffFilter.Video) { filter = SniffFilter.Video }
                FilterChip(str.sniffAudio, filter == SniffFilter.Audio) { filter = SniffFilter.Audio }
                FilterChip(str.sniffImage, filter == SniffFilter.Image) { filter = SniffFilter.Image }
                FilterChip(str.sniffFile, filter == SniffFilter.File) { filter = SniffFilter.File }
            }
            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (visible.isEmpty()) {
                    EmptyState(
                        title = str.sniffEmpty,
                        subtitle = str.sniffEmptyHint,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(visible, key = { it.url }) { item ->
                            SimpleListItem(
                                title = item.fileNameHint.ifBlank { item.url },
                                subtitle = item.url,
                                meta = kindLabel(item.kind, str),
                                onClick = { actionTarget = item },
                                leading = {
                                    BrowserIcon(
                                        imageVector = iconFor(item.kind),
                                        contentDescription = null,
                                        tint = EeColor.TextPrimary,
                                    )
                                },
                            )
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

    val target = actionTarget
    BottomDrawerScaffold(
        visible = target != null,
        onDismissRequest = { actionTarget = null },
        animated = true,
    ) {
        if (target != null) {
            Text(
                text = target.fileNameHint.ifBlank { target.url },
                style = EeTypography.titleSmall.copy(color = EeColor.TextPrimary),
                maxLines = 1,
                modifier = Modifier.padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Sm),
            )
            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            SheetActionRow(text = str.downloads, onClick = {
                actionTarget = null
                onDownload(target)
            })
            SheetActionRow(text = str.copyUrl, onClick = {
                actionTarget = null
                onCopyUrl(target.url)
            })
            SheetActionRow(text = str.sniffOpen, onClick = {
                actionTarget = null
                onOpenUrl(target.url)
            })
        }
    }
}

@Composable
private fun FilterChip(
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
            .background(
                if (selected) EeColor.SurfaceContainerHigh else EeColor.Background,
            )
            .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
    )
}

private fun iconFor(kind: SniffKind) = when (kind) {
    SniffKind.Video -> EeIcons.Play
    SniffKind.Audio -> EeIcons.Audio
    SniffKind.Image -> EeIcons.PhotoLibrary
    SniffKind.Document -> EeIcons.Download
}

private fun kindLabel(kind: SniffKind, str: com.ee.browser.ui.theme.EeStrings) = when (kind) {
    SniffKind.Video -> str.sniffVideo
    SniffKind.Audio -> str.sniffAudio
    SniffKind.Image -> str.sniffImage
    SniffKind.Document -> str.sniffFile
}
