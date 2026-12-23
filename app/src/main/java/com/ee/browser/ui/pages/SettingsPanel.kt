package com.ee.browser.ui.pages

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ee.browser.BuildConfig
import com.ee.browser.data.preferences.BrowserSettings
import com.ee.browser.feature.ua.UaMode
import com.ee.browser.ui.components.BrowserCheckRow
import com.ee.browser.ui.components.BrowserDialog
import com.ee.browser.ui.components.BrowserNavRow
import com.ee.browser.ui.components.BrowserPanelScaffold
import com.ee.browser.ui.components.BrowserRadioRow
import com.ee.browser.ui.components.BrowserSwitchRow
import com.ee.browser.ui.components.BrowserTextField
import com.ee.browser.ui.theme.AppLanguage
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

private enum class SettingsPage {
    Root,
    Language,
    UserAgent,
    AdBlock,
    Privacy,
    About,
}

@Composable
fun SettingsPanel(
    settings: BrowserSettings,
    adRuleCount: Int,
    isDefaultBrowser: Boolean,
    cacheSizeLabel: String,
    onBack: () -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onUaMode: (UaMode) -> Unit,
    onCustomUa: (String) -> Unit,
    onAdBlock: (Boolean) -> Unit,
    onAdBlockAutoUpdate: (Boolean) -> Unit,
    onReloadAdRules: () -> Unit,
    onClearCache: () -> Unit,
    onRefreshCacheSize: () -> Unit,
    onClearOnExitHistory: (Boolean) -> Unit,
    onClearOnExitTabs: (Boolean) -> Unit,
    onClearOnExitCache: (Boolean) -> Unit,
    onClearOnExitPasswords: (Boolean) -> Unit,
    onClearOnExitCookies: (Boolean) -> Unit,
    onSetDefaultBrowser: () -> Unit,
) {
    var page by remember { mutableStateOf(SettingsPage.Root) }

    BackHandler(enabled = page != SettingsPage.Root) {
        page = SettingsPage.Root
    }

    when (page) {
        SettingsPage.Root -> SettingsRootList(
            settings = settings,
            adRuleCount = adRuleCount,
            isDefaultBrowser = isDefaultBrowser,
            cacheSizeLabel = cacheSizeLabel,
            onBack = onBack,
            onOpen = { page = it },
            onSetDefaultBrowser = onSetDefaultBrowser,
        )
        SettingsPage.Language -> SettingsLanguageDetail(
            current = settings.language,
            onBack = { page = SettingsPage.Root },
            onSelect = onLanguage,
        )
        SettingsPage.UserAgent -> SettingsUaDetail(
            settings = settings,
            onBack = { page = SettingsPage.Root },
            onUaMode = onUaMode,
            onCustomUa = onCustomUa,
        )
        SettingsPage.AdBlock -> SettingsAdBlockDetail(
            settings = settings,
            adRuleCount = adRuleCount,
            onBack = { page = SettingsPage.Root },
            onAdBlock = onAdBlock,
            onAdBlockAutoUpdate = onAdBlockAutoUpdate,
            onReloadAdRules = onReloadAdRules,
        )
        SettingsPage.Privacy -> SettingsPrivacyDetail(
            settings = settings,
            cacheSizeLabel = cacheSizeLabel,
            onBack = { page = SettingsPage.Root },
            onClearCache = onClearCache,
            onRefreshCacheSize = onRefreshCacheSize,
            onClearOnExitHistory = onClearOnExitHistory,
            onClearOnExitTabs = onClearOnExitTabs,
            onClearOnExitCache = onClearOnExitCache,
            onClearOnExitPasswords = onClearOnExitPasswords,
            onClearOnExitCookies = onClearOnExitCookies,
        )
        SettingsPage.About -> SettingsAboutDetail(
            onBack = { page = SettingsPage.Root },
        )
    }
}

