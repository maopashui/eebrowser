package com.ee.browser.ui.pages

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.data.db.entity.BookmarkEntity
import com.ee.browser.data.db.entity.DownloadEntity
import com.ee.browser.data.db.entity.DownloadStatus
import com.ee.browser.data.db.entity.HistoryEntity
import com.ee.browser.feature.search.SearchEngine
import com.ee.browser.ui.components.ApkActionsSheet
import com.ee.browser.ui.components.BookmarkEditDialog
import com.ee.browser.ui.components.BrowserCheckRow
import com.ee.browser.ui.components.BrowserDialog
import com.ee.browser.ui.components.BrowserDialogAction
import com.ee.browser.ui.components.BrowserIconButton
import com.ee.browser.ui.components.BrowserPanelScaffold
import com.ee.browser.ui.components.BrowserTextField
import com.ee.browser.ui.components.EmptyState
import com.ee.browser.ui.components.SimpleListItem
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeStrings
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val str = LocalEeStrings.current
    var editing by remember { mutableStateOf<BookmarkEntity?>(null) }
    var confirmClearHistory by remember { mutableStateOf(false) }

    BrowserPanelScaffold(
        title = if (tab == LibraryTab.Bookmarks) str.bookmarks else str.history,
        onBack = onClose,
        scrollable = false,
        trailing = {
            if (tab == LibraryTab.History && history.isNotEmpty()) {
                BrowserIconButton(
                    imageVector = EeIcons.Delete,
                    contentDescription = "清空历史",
                    onClick = { confirmClearHistory = true },
                    tint = EeColor.TextMuted,
                )
            }
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EeSpacing.Lg),
            horizontalArrangement = Arrangement.spacedBy(EeSpacing.Lg),
        ) {
            SegmentLabel(
                text = str.bookmarks,
                selected = tab == LibraryTab.Bookmarks,
                onClick = { onTabChange(LibraryTab.Bookmarks) },
            )
            SegmentLabel(
                text = str.history,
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
            dialogTitle = "编辑书签",
            initialTitle = target.title,
            initialUrl = target.url,
            onSave = { title, url ->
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
    onOpen: (DownloadEntity) -> Unit,
    onInstallApk: (DownloadEntity) -> Unit,
    isApk: (DownloadEntity) -> Boolean,
    onCancel: (Long) -> Unit,
    onRedownload: (DownloadEntity) -> Unit,
    onCopyUrl: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit,
    onRename: (DownloadEntity, String) -> Unit,
    onDelete: (DownloadEntity, deleteLocalFile: Boolean) -> Unit,
    onBatchDelete: (List<DownloadEntity>, deleteLocalFile: Boolean) -> Unit,
    onNewDownload: (url: String, fileName: String) -> Unit,
    onClear: (deleteLocalFiles: Boolean) -> Unit,
) {
    val str = LocalEeStrings.current
    var confirmClear by remember { mutableStateOf(false) }
    var clearAlsoDeleteFiles by remember { mutableStateOf(false) }
    var batchMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var actionTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    var apkTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    var renameTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    var deleteAlsoLocalFile by remember { mutableStateOf(true) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var batchAlsoDeleteFiles by remember { mutableStateOf(true) }
    var showNewDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        BrowserPanelScaffold(
            title = str.downloads,
            onBack = {
                if (batchMode) {
                    batchMode = false
                    selectedIds = emptySet()
                } else {
                    onClose()
                }
            },
            scrollable = false,
            trailing = {
                if (downloads.isNotEmpty() && !batchMode) {
                    BrowserIconButton(
                        imageVector = EeIcons.Delete,
                        contentDescription = "清空记录",
                        onClick = {
                            clearAlsoDeleteFiles = false
                            confirmClear = true
                        },
                        tint = EeColor.TextMuted,
                    )
                }
            },
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    if (downloads.isEmpty()) {
                        EmptyState(title = str.noDownloads, subtitle = str.noDownloadsHint)
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(downloads, key = { it.id }) { item ->
                                val selected = item.id in selectedIds
                                DownloadRow(
                                    item = item,
                                    batchMode = batchMode,
                                    selected = selected,
                                    onClick = {
                                        if (batchMode) {
                                            selectedIds = if (selected) {
                                                selectedIds - item.id
                                            } else {
                                                selectedIds + item.id
                                            }
                                        } else if (isApk(item)) {
                                            apkTarget = item
                                        } else {
                                            onOpen(item)
                                        }
                                    },
                                    onCancel = { onCancel(item.systemId) },
                                    onInfo = { actionTarget = item },
                                )
                                HorizontalDivider(
                                    thickness = EeSpacing.Hairline,
                                    color = EeColor.Hairline,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = EeSpacing.ThinBorder, color = EeColor.Hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EeColor.SurfaceContainerLowest)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .height(EeSpacing.BottomToolbarHeight)
                        .padding(horizontal = EeSpacing.Lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (batchMode) {
                        val allSelected = downloads.isNotEmpty() && selectedIds.size == downloads.size
                        Text(
                            text = if (allSelected) str.deselectAll else str.selectAll,
                            style = EeTypography.labelLarge.copy(color = EeColor.TextMuted),
                            modifier = Modifier
                                .clickable {
                                    selectedIds = if (allSelected) {
                                        emptySet()
                                    } else {
                                        downloads.map { it.id }.toSet()
                                    }
                                }
                                .padding(EeSpacing.Sm),
                        )
                        Text(
                            text = "${str.delete} (${selectedIds.size})",
                            style = EeTypography.labelLarge.copy(
                                color = if (selectedIds.isNotEmpty()) EeColor.Error else EeColor.TextMuted.copy(alpha = 0.4f),
                            ),
                            modifier = Modifier
                                .clickable(enabled = selectedIds.isNotEmpty()) {
                                    batchAlsoDeleteFiles = true
                                    confirmBatchDelete = true
                                }
                                .padding(EeSpacing.Sm),
                        )
                        Text(
                            text = str.done,
                            style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                            modifier = Modifier
                                .clickable {
                                    batchMode = false
                                    selectedIds = emptySet()
                                }
                                .padding(EeSpacing.Sm),
                        )
                    } else {
                        Text(
                            text = str.batchEdit,
                            style = EeTypography.labelLarge.copy(
                                color = if (downloads.isNotEmpty()) EeColor.TextMuted else EeColor.TextMuted.copy(alpha = 0.4f),
                            ),
                            modifier = Modifier
                                .clickable(enabled = downloads.isNotEmpty()) {
                                    batchMode = true
                                    selectedIds = emptySet()
                                }
                                .padding(EeSpacing.Sm),
                        )
                        Text(
                            text = str.newDownload,
                            style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                            modifier = Modifier
                                .clickable { showNewDialog = true }
                                .padding(EeSpacing.Sm),
                        )
                    }
                }
            }
        }

        actionTarget?.let { target ->
            DownloadActionsSheet(
                item = target,
                isApk = isApk(target),
                onDismiss = { actionTarget = null },
                onRedownload = {
                    actionTarget = null
                    onRedownload(target)
                },
                onCopyUrl = {
                    actionTarget = null
                    onCopyUrl(target)
                },
                onShare = {
                    actionTarget = null
                    onShare(target)
                },
                onRename = {
                    actionTarget = null
                    renameTarget = target
                },
                onInstall = {
                    actionTarget = null
                    onInstallApk(target)
                },
                onOpenExternal = {
                    actionTarget = null
                    onOpen(target)
                },
                onDeleteFile = {
                    actionTarget = null
                    deleteAlsoLocalFile = true
                    deleteTarget = target
                },
            )
        }

        apkTarget?.let { target ->
            ApkActionsSheet(
                fileName = target.fileName,
                onDismiss = { apkTarget = null },
                onInstall = {
                    apkTarget = null
                    onInstallApk(target)
                },
                onOpenExternal = {
                    apkTarget = null
                    onOpen(target)
                },
            )
        }
    }

    renameTarget?.let { target ->
        var draft by remember(target.id) { mutableStateOf(target.fileName) }
        BrowserDialog(
            title = str.rename,
            onDismiss = { renameTarget = null },
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    BrowserDialogAction(
                        text = str.cancel,
                        onClick = { renameTarget = null },
                        muted = true,
                    )
                    BrowserDialogAction(
                        text = str.save,
                        onClick = {
                            val clean = draft.trim()
                            if (clean.isNotEmpty()) {
                                onRename(target, clean)
                            }
                            renameTarget = null
                        },
                    )
                }
            },
        ) {
            BrowserTextField(
                label = str.nameLabel,
                value = draft,
                onValueChange = { draft = it },
            )
        }
    }

    if (showNewDialog) {
        var urlDraft by remember { mutableStateOf("") }
        var nameDraft by remember { mutableStateOf("") }
        BrowserDialog(
            title = str.newDownload,
            onDismiss = { showNewDialog = false },
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    BrowserDialogAction(
                        text = str.cancel,
                        onClick = { showNewDialog = false },
                        muted = true,
                    )
                    BrowserDialogAction(
                        text = str.downloads,
                        onClick = {
                            val u = urlDraft.trim()
                            if (u.isNotEmpty()) {
                                onNewDownload(u, nameDraft.trim())
                                showNewDialog = false
                            }
                        },
                    )
                }
            },
        ) {
            BrowserTextField(
                label = str.urlLabel,
                value = urlDraft,
                onValueChange = { urlDraft = it },
            )
            BrowserTextField(
                label = "${str.nameLabel}${str.optionalSuffix}",
                value = nameDraft,
                onValueChange = { nameDraft = it },
            )
        }
    }

    deleteTarget?.let { target ->
        BrowserDialog(
            title = str.deleteDownloadTitle,
            onDismiss = { deleteTarget = null },
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    BrowserDialogAction(
                        text = str.cancel,
                        onClick = { deleteTarget = null },
                        muted = true,
                    )
                    BrowserDialogAction(
                        text = str.delete,
                        destructive = true,
                        onClick = {
                            val alsoFile = deleteAlsoLocalFile
                            deleteTarget = null
                            onDelete(target, alsoFile)
                        },
                    )
                }
            },
        ) {
            Text(
                text = str.deleteDownloadMessage,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextMuted),
            )
            if (target.localUri.isNotBlank()) {
                BrowserCheckRow(
                    title = str.deleteLocalFileAlso,
                    checked = deleteAlsoLocalFile,
                    onCheckedChange = { deleteAlsoLocalFile = it },
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }
        }
    }

    if (confirmBatchDelete) {
        val targets = downloads.filter { it.id in selectedIds }
        BrowserDialog(
            title = str.deleteDownloadsTitle,
            onDismiss = { confirmBatchDelete = false },
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    BrowserDialogAction(
                        text = str.cancel,
                        onClick = { confirmBatchDelete = false },
                        muted = true,
                    )
                    BrowserDialogAction(
                        text = str.delete,
                        destructive = true,
                        onClick = {
                            val alsoFile = batchAlsoDeleteFiles
                            confirmBatchDelete = false
                            onBatchDelete(targets, alsoFile)
                            selectedIds = emptySet()
                            batchMode = false
                        },
                    )
                }
            },
        ) {
            Text(
                text = str.deleteDownloadsMessage(targets.size),
                style = EeTypography.bodyMedium.copy(color = EeColor.TextMuted),
            )
            if (targets.any { it.localUri.isNotBlank() }) {
                BrowserCheckRow(
                    title = str.deleteLocalFileAlso,
                    checked = batchAlsoDeleteFiles,
                    onCheckedChange = { batchAlsoDeleteFiles = it },
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }
        }
    }

    if (confirmClear) {
        BrowserDialog(
            title = str.clearDownloadsTitle,
            onDismiss = { confirmClear = false },
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    BrowserDialogAction(
                        text = str.cancel,
                        onClick = { confirmClear = false },
                        muted = true,
                    )
                    BrowserDialogAction(
                        text = str.clear,
                        destructive = true,
                        onClick = {
                            val alsoFiles = clearAlsoDeleteFiles
                            confirmClear = false
                            onClear(alsoFiles)
                        },
                    )
                }
            },
        ) {
            Text(
                text = str.clearDownloadsMessage,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextMuted),
            )
            BrowserCheckRow(
                title = str.deleteLocalFileAlso,
                checked = clearAlsoDeleteFiles,
                onCheckedChange = { clearAlsoDeleteFiles = it },
                modifier = Modifier.padding(horizontal = 0.dp),
            )
        }
    }
}

