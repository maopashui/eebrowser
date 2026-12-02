package com.ee.browser.ui.pages

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ee.browser.ui.components.BookmarkEditDialog
import com.ee.browser.ui.components.BrowserDialog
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
            modifier = Modifier.padding(top = 136.dp, bottom = EeSpacing.Xl),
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
        BookmarkEditDialog(
            dialogTitle = "编辑快捷方式",
            initialTitle = target.title,
            initialUrl = target.url,
            onSave = { title, url ->
                onShortcutEdit(target, title, url)
                editing = null
            },
            onDismiss = { editing = null },
            onDelete = {
                editing = null
                confirmDelete = target
            },
        )
    }

    confirmDelete?.let { target ->
        BrowserDialog(
            title = "删除快捷方式",
            message = "确定将「${target.title}」从主页移除？书签列表中仍会保留。",
            confirmText = "删除",
            confirmDestructive = true,
            onConfirm = {
                onShortcutDelete(target)
                confirmDelete = null
            },
            onDismiss = { confirmDelete = null },
        )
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
