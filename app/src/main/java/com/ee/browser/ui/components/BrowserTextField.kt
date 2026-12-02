package com.ee.browser.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

@Composable
fun BrowserTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EeSpacing.Xs),
    ) {
        Text(text = label, style = EeTypography.labelMedium.copy(color = EeColor.TextMuted))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
            cursorBrush = SolidColor(EeColor.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .border(EeSpacing.Hairline, EeColor.Hairline, EeShape.Default)
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Sm),
        )
    }
}