@Composable
private fun DownloadActionsSheet(
    item: DownloadEntity,
    isApk: Boolean,
    onDismiss: () -> Unit,
    onRedownload: () -> Unit,
    onCopyUrl: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onInstall: () -> Unit,
    onOpenExternal: () -> Unit,
    onDeleteFile: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EeColor.Scrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(EeColor.SurfaceContainerLowest)
                .clickable(enabled = false) {}
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(vertical = EeSpacing.Md),
        ) {
            Text(
                text = item.fileName,
                style = EeTypography.titleSmall.copy(color = EeColor.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Sm),
            )
            val str = LocalEeStrings.current
            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            SheetActionRow(text = str.redownload, onClick = onRedownload)
            SheetActionRow(text = str.copyUrl, onClick = onCopyUrl)
            SheetActionRow(text = str.shareFile, onClick = onShare)
            SheetActionRow(text = str.rename, onClick = onRename)
            if (isApk) {
                SheetActionRow(text = str.installApk, onClick = onInstall)
            }
            SheetActionRow(text = str.openInOtherApp, onClick = onOpenExternal)
            HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            SheetActionRow(text = str.deleteFile, destructive = true, onClick = onDeleteFile)
        }
    }
}

@Composable
private fun SheetActionRow(
    text: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        style = EeTypography.bodyMedium.copy(
            color = if (destructive) EeColor.Error else EeColor.TextPrimary,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
    )
}

