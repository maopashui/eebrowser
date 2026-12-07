package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.data.db.entity.BookmarkEntity
import com.ee.browser.data.db.entity.HistoryEntity
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

enum class OmniboxSuggestionKind {
    Bookmark,
    History,
    Search,
}

data class OmniboxSuggestion(
    val id: String,
    val title: String,
    val url: String,
    val kind: OmniboxSuggestionKind,
)

fun buildOmniboxSuggestions(
    query: String,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    searchEngineLabel: String,
    limitPerGroup: Int = 8,
): List<OmniboxSuggestion> {
    val q = query.trim()
    val needle = q.lowercase()
    val result = ArrayList<OmniboxSuggestion>()

    if (q.isNotEmpty()) {
        result += OmniboxSuggestion(
            id = "search:$q",
            title = searchEngineLabel,
            url = q,
            kind = OmniboxSuggestionKind.Search,
        )
    }

    fun matches(title: String, url: String): Boolean {
        if (needle.isEmpty()) return true
        return title.lowercase().contains(needle) || url.lowercase().contains(needle)
    }

    val bookmarkHits = bookmarks
        .asSequence()
        .filter { matches(it.title, it.url) }
        .take(limitPerGroup)
        .map {
            OmniboxSuggestion(
                id = "bm:${it.id}",
                title = com.ee.browser.core.common.UrlUtils.displayTitle(it.title, it.url),
                url = it.url,
                kind = OmniboxSuggestionKind.Bookmark,
            )
        }
        .toList()
    result += bookmarkHits

    val bookmarkUrls = bookmarkHits.map { it.url }.toHashSet()
    val historyHits = history
        .asSequence()
        .filter { matches(it.title, it.url) && it.url !in bookmarkUrls }
        .take(limitPerGroup)
        .map {
            OmniboxSuggestion(
                id = "hi:${it.id}",
                title = com.ee.browser.core.common.UrlUtils.displayTitle(it.title, it.url),
                url = it.url,
                kind = OmniboxSuggestionKind.History,
            )
        }
        .toList()
    result += historyHits

    return result
}

@Composable
fun OmniboxSuggestPage(
    query: String,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    searchEngineLabel: String,
    onSuggestionClick: (OmniboxSuggestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    val str = LocalEeStrings.current
    val suggestions = remember(query, bookmarks, history, searchEngineLabel) {
        buildOmniboxSuggestions(
            query = query,
            bookmarks = bookmarks,
            history = history,
            searchEngineLabel = searchEngineLabel,
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EeColor.Background),
    ) {
        if (suggestions.isEmpty()) {
            EmptyState(
                title = str.omniboxSuggestEmpty,
                subtitle = str.omniboxSuggestEmptyHint,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(suggestions, key = { it.id }) { item ->
                    OmniboxSuggestionRow(
                        item = item,
                        query = query,
                        searchWithLabel = str.searchWithEngine,
                        bookmarkLabel = str.bookmarks,
                        historyLabel = str.history,
                        onClick = { onSuggestionClick(item) },
                    )
                    HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
                }
            }
        }
    }
}

@Composable
private fun OmniboxSuggestionRow(
    item: OmniboxSuggestion,
    query: String,
    searchWithLabel: (String) -> String,
    bookmarkLabel: String,
    historyLabel: String,
    onClick: () -> Unit,
) {
    val (icon, meta) = when (item.kind) {
        OmniboxSuggestionKind.Search -> EeIcons.Search to searchWithLabel(item.title)
        OmniboxSuggestionKind.Bookmark -> EeIcons.StarOutline to bookmarkLabel
        OmniboxSuggestionKind.History -> EeIcons.Public to historyLabel
    }
    val title = when (item.kind) {
        OmniboxSuggestionKind.Search -> {
            val q = query.trim()
            if (q.isEmpty()) item.title else "“$q”"
        }
        else -> item.title
    }
    val subtitle = when (item.kind) {
        OmniboxSuggestionKind.Search -> meta
        else -> item.url
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Md),
    ) {
        BrowserIcon(
            imageVector = icon,
            contentDescription = null,
            tint = EeColor.TextMuted,
            size = 18.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.kind != OmniboxSuggestionKind.Search) {
            Text(
                text = meta,
                style = EeTypography.labelSmall.copy(color = EeColor.TextMuted),
                maxLines = 1,
            )
        }
    }
}
