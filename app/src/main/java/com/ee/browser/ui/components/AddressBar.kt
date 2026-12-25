package com.ee.browser.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

enum class SslDisplayState {
    Secure,
    Insecure,
    None,
}

private enum class LeadingIconKind {
    Search,
    Secure,
    Insecure,
    Loading,
    Reader,
    None,
}

/** Leading omnibox icon size — matches the loaded-page lock/public icon. */
private val OmniboxLeadingIconSize = 18.dp

/** Gap from leading icon to title/hint text (loaded-page baseline). */
private val OmniboxIconTextGap = EeSpacing.Sm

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
    /** Home tab: search affordance + hint, no refresh/stop control. */
    isHomePage: Boolean = false,
    textMode: Boolean = false,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    mutedColor: Color = Color.Unspecified,
    onScanClick: (() -> Unit)? = null,
    onOmniboxBoundsInWindow: ((Rect) -> Unit)? = null,
) {
    val str = LocalEeStrings.current
    val barColor = if (containerColor.isSpecified()) containerColor else EeColor.SurfaceContainerLowest
    val titleColor = if (contentColor.isSpecified()) contentColor else EeColor.OnSurfaceVariant
    val iconMuted = if (mutedColor.isSpecified()) mutedColor else EeColor.TextMuted
    Column(modifier = modifier.fillMaxWidth().background(barColor)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(EeSpacing.OmniboxHeight)
                .padding(horizontal = EeSpacing.Sm)
                .onGloballyPositioned { coords ->
                    onOmniboxBoundsInWindow?.invoke(coords.boundsInWindow())
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val leadingKind = when {
                isEditing || isHomePage -> LeadingIconKind.Search
                textMode -> LeadingIconKind.Reader
                isLoading -> LeadingIconKind.Loading
                sslState == SslDisplayState.Secure -> LeadingIconKind.Secure
                sslState == SslDisplayState.Insecure -> LeadingIconKind.Insecure
                else -> LeadingIconKind.None
            }

            OmniboxLeadingIcon(
                kind = leadingKind,
                onSearchClick = if (isEditing) onSearchEngineClick else null,
                tint = iconMuted,
            )

            Spacer(modifier = Modifier.width(OmniboxIconTextGap))

            if (isEditing) {
                val focusRequester = remember { FocusRequester() }
                var fieldValue by remember {
                    mutableStateOf(
                        TextFieldValue(
                            text = editText,
                            selection = TextRange(0, editText.length),
                        ),
                    )
                }
                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                    // Some IME stacks collapse the caret after focus; keep the URL fully selected.
                    fieldValue = fieldValue.copy(
                        selection = TextRange(0, fieldValue.text.length),
                    )
                }
                LaunchedEffect(editText) {
                    if (editText != fieldValue.text) {
                        fieldValue = TextFieldValue(
                            text = editText,
                            selection = TextRange(editText.length),
                        )
                    }
                }
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { next ->
                        fieldValue = next
                        if (next.text != editText) onEditTextChange(next.text)
                    },
                    singleLine = true,
                    textStyle = EeTypography.bodyMedium.copy(
                        color = if (contentColor.isSpecified()) titleColor else EeColor.TextPrimary,
                    ),
                    cursorBrush = SolidColor(EeColor.Accent),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { onSubmit(fieldValue.text) }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .padding(vertical = EeSpacing.Xs),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (fieldValue.text.isEmpty()) {
                                Text(
                                    text = str.searchOrUrlHint,
                                    style = EeTypography.bodyMedium.copy(color = iconMuted),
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
                        tint = iconMuted,
                        iconSize = OmniboxLeadingIconSize,
                        hitSize = 32.dp,
                    )
                }
                Text(
                    text = str.go,
                    style = EeTypography.labelLarge.copy(
                        color = if (contentColor.isSpecified()) titleColor else EeColor.TextPrimary,
                    ),
                    modifier = Modifier
                        .clickable { onSubmit(editText) }
                        .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
                )
            } else {
                val display = when {
                    isHomePage -> str.searchOrUrlHint
                    title.isNotBlank() -> title
                    else -> url
                }
                Text(
                    text = display,
                    style = EeTypography.bodyMedium.copy(
                        fontSize = 15.sp,
                        color = if (isHomePage || display.isBlank()) {
                            iconMuted
                        } else {
                            titleColor
                        },
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onStartEdit)
                        .padding(vertical = EeSpacing.Xs),
                )
                if (!isHomePage) {
                    if (isLoading) {
                        BrowserIconButton(
                            imageVector = EeIcons.Close,
                            contentDescription = str.stopLoading,
                            onClick = onStopLoading,
                            tint = iconMuted,
                            iconSize = OmniboxLeadingIconSize,
                            hitSize = 32.dp,
                        )
                    } else {
                        BrowserIconButton(
                            imageVector = EeIcons.Refresh,
                            contentDescription = str.reload,
                            onClick = onReload,
                            tint = iconMuted,
                            iconSize = OmniboxLeadingIconSize,
                            hitSize = 32.dp,
                        )
                    }
                } else if (onScanClick != null) {
                    BrowserIconButton(
                        imageVector = EeIcons.QrScan,
                        contentDescription = str.scanCode,
                        onClick = onScanClick,
                        tint = EeColor.TextMuted,
                        iconSize = OmniboxLeadingIconSize,
                        hitSize = 32.dp,
                    )
                } else {
                    Spacer(modifier = Modifier.width(32.dp))
                }
            }
        }

        if (isLoading && !isEditing && !isHomePage) {
            LinearProgressIndicator(
                progress = { loadingProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(EeSpacing.Hairline),
                color = EeColor.Accent,
                trackColor = if (containerColor.isSpecified()) {
                    iconMuted.copy(alpha = 0.22f)
                } else {
                    EeColor.SurfaceContainer
                },
            )
        }
    }
}

