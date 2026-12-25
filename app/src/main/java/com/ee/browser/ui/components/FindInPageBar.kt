package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun FindInPageBar(
    query: String,
    activeMatch: Int,
    matchCount: Int,
    onQueryChange: (String) -> Unit,
    onFindNext: () -> Unit,
    onFindPrev: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    mutedColor: Color = Color.Unspecified,
) {
    val str = LocalEeStrings.current
    val focusRequester = remember { FocusRequester() }
    val barColor = if (containerColor != Color.Unspecified) containerColor else EeColor.SurfaceContainerLowest
    val textColor = if (contentColor != Color.Unspecified) contentColor else EeColor.TextPrimary
    val iconMuted = if (mutedColor != Color.Unspecified) mutedColor else EeColor.TextMuted
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val hasMatches = matchCount > 0
    val countText = when {
        query.isBlank() -> ""
        hasMatches -> str.findMatchCount(activeMatch.coerceAtLeast(1), matchCount)
        else -> str.findNoMatches
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(EeSpacing.OmniboxHeight)
            .background(barColor)
            .padding(horizontal = EeSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrowserIcon(
            imageVector = EeIcons.Search,
            contentDescription = null,
            tint = iconMuted,
            size = 18.dp,
        )
        Spacer(modifier = Modifier.width(EeSpacing.Sm))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = EeTypography.bodyMedium.copy(color = textColor),
            cursorBrush = SolidColor(EeColor.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onFindNext() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = str.findInPageHint,
                            style = EeTypography.bodyMedium.copy(color = iconMuted),
                        )
                    }
                    inner()
                }
            },
        )
        if (countText.isNotEmpty()) {
            Text(
                text = countText,
                style = EeTypography.labelMedium.copy(
                    fontSize = 12.sp,
                    color = if (hasMatches) iconMuted else EeColor.Error,
                ),
                modifier = Modifier.padding(horizontal = EeSpacing.Xs),
            )
        }
        BrowserIconButton(
            imageVector = EeIcons.ArrowUp,
            contentDescription = str.findPrevMatch,
            onClick = onFindPrev,
            enabled = hasMatches,
            tint = if (hasMatches) iconMuted else iconMuted.copy(alpha = 0.35f),
            iconSize = 18.dp,
            hitSize = 32.dp,
        )
        BrowserIconButton(
            imageVector = EeIcons.ArrowDown,
            contentDescription = str.findNextMatch,
            onClick = onFindNext,
            enabled = hasMatches,
            tint = if (hasMatches) iconMuted else iconMuted.copy(alpha = 0.35f),
            iconSize = 18.dp,
            hitSize = 32.dp,
        )
        BrowserIconButton(
            imageVector = EeIcons.Close,
            contentDescription = str.close,
            onClick = onClose,
            tint = iconMuted,
            iconSize = 18.dp,
            hitSize = 32.dp,
        )
    }
}
