package com.ee.browser.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import com.ee.browser.data.preferences.BrowserSettings
import com.ee.browser.feature.privacy.PrivacySessionManager
import com.ee.browser.feature.ua.UaMode
import com.ee.browser.ui.components.BrowserIconButton
import com.ee.browser.ui.components.BrowserSwitch
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

@Composable
fun SettingsPanel(
    settings: BrowserSettings,
    adRuleCount: Int,
    multiProfileSupported: Boolean,
    onBack: () -> Unit,
    onUaMode: (UaMode) -> Unit,
    onCustomUa: (String) -> Unit,
    onUiNight: (Boolean) -> Unit,
    onPageNight: (Boolean) -> Unit,
    onAdBlock: (Boolean) -> Unit,
    onReloadAdRules: () -> Unit,
) {
    var customDraft by remember(settings.customUa) { mutableStateOf(settings.customUa) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EeColor.Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(EeSpacing.OmniboxHeight)
                .padding(horizontal = EeSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrowserIconButton(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "返回",
                onClick = onBack,
            )
            Text(
                text = "设置",
                style = EeTypography.titleMedium,
                modifier = Modifier.padding(horizontal = EeSpacing.Sm),
            )
        }
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(EeSpacing.Lg),
        ) {
            SectionTitle("用户代理 (UA)")
            Text(
                text = "菜单中的桌面/手机切换只作用于当前标签；此处为新标签默认与自定义 UA。",
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            )
            UaMode.entries.forEach { mode ->
                SettingRadioRow(
                    title = when (mode) {
                        UaMode.Desktop -> "桌面（新建标签默认）"
                        else -> mode.label
                    },
                    selected = settings.uaMode == mode,
                    onClick = { onUaMode(mode) },
                )
            }
            if (settings.uaMode == UaMode.Custom) {
                Text("自定义 UA", style = EeTypography.labelMedium.copy(color = EeColor.TextMuted))
                BasicTextField(
                    value = customDraft,
                    onValueChange = { customDraft = it },
                    textStyle = EeTypography.bodySmall.copy(color = EeColor.TextPrimary),
                    cursorBrush = SolidColor(EeColor.Accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(EeSpacing.Hairline, EeColor.Hairline, EeShape.Default)
                        .padding(EeSpacing.Sm),
                )
                Text(
                    text = "保存自定义 UA",
                    style = EeTypography.labelLarge,
                    modifier = Modifier
                        .clickable {
                            onCustomUa(customDraft.trim())
                            onUaMode(UaMode.Custom)
                        }
                        .padding(vertical = EeSpacing.Xs),
                )
            }

            SectionTitle("夜间模式")
            SettingSwitchRow(
                title = "浏览器界面夜间",
                subtitle = "仅改变浏览器 UI，不影响网页",
                checked = settings.uiNightMode,
                onCheckedChange = onUiNight,
            )
            SettingSwitchRow(
                title = "网页夜间适配",
                subtitle = "注入暗色样式，非全局反色",
                checked = settings.pageNightMode,
                onCheckedChange = onPageNight,
            )

            SectionTitle("广告过滤")
            SettingSwitchRow(
                title = "启用广告过滤",
                subtitle = "域名/路径规则拦截，不能保证全部广告",
                checked = settings.adBlockEnabled,
                onCheckedChange = onAdBlock,
            )
            Text(
                text = "当前规则约 $adRuleCount 条 · 点击重新加载内置规则",
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                modifier = Modifier
                    .clickable(onClick = onReloadAdRules)
                    .padding(vertical = EeSpacing.Xs),
            )

            SectionTitle("隐私")
            Text(
                text = PrivacySessionManager.noteIsolationLimits() +
                    if (multiProfileSupported) {
                        "\n当前设备：已支持 WebView 多 Profile。"
                    } else {
                        "\n当前设备：未检测到多 Profile，使用降级清理策略。"
                    },
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = EeTypography.titleSmall,
        modifier = Modifier.padding(top = EeSpacing.Sm),
    )
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = EeTypography.bodyMedium)
            Text(
                text = subtitle,
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BrowserSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingRadioRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = EeSpacing.Xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
    ) {
        Text(
            text = if (selected) "●" else "○",
            style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
        )
        Text(text = title, style = EeTypography.bodyMedium)
    }
}
