package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun ExternalAppSheet(
    visible: Boolean,
    appLabel: String,
    urlPreview: String,
    onAllow: (remember: Boolean) -> Unit,
    onDeny: (remember: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val str = LocalEeStrings.current
    var rememberChecked by remember(urlPreview) { mutableStateOf(false) }

    BottomDrawerScaffold(
        visible = visible,
        onDismissRequest = onDismiss,
        animated = true,
        topRadius = 20.dp,
        panelModifier = Modifier
            .padding(horizontal = 20.dp)
            .padding(top = EeSpacing.Sm, bottom = EeSpacing.Lg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = EeSpacing.Md),
            contentAlignment = Alignment.Center,
        ) {
            Spacer(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .background(EeColor.HairlineStrong, RoundedCornerShape(2.dp)),
            )
        }

        Text(
            text = str.openExternalAppTitle,
            style = EeTypography.titleMedium.copy(color = EeColor.TextPrimary),
        )
        Spacer(modifier = Modifier.height(EeSpacing.Xs))
        Text(
            text = str.openExternalAppMessage(appLabel),
            style = EeTypography.bodySmall.copy(color = EeColor.OnSurfaceVariant),
        )
        if (urlPreview.isNotBlank()) {
            Spacer(modifier = Modifier.height(EeSpacing.Xs))
            Text(
                text = urlPreview.take(160),
                style = EeTypography.labelSmall.copy(color = EeColor.TextMuted),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(EeSpacing.Md))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable { rememberChecked = !rememberChecked }
                .padding(vertical = EeSpacing.Xs),
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .border(
                        EeSpacing.Hairline,
                        if (rememberChecked) EeColor.Primary else EeColor.HairlineStrong,
                        EeShape.Micro,
                    )
                    .background(
                        if (rememberChecked) EeColor.Primary else Color.Transparent,
                        EeShape.Micro,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (rememberChecked) {
                    Text(
                        text = "✓",
                        style = EeTypography.labelSmall.copy(color = EeColor.OnPrimary),
                    )
                }
            }
            Spacer(modifier = Modifier.width(EeSpacing.Sm))
            Text(
                text = str.rememberChoice,
                style = EeTypography.bodySmall.copy(color = EeColor.OnSurfaceVariant),
            )
        }

        Spacer(modifier = Modifier.height(EeSpacing.Md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .border(EeSpacing.Hairline, EeColor.HairlineStrong, EeShape.Default)
                    .clickable { onDeny(rememberChecked) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = str.cancel,
                    style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .border(EeSpacing.Hairline, EeColor.HairlineStrong, EeShape.Default)
                    .background(EeColor.SurfaceContainerHigh, EeShape.Default)
                    .clickable { onAllow(rememberChecked) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = str.allowOpen,
                    style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                )
            }
        }
    }
}
