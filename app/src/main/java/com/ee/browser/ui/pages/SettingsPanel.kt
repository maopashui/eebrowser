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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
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
import com.ee.browser.ui.components.BrowserIcon
import com.ee.browser.ui.components.BrowserIconButton
import com.ee.browser.ui.components.BrowserSwitch
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography

private enum class SettingsPage {
    Root,
    UserAgent,
    NightMode,
    AdBlock,
    Privacy,
}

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
    var page by remember { mutableStateOf(SettingsPage.Root) }

    when (page) {
        SettingsPage.Root -> SettingsRootList(
            settings = settings,
            adRuleCount = adRuleCount,
            onBack = onBack,
            onOpen = { page = it },
        )
        SettingsPage.UserAgent -> SettingsUaDetail(
            settings = settings,
            onBack = { page = SettingsPage.Root },
            onUaMode = onUaMode,
            onCustomUa = onCustomUa,
        )
        SettingsPage.NightMode -> SettingsNightDetail(
            settings = settings,
            onBack = { page = SettingsPage.Root },
            onUiNight = onUiNight,
            onPageNight = onPageNight,
        )
        SettingsPage.AdBlock -> SettingsAdBlockDetail(
            settings = settings,
            adRuleCount = adRuleCount,
            onBack = { page = SettingsPage.Root },
            onAdBlock = onAdBlock,
            onReloadAdRules = onReloadAdRules,
        )
        SettingsPage.Privacy -> SettingsPrivacyDetail(
            multiProfileSupported = multiProfileSupported,
            onBack = { page = SettingsPage.Root },
        )
    }
}

@Composable
private fun SettingsRootList(
    settings: BrowserSettings,
    adRuleCount: Int,
    onBack: () -> Unit,
    onOpen: (SettingsPage) -> Unit,
) {
    SettingsScaffold(title = "设置", onBack = onBack) {
        SettingsNavRow(
            title = "用户代理",
            summary = when (settings.uaMode) {
                UaMode.Default -> "默认"
                UaMode.Desktop -> "桌面（新建默认）"
                UaMode.Custom -> "自定义"
            },
            onClick = { onOpen(SettingsPage.UserAgent) },
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        SettingsNavRow(
            title = "夜间模式",
            summary = nightSummary(settings.uiNightMode, settings.pageNightMode),
            onClick = { onOpen(SettingsPage.NightMode) },
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        SettingsNavRow(
            title = "广告过滤",
            summary = if (settings.adBlockEnabled) "已开启 · ${adRuleCount}条" else "已关闭",
            onClick = { onOpen(SettingsPage.AdBlock) },
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        SettingsNavRow(
            title = "隐私",
            summary = "无痕隔离说明",
            onClick = { onOpen(SettingsPage.Privacy) },
        )
    }
}

@Composable
private fun SettingsUaDetail(
    settings: BrowserSettings,
    onBack: () -> Unit,
    onUaMode: (UaMode) -> Unit,
    onCustomUa: (String) -> Unit,
) {
    var customDraft by remember(settings.customUa) { mutableStateOf(settings.customUa) }

    SettingsScaffold(title = "用户代理", onBack = onBack) {
        Text(
            text = "菜单中的桌面/手机切换只作用于当前标签；此处为新标签默认与自定义 UA。",
            style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            modifier = Modifier.padding(
                horizontal = EeSpacing.Lg,
                vertical = EeSpacing.Md,
            ),
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        UaMode.entries.forEachIndexed { index, mode ->
            SettingRadioRow(
                title = when (mode) {
                    UaMode.Desktop -> "桌面（新建标签默认）"
                    else -> mode.label
                },
                selected = settings.uaMode == mode,
                onClick = { onUaMode(mode) },
            )
            if (index != UaMode.entries.lastIndex || settings.uaMode == UaMode.Custom) {
                HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            }
        }
        if (settings.uaMode == UaMode.Custom) {
            Column(
                modifier = Modifier.padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
            ) {
                Text(
                    text = "自定义 UA",
                    style = EeTypography.labelMedium.copy(color = EeColor.TextMuted),
                )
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
                    style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                    modifier = Modifier
                        .clickable {
                            onCustomUa(customDraft.trim())
                            onUaMode(UaMode.Custom)
                        }
                        .padding(vertical = EeSpacing.Xs),
                )
            }
        }
    }
}

@Composable
private fun SettingsNightDetail(
    settings: BrowserSettings,
    onBack: () -> Unit,
    onUiNight: (Boolean) -> Unit,
    onPageNight: (Boolean) -> Unit,
) {
    SettingsScaffold(title = "夜间模式", onBack = onBack) {
        SettingSwitchRow(
            title = "浏览器界面夜间",
            subtitle = "仅改变浏览器 UI，不影响网页",
            checked = settings.uiNightMode,
            onCheckedChange = onUiNight,
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        SettingSwitchRow(
            title = "网页夜间适配",
            subtitle = "注入暗色样式，非全局反色",
            checked = settings.pageNightMode,
            onCheckedChange = onPageNight,
        )
    }
}

@Composable
private fun SettingsAdBlockDetail(
    settings: BrowserSettings,
    adRuleCount: Int,
    onBack: () -> Unit,
    onAdBlock: (Boolean) -> Unit,
    onReloadAdRules: () -> Unit,
) {
    SettingsScaffold(title = "广告过滤", onBack = onBack) {
        SettingSwitchRow(
            title = "启用广告过滤",
            subtitle = "域名/路径规则拦截，不能保证全部广告",
            checked = settings.adBlockEnabled,
            onCheckedChange = onAdBlock,
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onReloadAdRules)
                .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "重新加载内置规则", style = EeTypography.bodyMedium)
                Text(
                    text = "当前约 $adRuleCount 条",
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                )
            }
        }
    }
}

@Composable
private fun SettingsPrivacyDetail(
    multiProfileSupported: Boolean,
    onBack: () -> Unit,
) {
    SettingsScaffold(title = "隐私", onBack = onBack) {
        Text(
            text = PrivacySessionManager.noteIsolationLimits() +
                if (multiProfileSupported) {
                    "\n\n当前设备：已支持 WebView 多 Profile。"
                } else {
                    "\n\n当前设备：未检测到多 Profile，使用降级清理策略。"
                },
            style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            modifier = Modifier.padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        )
    }
}

@Composable
private fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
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
                text = title,
                style = EeTypography.titleMedium,
                modifier = Modifier.padding(horizontal = EeSpacing.Sm),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = EeTypography.bodyMedium)
            Text(
                text = summary,
                style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BrowserIcon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = EeColor.TextMuted,
            size = EeSpacing.IconButton,
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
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
            .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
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

private fun nightSummary(uiNight: Boolean, pageNight: Boolean): String = when {
    uiNight && pageNight -> "界面+网页"
    uiNight -> "仅界面"
    pageNight -> "仅网页"
    else -> "关闭"
}
