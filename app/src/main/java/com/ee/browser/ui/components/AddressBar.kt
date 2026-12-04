package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

enum class SslDisplayState {
    Secure,
    Insecure,
    None,
}

@Composable
fun AddressBar(
    title: String,
    url: String,
    isEditing: Boolean,
    editText: String,
    sslState: SslDisplayState,
    isLoading: Boolean,
    loadingProgress: Float,
    onStartEdit: () -> Unit,
    onEditTextChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onCancelEdit: () -> Unit,
    onReload: () -> Unit,
    onStopLoading: () -> Unit,
    onSearchEngineClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Home tab: blank title area, no refresh/stop control. */
    isHomePage: Boolean = false,
) {
    val str = LocalEeStrings.current
    Column(modifier = modifier.fillMaxWidth().background(EeColor.SurfaceContainerLowest)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(EeSpacing.OmniboxHeight)
                .padding(horizontal = EeSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EeSpacing.Xs),
        ) {
            if (isEditing) {
                BrowserIconButton(
                    imageVector = EeIcons.Search,
                    contentDescription = "切换搜索引擎",
                    onClick = onSearchEngineClick,
                    tint = EeColor.TextMuted,
                )
            } else {
                when (sslState) {
                    SslDisplayState.Secure -> BrowserIcon(
                        imageVector = EeIcons.Lock,
                        contentDescription = "安全连接",
                        tint = EeColor.TextMuted,
                        size = 18.dp,
                    )
                    SslDisplayState.Insecure -> BrowserIcon(
                        imageVector = EeIcons.Public,
                        contentDescription = "不安全连接",
                        tint = EeColor.TextMuted,
                        size = 18.dp,
                    )
                    SslDisplayState.None -> Spacer(modifier = Modifier.width(EeSpacing.Sm))
                }
            }

            if (isEditing) {
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                BasicTextField(
                    value = editText,
                    onValueChange = onEditTextChange,
                    singleLine = true,
                    textStyle = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                    cursorBrush = SolidColor(EeColor.Accent),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { onSubmit(editText) }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .padding(horizontal = EeSpacing.Xs, vertical = EeSpacing.Xs),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (editText.isEmpty()) {
                                Text(
                                    text = str.searchOrUrlHint,
                                    style = EeTypography.bodyMedium.copy(color = EeColor.TextMuted),
                                )
                            }
                            inner()
                        }
                    },
                )
                if (editText.isNotEmpty()) {
                    BrowserIconButton(
                        imageVector = EeIcons.Close,
                        contentDescription = str.clearInput,
                        onClick = { onEditTextChange("") },
                        tint = EeColor.TextMuted,
                    )
                }
                Text(
                    text = str.go,
                    style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                    modifier = Modifier
                        .clickable { onSubmit(editText) }
                        .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
                )
            } else {
                val display = when {
                    isHomePage -> str.home
                    title.isNotBlank() -> title
                    else -> url
                }
                Text(
                    text = display,
                    style = EeTypography.bodyMedium.copy(
                        fontSize = 15.sp,
                        color = if (isHomePage || display.isBlank()) {
                            EeColor.TextMuted
                        } else {
                            EeColor.OnSurfaceVariant
                        },
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onStartEdit)
                        .padding(horizontal = EeSpacing.Xs),
                )
                if (!isHomePage) {
                    if (isLoading) {
                        BrowserIconButton(
                            imageVector = EeIcons.Close,
                            contentDescription = str.stopLoading,
                            onClick = onStopLoading,
                            tint = EeColor.TextMuted,
                        )
                    } else {
                        BrowserIconButton(
                            imageVector = EeIcons.Refresh,
                            contentDescription = str.reload,
                            onClick = onReload,
                            tint = EeColor.TextMuted,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(36.dp))
                }
            }
        }

        if (isLoading && !isEditing && !isHomePage) {
            LinearProgressIndicator(
                progress = { loadingProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(EeSpacing.Hairline),
                color = EeColor.Accent,
                trackColor = EeColor.SurfaceContainer,
            )
        }
    }
}
