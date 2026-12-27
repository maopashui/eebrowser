package com.ee.browser.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.components.BrowserIcon
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun ScanResultTopBar(
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    mutedColor: Color = Color.Unspecified,
) {
    val str = LocalEeStrings.current
    val barColor = if (containerColor != Color.Unspecified) containerColor else EeColor.Background
    val titleColor = if (contentColor != Color.Unspecified) contentColor else EeColor.TextPrimary
    val iconColor = if (mutedColor != Color.Unspecified) mutedColor else EeColor.TextMuted
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(EeSpacing.OmniboxHeight)
            .background(barColor)
            .padding(horizontal = EeSpacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrowserIcon(
            imageVector = EeIcons.QrScan,
            contentDescription = str.scanResultTitle,
            tint = iconColor,
            size = 18.dp,
        )
        Spacer(modifier = Modifier.width(EeSpacing.Sm))
        Text(
            text = str.scanResultTitle,
            style = EeTypography.titleMedium.copy(color = titleColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ScanResultPage(
    result: String,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
) {
    val pageColor = if (containerColor != Color.Unspecified) containerColor else EeColor.Background
    val textColor = if (contentColor != Color.Unspecified) contentColor else EeColor.TextPrimary
    SelectionContainer {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(pageColor)
                .verticalScroll(rememberScrollState())
                .padding(EeSpacing.Lg)
                .padding(bottom = EeSpacing.HintBarHeight),
        ) {
            Text(
                text = result,
                style = EeTypography.bodyLarge.copy(color = textColor),
            )
        }
    }
}
