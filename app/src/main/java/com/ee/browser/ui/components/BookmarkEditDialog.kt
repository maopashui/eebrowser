package com.ee.browser.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun BookmarkEditDialog(
    dialogTitle: String,
    initialTitle: String,
    initialUrl: String,
    onSave: (title: String, url: String) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val str = LocalEeStrings.current
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }

    BrowserDialog(
        title = dialogTitle,
        onDismiss = onDismiss,
        actions = {
            if (onDelete != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrowserDialogAction(
                        text = str.delete,
                        onClick = onDelete,
                        destructive = true,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BrowserDialogAction(
                            text = str.cancel,
                            onClick = onDismiss,
                            muted = true,
                        )
                        BrowserDialogAction(
                            text = str.save,
                            onClick = { onSave(title.trim(), url.trim()) },
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrowserDialogAction(
                        text = str.cancel,
                        onClick = onDismiss,
                        muted = true,
                    )
                    BrowserDialogAction(
                        text = str.save,
                        onClick = { onSave(title.trim(), url.trim()) },
                    )
                }
            }
        },
    ) {
        BrowserTextField(label = str.nameLabel, value = title, onValueChange = { title = it })
        BrowserTextField(label = str.urlLabel, value = url, onValueChange = { url = it })
    }
}
