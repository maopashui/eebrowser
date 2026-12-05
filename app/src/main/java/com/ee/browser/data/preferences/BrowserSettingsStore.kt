package com.ee.browser.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ee.browser.feature.search.SearchEngine
import com.ee.browser.feature.ua.UaMode
import com.ee.browser.ui.theme.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.browserSettingsStore: DataStore<Preferences> by preferencesDataStore(
    name = "ee_browser_settings",
)

data class BrowserSettings(
    val uaMode: UaMode = UaMode.Default,
    val customUa: String = "",
    val uiNightMode: Boolean = false,
    val pageNightMode: Boolean = false,
    val adBlockEnabled: Boolean = true,
    val searchEngine: SearchEngine = SearchEngine.Bing,
    val language: AppLanguage = AppLanguage.Zh,
    val clearOnExitHistory: Boolean = false,
    val clearOnExitCache: Boolean = false,
    val clearOnExitPasswords: Boolean = false,
    val clearOnExitCookies: Boolean = false,
) {
    val hasClearOnExit: Boolean
        get() = clearOnExitHistory || clearOnExitCache || clearOnExitPasswords || clearOnExitCookies
}

class BrowserSettingsStore(
    private val context: Context,
) {
    private val uaModeKey = stringPreferencesKey("ua_mode")
    private val customUaKey = stringPreferencesKey("custom_ua")
    private val uiNightKey = booleanPreferencesKey("ui_night")
    private val pageNightKey = booleanPreferencesKey("page_night")
    private val adBlockKey = booleanPreferencesKey("adblock_enabled")
    private val searchEngineKey = stringPreferencesKey("search_engine_id")
    private val languageKey = stringPreferencesKey("app_language")
    private val clearOnExitHistoryKey = booleanPreferencesKey("clear_on_exit_history")
    private val clearOnExitCacheKey = booleanPreferencesKey("clear_on_exit_cache")
    private val clearOnExitPasswordsKey = booleanPreferencesKey("clear_on_exit_passwords")
    private val clearOnExitCookiesKey = booleanPreferencesKey("clear_on_exit_cookies")

    val settings: Flow<BrowserSettings> = context.browserSettingsStore.data.map { prefs ->
        BrowserSettings(
            uaMode = UaMode.fromId(prefs[uaModeKey]),
            customUa = prefs[customUaKey].orEmpty(),
            uiNightMode = prefs[uiNightKey] ?: false,
            pageNightMode = prefs[pageNightKey] ?: false,
            adBlockEnabled = prefs[adBlockKey] ?: true,
            searchEngine = SearchEngine.fromId(prefs[searchEngineKey].orEmpty()),
            language = AppLanguage.fromId(prefs[languageKey]),
            clearOnExitHistory = prefs[clearOnExitHistoryKey] ?: false,
            clearOnExitCache = prefs[clearOnExitCacheKey] ?: false,
            clearOnExitPasswords = prefs[clearOnExitPasswordsKey] ?: false,
            clearOnExitCookies = prefs[clearOnExitCookiesKey] ?: false,
        )
    }

    suspend fun setUaMode(mode: UaMode) {
        context.browserSettingsStore.edit { it[uaModeKey] = mode.id }
    }

    suspend fun setCustomUa(value: String) {
        context.browserSettingsStore.edit { it[customUaKey] = value }
    }

    suspend fun setUiNightMode(enabled: Boolean) {
        context.browserSettingsStore.edit { it[uiNightKey] = enabled }
    }

    suspend fun setPageNightMode(enabled: Boolean) {
        context.browserSettingsStore.edit { it[pageNightKey] = enabled }
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.browserSettingsStore.edit { it[adBlockKey] = enabled }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.browserSettingsStore.edit { it[searchEngineKey] = engine.id }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.browserSettingsStore.edit { it[languageKey] = language.id }
    }

    suspend fun setClearOnExitHistory(enabled: Boolean) {
        context.browserSettingsStore.edit { it[clearOnExitHistoryKey] = enabled }
    }

    suspend fun setClearOnExitCache(enabled: Boolean) {
        context.browserSettingsStore.edit { it[clearOnExitCacheKey] = enabled }
    }

    suspend fun setClearOnExitPasswords(enabled: Boolean) {
        context.browserSettingsStore.edit { it[clearOnExitPasswordsKey] = enabled }
    }

    suspend fun setClearOnExitCookies(enabled: Boolean) {
        context.browserSettingsStore.edit { it[clearOnExitCookiesKey] = enabled }
    }

    suspend fun toggleUiNightMode(current: Boolean) = setUiNightMode(!current)

    suspend fun toggleNightMode(current: Boolean) {
        val next = !current
        context.browserSettingsStore.edit {
            it[uiNightKey] = next
            it[pageNightKey] = next
        }
    }

    suspend fun toggleAdBlock(current: Boolean) = setAdBlockEnabled(!current)

    suspend fun toggleDesktopUa(current: UaMode) {
        setUaMode(if (current == UaMode.Desktop) UaMode.Default else UaMode.Desktop)
    }
}