@Composable
fun SearchEnginePickerDialog(
    current: SearchEngine,
    onSelect: (SearchEngine) -> Unit,
    onDismiss: () -> Unit,
) {
    val str = LocalEeStrings.current
    BrowserDialog(
        title = str.searchEngineTitle,
        onDismiss = onDismiss,
        actions = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                BrowserDialogAction(
                    text = str.close,
                    onClick = onDismiss,
                    muted = true,
                )
            }
        },
    ) {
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
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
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
            imageVector = if (item.isShortcut) EeIcons.StarFilled else EeIcons.StarOutline,
            contentDescription = if (item.isShortcut) "取消主页快捷" else "设为主页快捷",
            onClick = onToggleShortcut,
            tint = if (item.isShortcut) EeColor.Accent else EeColor.TextMuted,
        )
        BrowserIconButton(
            imageVector = EeIcons.Delete,
            contentDescription = "删除书签",
            onClick = onDelete,
            tint = EeColor.TextMuted,
        )
    }
}

@Composable
private fun DownloadRow(
    item: DownloadEntity,
    batchMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onCancel: () -> Unit,
    onInfo: () -> Unit,
) {
    val str = LocalEeStrings.current
    val progress = if (item.totalBytes > 0) {
        (item.bytesDownloaded.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val active = item.status == DownloadStatus.Queued ||
        item.status == DownloadStatus.Running ||
        item.status == DownloadStatus.Paused
    val rowClickable = batchMode || (item.status == DownloadStatus.Successful && item.localUri.isNotBlank())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = rowClickable, onClick = onClick)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(EeSpacing.Xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
        ) {
            if (batchMode) {
                Text(
                    text = if (selected) "●" else "○",
                    style = EeTypography.bodyMedium.copy(
                        color = if (selected) EeColor.TextPrimary else EeColor.TextMuted,
                    ),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.fileName,
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusLabel(str, item),
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!batchMode) {
                if (active) {
                    Text(
                        text = str.cancel,
                        style = EeTypography.labelLarge.copy(color = EeColor.TextMuted),
                        modifier = Modifier
                            .clickable(onClick = onCancel)
                            .padding(EeSpacing.Sm),
                    )
                } else {
                    BrowserIconButton(
                        imageVector = EeIcons.Info,
                        contentDescription = "文件操作",
                        onClick = onInfo,
                        tint = EeColor.TextMuted,
                    )
                }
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

private fun formatTime(epochMs: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    return fmt.format(Date(epochMs))
}

private fun statusLabel(str: EeStrings, item: DownloadEntity): String {
    val size = when {
        item.totalBytes > 0 -> "${formatBytes(item.bytesDownloaded)} / ${formatBytes(item.totalBytes)}"
        item.bytesDownloaded > 0 -> formatBytes(item.bytesDownloaded)
        else -> ""
    }
    val status = when (item.status) {
        DownloadStatus.Queued -> str.downloadQueued
        DownloadStatus.Running -> str.downloadRunning
        DownloadStatus.Paused -> str.downloadPaused
        DownloadStatus.Successful -> str.downloadSuccessful
        DownloadStatus.Failed -> str.downloadFailed
        DownloadStatus.Cancelled -> str.downloadCancelled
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