private fun Color.isSpecified(): Boolean = this != Color.Unspecified

@Composable
private fun OmniboxLeadingIcon(
    kind: LeadingIconKind,
    onSearchClick: (() -> Unit)?,
    tint: Color,
) {
    Box(
        modifier = Modifier.size(OmniboxLeadingIconSize),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = kind,
            transitionSpec = {
                (fadeIn() + scaleIn(initialScale = 0.82f)) togetherWith
                    (fadeOut() + scaleOut(targetScale = 0.82f))
            },
            label = "omniboxLeading",
        ) { current ->
            when (current) {
                LeadingIconKind.Search -> {
                    val iconMod = if (onSearchClick != null) {
                        Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onSearchClick,
                        )
                    } else {
                        Modifier
                    }
                    BrowserIcon(
                        imageVector = EeIcons.Search,
                        contentDescription = if (onSearchClick != null) "切换搜索引擎" else null,
                        tint = tint,
                        size = OmniboxLeadingIconSize,
                        modifier = iconMod,
                    )
                }
                LeadingIconKind.Secure -> BrowserIcon(
                    imageVector = EeIcons.Lock,
                    contentDescription = "安全连接",
                    tint = tint,
                    size = OmniboxLeadingIconSize,
                )
                LeadingIconKind.Insecure -> BrowserIcon(
                    imageVector = EeIcons.Public,
                    contentDescription = "不安全连接",
                    tint = tint,
                    size = OmniboxLeadingIconSize,
                )
                LeadingIconKind.Loading -> BrowserIcon(
                    imageVector = EeIcons.Public,
                    contentDescription = "加载中",
                    tint = tint.copy(alpha = 0.55f),
                    size = OmniboxLeadingIconSize,
                )
                LeadingIconKind.Reader -> BrowserIcon(
                    imageVector = EeIcons.Reader,
                    contentDescription = "阅读模式",
                    tint = tint,
                    size = OmniboxLeadingIconSize,
                )
                LeadingIconKind.None -> Spacer(modifier = Modifier.size(OmniboxLeadingIconSize))
            }
        }
    }
}
