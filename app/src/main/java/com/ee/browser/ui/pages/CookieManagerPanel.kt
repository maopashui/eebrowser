package com.ee.browser.ui.pages

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.feature.cookie.ImportedCookieGroup
import com.ee.browser.feature.cookie.ImportedCookieParser
import com.ee.browser.ui.components.BrowserConfirmDialog
import com.ee.browser.ui.components.BrowserIconButton
import com.ee.browser.ui.components.BrowserSwitch
import com.ee.browser.ui.components.BrowserTextField
import com.ee.browser.ui.components.CookieHintBar
import com.ee.browser.ui.components.EmptyState
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun CookieManagerPanel(
    groups: List<ImportedCookieGroup>,
    onImport: () -> Unit,
    onSave: (ImportedCookieGroup) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    newDraft: () -> ImportedCookieGroup,
) {
    val str = LocalEeStrings.current
    var editing by remember { mutableStateOf<ImportedCookieGroup?>(null) }
    var deleting by remember { mutableStateOf<ImportedCookieGroup?>(null) }

    BackHandler(enabled = editing != null) {
        editing = null
    }

    val current = editing
    if (current != null) {
        CookieEditor(
            draft = current,
            onChange = { editing = it },
            onBack = { editing = null },
            onSave = { saved ->
                onSave(saved)
                editing = null
            },
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (groups.isEmpty()) {
            EmptyState(
                title = str.cookieEmpty,
                subtitle = str.cookieEmptyHint,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                items(groups, key = { it.id }) { group ->
                    CookieRow(
                        group = group,
                        onToggle = { onToggle(group.id, it) },
                        onEdit = { editing = group },
                        onDelete = { deleting = group },
                    )
                    HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
                }
            }
        }
        CookieHintBar(
            onImport = onImport,
            onNew = { editing = newDraft() },
        )
    }

    deleting?.let { target ->
        BrowserConfirmDialog(
            title = str.cookieDeleteTitle,
            onConfirm = {
                onDelete(target.id)
                deleting = null
            },
            onDismiss = { deleting = null },
            confirmText = str.delete,
            confirmDestructive = true,
        ) {
            Text(
                text = target.host,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
            )
        }
    }
}

@Composable
private fun CookieRow(
    group: ImportedCookieGroup,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val str = LocalEeStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.host,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = str.cookieCount(group.cookies.size),
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BrowserSwitch(checked = group.enabled, onCheckedChange = onToggle)
        BrowserIconButton(
            imageVector = EeIcons.Delete,
            contentDescription = str.delete,
            onClick = onDelete,
            tint = EeColor.TextMuted,
        )
    }
}

@Composable
private fun CookieEditor(
    draft: ImportedCookieGroup,
    onChange: (ImportedCookieGroup) -> Unit,
    onBack: () -> Unit,
    onSave: (ImportedCookieGroup) -> Unit,
) {
    val str = LocalEeStrings.current
    var host by remember(draft.id) { mutableStateOf(draft.host) }
    var cookieText by remember(draft.id) { mutableStateOf(draft.cookieHeader()) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrowserIconButton(
                imageVector = EeIcons.ArrowBack,
                contentDescription = str.back,
                onClick = onBack,
            )
            Text(
                text = if (draft.host.isBlank() && draft.cookies.isEmpty()) str.cookieNew else str.cookieEdit,
                style = EeTypography.titleMedium.copy(color = EeColor.TextPrimary),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = EeSpacing.Sm),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = str.save,
                style = EeTypography.labelLarge.copy(color = EeColor.Accent),
                modifier = Modifier
                    .clickable {
                        val parsedHost = ImportedCookieParser.hostFromUrlOrHost(host)
                        if (parsedHost.isBlank()) return@clickable
                        val cookies = ImportedCookieParser.parse(cookieText, parsedHost)
                        onSave(
                            draft.copy(
                                host = parsedHost,
                                cookies = cookies,
                            ),
                        )
                    }
                    .padding(horizontal = EeSpacing.Md, vertical = EeSpacing.Xs),
            )
        }
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(EeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(EeSpacing.Md),
        ) {
            BrowserTextField(
                label = str.cookieHost,
                value = host,
                onValueChange = {
                    host = it
                    onChange(draft.copy(host = it))
                },
            )
            Text(
                text = str.cookieHostHint,
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            )
            BrowserTextField(
                label = str.cookieValue,
                value = cookieText,
                onValueChange = {
                    cookieText = it
                    onChange(draft.copy(cookies = ImportedCookieParser.parse(it, host)))
                },
                singleLine = false,
                modifier = Modifier.heightIn(min = 220.dp),
            )
            Text(
                text = str.cookieValueHint,
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            )
        }
    }
}
