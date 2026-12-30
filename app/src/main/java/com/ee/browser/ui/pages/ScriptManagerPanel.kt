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
import com.ee.browser.feature.userscript.UserScript
import com.ee.browser.ui.components.BrowserConfirmDialog
import com.ee.browser.ui.components.BrowserIconButton
import com.ee.browser.ui.components.BrowserSwitch
import com.ee.browser.ui.components.BrowserTextField
import com.ee.browser.ui.components.EmptyState
import com.ee.browser.ui.components.ScriptHintBar
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun ScriptManagerPanel(
    scripts: List<UserScript>,
    onImport: () -> Unit,
    onSave: (UserScript) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    newDraft: () -> UserScript,
) {
    val str = LocalEeStrings.current
    var editing by remember { mutableStateOf<UserScript?>(null) }
    var deleting by remember { mutableStateOf<UserScript?>(null) }

    BackHandler(enabled = editing != null) {
        editing = null
    }

    val current = editing
    if (current != null) {
        ScriptEditor(
            draft = current,
            onChange = { editing = it },
            onBack = { editing = null },
            onSave = {
                onSave(current)
                editing = null
            },
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (scripts.isEmpty()) {
            EmptyState(
                title = str.scriptEmpty,
                subtitle = str.scriptEmptyHint,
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
                items(scripts, key = { it.id }) { script ->
                    ScriptRow(
                        script = script,
                        onToggle = { onToggle(script.id, it) },
                        onEdit = { editing = script },
                        onDelete = { deleting = script },
                    )
                    HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
                }
            }
        }
        ScriptHintBar(
            onImport = onImport,
            onNew = { editing = newDraft() },
        )
    }

    deleting?.let { target ->
        BrowserConfirmDialog(
            title = str.scriptDeleteTitle,
            onConfirm = {
                onDelete(target.id)
                deleting = null
            },
            onDismiss = { deleting = null },
            confirmText = str.delete,
            confirmDestructive = true,
        ) {
            Text(
                text = target.name,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
            )
        }
    }
}

@Composable
private fun ScriptRow(
    script: UserScript,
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
                text = script.name,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = script.match.ifBlank { "*" },
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BrowserSwitch(checked = script.enabled, onCheckedChange = onToggle)
        BrowserIconButton(
            imageVector = EeIcons.Delete,
            contentDescription = str.delete,
            onClick = onDelete,
            tint = EeColor.TextMuted,
        )
    }
}

@Composable
private fun ScriptEditor(
    draft: UserScript,
    onChange: (UserScript) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
) {
    val str = LocalEeStrings.current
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
                text = if (draft.name.isBlank() && draft.source.isBlank()) str.scriptNew else str.scriptEdit,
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
                    .clickable(onClick = onSave)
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
                label = str.scriptName,
                value = draft.name,
                onValueChange = { onChange(draft.copy(name = it)) },
            )
            BrowserTextField(
                label = str.scriptMatch,
                value = draft.match,
                onValueChange = { onChange(draft.copy(match = it)) },
            )
            Text(
                text = str.scriptMatchHint,
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            )
            BrowserTextField(
                label = str.scriptSource,
                value = draft.source,
                onValueChange = { onChange(draft.copy(source = it)) },
                singleLine = false,
                modifier = Modifier.heightIn(min = 220.dp),
            )
        }
    }
}
