package com.ee.browser.ui.pages

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.ee.browser.ui.components.BrowserPanelScaffold
import com.ee.browser.ui.components.EmptyState
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row

@Composable
fun PageSourcePanel(
    source: String,
    loading: Boolean,
    onClose: () -> Unit,
    onCopy: () -> Unit,
    onRefresh: () -> Unit,
) {
    val str = LocalEeStrings.current
    val lines = remember(source) {
        if (source.isEmpty()) emptyList() else source.split('\n')
    }
    BrowserPanelScaffold(
        title = str.pageSource,
        onBack = onClose,
        trailing = {
            Row {
                Text(
                    text = str.reload,
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                    modifier = Modifier
                        .clickable(onClick = onRefresh)
                        .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
                )
                Text(
                    text = str.copySource,
                    style = EeTypography.bodyMedium.copy(
                        color = if (source.isNotEmpty()) EeColor.TextPrimary else EeColor.TextMuted,
                    ),
                    modifier = Modifier
                        .clickable(enabled = source.isNotEmpty(), onClick = onCopy)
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
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> {
                        EmptyState(
                            title = str.pageSourceLoading,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    source.isEmpty() -> {
                        EmptyState(
                            title = str.pageSourceEmpty,
                            subtitle = str.pageSourceEmptyHint,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    else -> {
                        SelectionContainer {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Sm),
                            ) {
                                itemsIndexed(lines) { _, line ->
                                    Text(
                                        text = line.ifEmpty { " " },
                                        style = EeTypography.bodySmall.copy(
                                            color = EeColor.TextPrimary,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
