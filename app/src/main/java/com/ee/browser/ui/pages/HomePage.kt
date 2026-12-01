package com.ee.browser.ui.pages

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ee.browser.ui.components.BrowserSearchField
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

data class ShortcutBookmark(
    val id: String,
    val title: String,
    val url: String,
    val glyph: String,
)

/**
 * Home content: logo, in-place search field, shortcut grid (5 per row).
 */
@Composable
fun HomePage(
    shortcuts: List<ShortcutBookmark>,
    onSubmitSearch: (String) -> Unit,
    onShortcutClick: (ShortcutBookmark) -> Unit,
    onShortcutEdit: (ShortcutBookmark, String, String) -> Unit,
    onShortcutDelete: (ShortcutBookmark) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchText by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<ShortcutBookmark?>(null) }
    var confirmDelete by remember { mutableStateOf<ShortcutBookmark?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EeColor.Background)
            .padding(horizontal = EeSpacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "ee",
            style = EeTypography.headlineLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
                color = EeColor.TextPrimary,
            ),
            modifier = Modifier.padding(top = 72.dp, bottom = EeSpacing.Xl),
        )

        BrowserSearchField(
            value = searchText,
            onValueChange = { searchText = it },
            onSubmit = { raw ->
                val trimmed = raw.trim()
                if (trimmed.isNotEmpty()) {
                    onSubmitSearch(trimmed)
                    searchText = ""
                }
            },
            modifier = Modifier.padding(bottom = 36.dp),
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(EeSpacing.Md),
            contentPadding = PaddingValues(bottom = EeSpacing.Lg),
            userScrollEnabled = false,
        ) {
            items(shortcuts, key = { it.id }) { item ->
                ShortcutItem(
                    item = item,
                    onClick = { onShortcutClick(item) },
                    onLongClick = { editing = item },
                )
            }
        }
    }

    editing?.let { target ->
        ShortcutActionDialog(
            item = target,
            onEdit = { title, url ->
                onShortcutEdit(target, title, url)
                editing = null
            },
            onDelete = {
                editing = null
                confirmDelete = target
            },
            onDismiss = { editing = null },
        )
    }

    confirmDelete?.let { target ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { confirmDelete = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(EeSpacing.Hairline, EeColor.HairlineStrong, EeShape.Lg)
                    .background(EeColor.SurfaceContainerLowest, EeShape.Lg)
                    .padding(EeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(EeSpacing.Md),
            ) {
                Text(text = "删除快捷方式", style = EeTypography.titleMedium)
                Text(
                    text = "确定将「${target.title}」从主页移除？书签列表中仍会保留。",
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextMuted),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "取消",
                        style = EeTypography.labelLarge.copy(color = EeColor.TextMuted),
                        modifier = Modifier
                            .clickable { confirmDelete = null }
                            .padding(EeSpacing.Sm),
                    )
                    Text(
                        text = "删除",
                        style = EeTypography.labelLarge.copy(color = EeColor.Error),
                        modifier = Modifier
                            .clickable {
                                onShortcutDelete(target)
                                confirmDelete = null
                            }
                            .padding(EeSpacing.Sm),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutItem(
    item: ShortcutBookmark,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .border(EeSpacing.Hairline, EeColor.Hairline, EeShape.Lg)
                .background(EeColor.SurfaceContainerLowest, EeShape.Lg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = item.glyph,
                style = EeTypography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = EeColor.TextPrimary,
                ),
                maxLines = 1,
            )
        }
        Text(
            text = item.title,
            style = EeTypography.labelMedium.copy(
                fontSize = 11.sp,
                color = EeColor.OnSurfaceVariant,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun ShortcutActionDialog(
    item: ShortcutBookmark,
    onEdit: (String, String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(item.id) { mutableStateOf(item.title) }
    var url by remember(item.id) { mutableStateOf(item.url) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(EeSpacing.Hairline, EeColor.HairlineStrong, EeShape.Lg)
                .background(EeColor.SurfaceContainerLowest, EeShape.Lg)
                .padding(EeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(EeSpacing.Md),
        ) {
            Text(text = "编辑快捷方式", style = EeTypography.titleMedium)
            HomeEditField(label = "名称", value = title, onValueChange = { title = it })
            HomeEditField(label = "网址", value = url, onValueChange = { url = it })
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "删除",
                    style = EeTypography.labelLarge.copy(color = EeColor.Error),
                    modifier = Modifier
                        .clickable(onClick = onDelete)
                        .padding(EeSpacing.Sm),
                )
                Row {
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
                            .clickable { onEdit(title.trim(), url.trim()) }
                            .padding(EeSpacing.Sm),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeEditField(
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
