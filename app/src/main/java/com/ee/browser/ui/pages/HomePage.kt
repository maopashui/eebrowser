package com.ee.browser.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

val DefaultHomeShortcuts = listOf(
    ShortcutBookmark("1", "GitHub", "https://github.com", "GH"),
    ShortcutBookmark("2", "V2EX", "https://www.v2ex.com", "V2"),
    ShortcutBookmark("3", "知乎", "https://www.zhihu.com", "知"),
    ShortcutBookmark("4", "少数派", "https://sspai.com", "少"),
    ShortcutBookmark("5", "维基", "https://zh.wikipedia.org", "W"),
)

/**
 * Home content aligned with eebrowser_2 / eebrowser_1 background:
 * logo, search field mid-upper, shortcut grid 5 per row.
 */
@Composable
fun HomePage(
    shortcuts: List<ShortcutBookmark>,
    onSearchClick: () -> Unit,
    onShortcutClick: (ShortcutBookmark) -> Unit,
    modifier: Modifier = Modifier,
) {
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
            onClick = onSearchClick,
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
                ShortcutItem(item = item, onClick = { onShortcutClick(item) })
            }
        }
    }
}

@Composable
private fun ShortcutItem(
    item: ShortcutBookmark,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick),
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
