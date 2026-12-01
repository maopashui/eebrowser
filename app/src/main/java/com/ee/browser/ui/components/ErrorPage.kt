package com.ee.browser.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

@Composable
fun ErrorPage(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EeColor.SurfaceContainerLowest)
            .padding(EeSpacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "无法打开页面",
            style = EeTypography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = EeSpacing.Sm, bottom = EeSpacing.Lg),
        )
        Text(
            text = "重试",
            style = EeTypography.labelLarge.copy(color = EeColor.OnPrimary),
            modifier = Modifier
                .border(EeSpacing.Hairline, EeColor.Primary, EeShape.Default)
                .background(EeColor.Primary, EeShape.Default)
                .clickable(onClick = onRetry)
                .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Sm),
        )
    }
}