@Composable
private fun SettingsRootList(
    settings: BrowserSettings,
    adRuleCount: Int,
    isDefaultBrowser: Boolean,
    cacheSizeLabel: String,
    onBack: () -> Unit,
    onOpen: (SettingsPage) -> Unit,
    onSetDefaultBrowser: () -> Unit,
) {
    val str = LocalEeStrings.current
    BrowserPanelScaffold(title = str.settings, onBack = onBack, scrollable = true) {
        BrowserNavRow(
            title = str.languageTitle,
            summary = settings.language.nativeLabel,
            onClick = { onOpen(SettingsPage.Language) },
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        BrowserNavRow(
            title = str.userAgentTitle,
            summary = when (settings.uaMode) {
                UaMode.Default -> str.uaDefault
                UaMode.Desktop -> str.uaDesktopNewTab
                UaMode.Custom -> str.uaCustom
            },
            onClick = { onOpen(SettingsPage.UserAgent) },
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        BrowserNavRow(
            title = str.adBlockTitle,
            summary = if (settings.adBlockEnabled) {
                "${str.adBlockEnabled} · $adRuleCount"
            } else {
                str.adBlockDisabled
            },
            onClick = { onOpen(SettingsPage.AdBlock) },
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        BrowserNavRow(
            title = str.privacyTitle,
            summary = str.clearCacheSize(cacheSizeLabel),
            onClick = { onOpen(SettingsPage.Privacy) },
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        BrowserNavRow(
            title = str.defaultBrowserTitle,
            summary = if (isDefaultBrowser) str.defaultBrowserAlready else str.defaultBrowserSummary,
            onClick = onSetDefaultBrowser,
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        BrowserNavRow(
            title = str.aboutTitle,
            summary = "v${BuildConfig.VERSION_NAME}",
            onClick = { onOpen(SettingsPage.About) },
        )
    }
}

@Composable
private fun SettingsLanguageDetail(
    current: AppLanguage,
    onBack: () -> Unit,
    onSelect: (AppLanguage) -> Unit,
) {
    val str = LocalEeStrings.current
    BrowserPanelScaffold(title = str.languageTitle, onBack = onBack, scrollable = true) {
        AppLanguage.entries.forEachIndexed { index, lang ->
            BrowserRadioRow(
                title = lang.nativeLabel,
                selected = current == lang,
                onClick = { onSelect(lang) },
            )
            if (index != AppLanguage.entries.lastIndex) {
                HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
            }
        }
    }
}

@Composable
private fun SettingsUaDetail(
    settings: BrowserSettings,
    onBack: () -> Unit,
    onUaMode: (UaMode) -> Unit,
    onCustomUa: (String) -> Unit,
) {
    val str = LocalEeStrings.current
    var customDraft by remember(settings.customUa) { mutableStateOf(settings.customUa) }

    BrowserPanelScaffold(title = str.userAgentTitle, onBack = onBack, scrollable = true) {
        Text(
            text = str.uaHint,
            style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            modifier = Modifier.padding(
                horizontal = EeSpacing.Lg,
                vertical = EeSpacing.Md,
            ),
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        UaMode.entries.forEachIndexed { index, mode ->
            BrowserRadioRow(
                title = when (mode) {
                    UaMode.Default -> str.uaDefault
                    UaMode.Desktop -> str.uaDesktopNewTab
                    UaMode.Custom -> str.uaCustom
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
            ) {
                BrowserTextField(
                    label = str.uaCustom,
                    value = customDraft,
                    onValueChange = { customDraft = it },
                    singleLine = false,
                )
                Text(
                    text = str.saveCustomUa,
                    style = EeTypography.labelLarge.copy(color = EeColor.TextPrimary),
                    modifier = Modifier
                        .clickable {
                            onCustomUa(customDraft.trim())
                            onUaMode(UaMode.Custom)
                        }
                        .padding(vertical = EeSpacing.Sm),
                )
            }
        }
    }
}

@Composable
private fun SettingsAdBlockDetail(
    settings: BrowserSettings,
    adRuleCount: Int,
    onBack: () -> Unit,
    onAdBlock: (Boolean) -> Unit,
    onAdBlockAutoUpdate: (Boolean) -> Unit,
    onReloadAdRules: () -> Unit,
) {
    val str = LocalEeStrings.current
    BrowserPanelScaffold(title = str.adBlockTitle, onBack = onBack, scrollable = true) {
        BrowserSwitchRow(
            title = str.adBlockTitle,
            subtitle = str.adBlockSubtitle,
            checked = settings.adBlockEnabled,
            onCheckedChange = onAdBlock,
        )
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        BrowserSwitchRow(
            title = str.adBlockAutoUpdate,
            subtitle = str.adBlockAutoUpdateHint,
            checked = settings.adBlockAutoUpdate,
            onCheckedChange = onAdBlockAutoUpdate,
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
                Text(
                    text = str.reloadAdRules,
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                )
                Text(
                    text = str.adRulesCount(adRuleCount),
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                )
            }
        }
    }
}

@Composable
private fun SettingsPrivacyDetail(
    settings: BrowserSettings,
    cacheSizeLabel: String,
    onBack: () -> Unit,
    onClearCache: () -> Unit,
    onRefreshCacheSize: () -> Unit,
    onClearOnExitHistory: (Boolean) -> Unit,
    onClearOnExitTabs: (Boolean) -> Unit,
    onClearOnExitCache: (Boolean) -> Unit,
    onClearOnExitPasswords: (Boolean) -> Unit,
    onClearOnExitCookies: (Boolean) -> Unit,
) {
    val str = LocalEeStrings.current
    var confirmClearCache by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshCacheSize()
    }

    BrowserPanelScaffold(title = str.privacyTitle, onBack = onBack, scrollable = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { confirmClearCache = true }
                .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = str.clearCacheTitle,
                    style = EeTypography.bodyMedium.copy(color = EeColor.TextPrimary),
                )
                Text(
                    text = str.clearCacheSize(cacheSizeLabel),
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                    modifier = Modifier.padding(top = EeSpacing.Xs),
                )
                Text(
                    text = str.clearCacheMessage,
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                    modifier = Modifier.padding(top = EeSpacing.Xs),
                )
            }
        }
        HorizontalDivider(thickness = EeSpacing.Hairline, color = EeColor.Hairline)
        Text(
            text = str.clearOnExitTitle,
            style = EeTypography.labelLarge.copy(color = EeColor.TextMuted),
            modifier = Modifier.padding(
                horizontal = EeSpacing.Lg,
                vertical = EeSpacing.Md,
            ),
        )
        Text(
            text = str.clearOnExitSubtitle,
            style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
            modifier = Modifier.padding(horizontal = EeSpacing.Lg),
        )
        BrowserCheckRow(
            title = str.clearOnExitHistory,
            checked = settings.clearOnExitHistory,
            onCheckedChange = onClearOnExitHistory,
        )
        BrowserCheckRow(
            title = str.clearOnExitTabs,
            checked = settings.clearOnExitTabs,
            onCheckedChange = onClearOnExitTabs,
        )
        BrowserCheckRow(
            title = str.clearOnExitCache,
            checked = settings.clearOnExitCache,
            onCheckedChange = onClearOnExitCache,
        )
        BrowserCheckRow(
            title = str.clearOnExitPasswords,
            checked = settings.clearOnExitPasswords,
            onCheckedChange = onClearOnExitPasswords,
        )
        BrowserCheckRow(
            title = str.clearOnExitCookies,
            checked = settings.clearOnExitCookies,
            onCheckedChange = onClearOnExitCookies,
        )
    }

    if (confirmClearCache) {
        BrowserDialog(
            title = str.clearCacheTitle,
            message = str.clearCacheConfirmMessage(cacheSizeLabel),
            confirmText = str.clear,
            confirmDestructive = true,
            onConfirm = {
                confirmClearCache = false
                onClearCache()
            },
            onDismiss = { confirmClearCache = false },
        )
    }
}

@Composable
private fun SettingsAboutDetail(
    onBack: () -> Unit,
) {
    val str = LocalEeStrings.current
    BrowserPanelScaffold(title = str.aboutTitle, onBack = onBack, scrollable = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EeSpacing.Lg, vertical = EeSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EE Browser",
                    style = EeTypography.bodyLarge.copy(color = EeColor.TextPrimary),
                )
                Text(
                    text = "${str.versionLabel} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = EeTypography.bodySmall.copy(color = EeColor.TextMuted),
                    modifier = Modifier.padding(top = EeSpacing.Xs),
                )
            }
        }
    }
}
