package com.ee.browser.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.data.db.entity.BookmarkEntity
import com.ee.browser.data.db.entity.DownloadEntity
import com.ee.browser.data.db.entity.DownloadStatus
import com.ee.browser.data.db.entity.HistoryEntity
import com.ee.browser.feature.search.SearchEngine
import com.ee.browser.ui.components.BrowserDialog
import com.ee.browser.ui.components.BrowserIconButton
import com.ee.browser.ui.components.EmptyState
import com.ee.browser.ui.components.SimpleListItem
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.ExperimentalFoundationApi

enum class LibraryTab {
    Bookmarks,
    History,
}

@Composable
fun BookmarksHistoryPanel(
    tab: LibraryTab,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    onTabChange: (LibraryTab) -> Unit,
    onClose: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onToggleShortcut: (Long, Boolean) -> Unit,
    onEditBookmark: (Long, String, String) -> Unit,
    onDeleteHistory: (Long) -> Unit,
    onClearHistory: () -> Unit,
) {
    var editing by remember { mutableStateOf<BookmarkEntity?>(null) }
    var confirmClearHistory by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EeColor.Background),
    ) {
        PanelTopBar(
            title = if (tab == LibraryTab.Bookmarks) "书签" else "历史",
            onBack = onClose,
            trailing = {
                if (tab == LibraryTab.History && history.isNotEmpty()) {
                    BrowserIconButton(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "清空历史",
                        onClick = { confirmClearHistory = true },
                        tint = EeColor.TextMuted,
                    )
                }
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EeSpacing.Lg),
            horizontalArrangement = Arrangement.spacedBy(EeSpacing.Lg),
        ) {
            SegmentLabel(
                text = "书签",
                selected = tab == LibraryTab.Bookmarks,
                onClick = { onTabChange(LibraryTab.Bookmarks) },
            )
            SegmentLabel(
                text = "历史",
                selected = tab == LibraryTab.History,
                onClick = { onTabChange(LibraryTab.History) },
            )
        }
        HorizontalDivider(
            thickness = EeSpacing.Hairline,
            color = EeColor.Hairline,
            modifier = Modifier.padding(top = EeSpacing.Sm),
        )

        when (tab) {
            LibraryTab.Bookmarks -> {
                if (bookmarks.isEmpty()) {
                    EmptyState(title = "暂无书签", subtitle = "浏览时点击收藏即可添加")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(bookmarks, key = { it.id }) { item ->
                            BookmarkRow(
                                item = item,
                                onOpen = { onOpenUrl(item.url) },
                                onDelete = { onDeleteBookmark(item.id) },
                                onToggleShortcut = { onToggleShortcut(item.id, !item.isShortcut) },
                                onEdit = { editing = item },
                            )
                            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
                        }
                    }
                }
            }
            LibraryTab.History -> {
                if (history.isEmpty()) {
                    EmptyState(title = "暂无历史", subtitle = "普通标签访问过的页面会出现在这里")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(history, key = { it.id }) { item ->
                            SimpleListItem(
                                title = item.title,
                                subtitle = item.url,
                                meta = formatTime(item.visitedAt),
                                onClick = { onOpenUrl(item.url) },
                                onTrailingClick = { onDeleteHistory(item.id) },
                            )
                            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
                        }
                    }
                }
            }
        }
    }

    editing?.let { target ->
        BookmarkEditDialog(
            initialTitle = target.title,
            initialUrl = target.url,
            onConfirm = { title, url ->
                onEditBookmark(target.id, title, url)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }

    if (confirmClearHistory) {
        BrowserDialog(
            title = "清空历史",
            message = "确定删除全部历史记录吗？",
            confirmText = "清空",
            confirmDestructive = true,
            onConfirm = {
                confirmClearHistory = false
                onClearHistory()
            },
            onDismiss = { confirmClearHistory = false },
        )
    }
}

@Composable
fun DownloadsPanel(
    downloads: List<DownloadEntity>,
    onClose: () -> Unit,
    onCancel: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onClear: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EeColor.Background),
    ) {
        PanelTopBar(
            title = "下载",
            onBack = onClose,
            trailing = {
                if (downloads.isNotEmpty()) {
                    BrowserIconButton(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "清空记录",
                        onClick = { confirmClear = true },
                        tint = EeColor.TextMuted,
                    )
                }
            },
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)

        if (downloads.isEmpty()) {
            EmptyState(title = "暂无下载", subtitle = "网页发起的下载会显示在这里")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(downloads, key = { it.id }) { item ->
                    DownloadRow(
                        item = item,
                        onCancel = { onCancel(item.systemId) },
                        onDelete = { onDelete(item.id) },
                    )
                    HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
                }
            }
        }
    }

    if (confirmClear) {
        BrowserDialog(
            title = "清空下载记录",
            message = "仅清除本应用中的下载记录，不会删除已下载文件。",
            confirmText = "清空",
            confirmDestructive = true,
            onConfirm = {
                confirmClear = false
                onClear()
            },
            onDismiss = { confirmClear = false },
        )
    }
}

