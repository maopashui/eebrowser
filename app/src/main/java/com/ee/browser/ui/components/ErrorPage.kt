package com.ee.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

@Composable
fun ErrorPage(
    message: String,
    onRetry: () -> Unit,
    url: String = "",
    onGoHome: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val str = LocalEeStrings.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EeColor.SurfaceContainerLowest)
            .padding(EeSpacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BrowserIcon(
            imageVector = EeIcons.Info,
            contentDescription = null,
            tint = EeColor.TextMuted,
            size = 32.dp,
        )
        Spacer(modifier = Modifier.height(EeSpacing.Md))
        Text(
            text = str.pageLoadFailedTitle,
            style = EeTypography.titleMedium.copy(color = EeColor.TextPrimary),
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = EeSpacing.Sm),
        )
        if (url.isNotBlank()) {
            Text(
                text = url,
                style = EeTypography.labelSmall.copy(color = EeColor.TextMuted),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = EeSpacing.Xs),
            )
        }
        Spacer(modifier = Modifier.height(EeSpacing.Lg))
        Row(
            horizontalArrangement = Arrangement.spacedBy(EeSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onGoHome != null) {
                Text(
                    text = str.backToHome,
                    style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                    modifier = Modifier
                        .border(EeSpacing.Hairline, EeColor.HairlineStrong, EeShape.Default)
                        .clickable(onClick = onGoHome)
                        .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Sm),
                )
            }
            Text(
                text = str.retry,
                style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                modifier = Modifier
                    .border(EeSpacing.Hairline, EeColor.HairlineStrong, EeShape.Default)
                    .background(EeColor.SurfaceContainerHigh, EeShape.Default)
                    .clickable(onClick = onRetry)
                    .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Sm),
            )
        }
    }
}