@Composable
fun SearchEnginePickerDialog(
    current: SearchEngine,
    onSelect: (SearchEngine) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(EeSpacing.Hairline, EeColor.HairlineStrong, EeShape.Lg)
                .background(EeColor.SurfaceContainerLowest, EeShape.Lg)
                .padding(EeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
        ) {
            Text(text = "搜索引擎", style = EeTypography.titleMedium)
            SearchEngine.entries.forEach { engine ->
                val selected = engine == current
                Text(
                    text = if (selected) "✓ ${engine.label}" else "    ${engine.label}",
                    style = EeTypography.bodyMedium.copy(
                        color = if (selected) EeColor.TextPrimary else EeColor.TextMuted,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelect(engine)
                            onDismiss()
                        }
                        .padding(vertical = EeSpacing.Sm),
                )
            }
        }
    }
}

@Composable
private fun PanelTopBar(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(EeSpacing.OmniboxHeight)
            .padding(horizontal = EeSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrowserIconButton(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "返回",
            onClick = onBack,
        )
        Text(
            text = title,
            style = EeTypography.titleMedium,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = EeSpacing.Sm),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing()
    }
}

@Composable
private fun SegmentLabel(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        style = EeTypography.labelLarge.copy(
            color = if (selected) EeColor.TextPrimary else EeColor.TextMuted,
        ),
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = EeSpacing.Sm),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookmarkRow(
    item: BookmarkEntity,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onToggleShortcut: () -> Unit,
    onEdit: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onEdit)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = EeTypography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.url,
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BrowserIconButton(
            imageVector = if (item.isShortcut) Icons.Outlined.Star else Icons.Outlined.StarBorder,
            contentDescription = if (item.isShortcut) "取消主页快捷" else "设为主页快捷",
            onClick = onToggleShortcut,
            tint = if (item.isShortcut) EeColor.Accent else EeColor.TextMuted,
        )
        BrowserIconButton(
            imageVector = Icons.Outlined.Delete,
            contentDescription = "删除书签",
            onClick = onDelete,
            tint = EeColor.TextMuted,
        )
    }
}

@Composable
private fun DownloadRow(
    item: DownloadEntity,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    val progress = if (item.totalBytes > 0) {
        (item.bytesDownloaded.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val active = item.status == DownloadStatus.Queued ||
        item.status == DownloadStatus.Running ||
        item.status == DownloadStatus.Paused

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(EeSpacing.Xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.fileName,
                    style = EeTypography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusLabel(item),
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (active) {
                Text(
                    text = "取消",
                    style = EeTypography.labelLarge.copy(color = EeColor.TextMuted),
                    modifier = Modifier
                        .clickable(onClick = onCancel)
                        .padding(EeSpacing.Sm),
                )
            } else {
                BrowserIconButton(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "删除记录",
                    onClick = onDelete,
                    tint = EeColor.TextMuted,
                )
            }
        }
        if (active) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = EeColor.Accent,
                trackColor = EeColor.SurfaceContainer,
            )
        }
    }
}

@Composable
private fun BookmarkEditDialog(
    initialTitle: String,
    initialUrl: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var url by remember { mutableStateOf(initialUrl) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(EeSpacing.Hairline, EeColor.HairlineStrong, EeShape.Lg)
                .background(EeColor.SurfaceContainerLowest, EeShape.Lg)
                .padding(EeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(EeSpacing.Md),
        ) {
            Text(text = "编辑书签", style = EeTypography.titleMedium)
            EditField(label = "名称", value = title, onValueChange = { title = it })
            EditField(label = "网址", value = url, onValueChange = { url = it })
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = "取消",
                    style = EeTypography.labelLarge.copy(color = EeColor.TextMuted),
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(EeSpacing.Sm),
                )
                Text(
                    text = "保存",
                    style = EeTypography.labelLarge,
                    modifier = Modifier
                        .clickable { onConfirm(title.trim(), url.trim()) }
                        .padding(EeSpacing.Sm),
                )
            }
        }
    }
}

@Composable
private fun EditField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(EeSpacing.Xs)) {
        Text(text = label, style = EeTypography.labelMedium.copy(color = EeColor.TextMuted))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
            cursorBrush = SolidColor(EeColor.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .border(EeSpacing.Hairline, EeColor.Hairline, EeShape.Default)
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Sm),
        )
    }
}

private fun formatTime(epochMs: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    return fmt.format(Date(epochMs))
}

private fun statusLabel(item: DownloadEntity): String {
    val size = when {
        item.totalBytes > 0 -> "${formatBytes(item.bytesDownloaded)} / ${formatBytes(item.totalBytes)}"
        item.bytesDownloaded > 0 -> formatBytes(item.bytesDownloaded)
        else -> ""
    }
    val status = when (item.status) {
        DownloadStatus.Queued -> "排队中"
        DownloadStatus.Running -> "下载中"
        DownloadStatus.Paused -> "已暂停"
        DownloadStatus.Successful -> "已完成"
        DownloadStatus.Failed -> "失败"
        DownloadStatus.Cancelled -> "已取消"
    }
    return if (size.isBlank()) status else "$status · $size"
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "${bytes}B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1fKB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1fMB", mb)
    return String.format(Locale.US, "%.1fGB", mb / 1024.0)
}
