package com.ee.browser.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ee.browser.feature.tabs.TabSnapshot
import com.ee.browser.feature.tabs.TabsSessionSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.tabDataStore: DataStore<Preferences> by preferencesDataStore(name = "ee_tabs")

/**
 * Persists normal tabs + last active normal tab id. Private tabs are never written.
 */
class TabSnapshotStore(
    private val context: Context,
) {
    private val key = stringPreferencesKey("normal_tabs_session_json")
    private val legacyKey = stringPreferencesKey("normal_tabs_json")

    val session: Flow<TabsSessionSnapshot> = context.tabDataStore.data.map { prefs ->
        val raw = prefs[key]
        when {
            !raw.isNullOrBlank() -> parseSession(raw)
            !prefs[legacyKey].isNullOrBlank() -> TabsSessionSnapshot(
                tabs = parseTabsArray(prefs[legacyKey].orEmpty()),
                activeTabId = null,
            )
            else -> TabsSessionSnapshot(tabs = emptyList(), activeTabId = null)
        }
    }

    suspend fun save(session: TabsSessionSnapshot) {
        context.tabDataStore.edit { prefs ->
            prefs[key] = encodeSession(session)
            prefs.remove(legacyKey)
        }
    }

    /** Drop persisted session so the next restore starts from a single home tab. */
    suspend fun clear() {
        context.tabDataStore.edit { prefs ->
            prefs.remove(key)
            prefs.remove(legacyKey)
        }
    }

    private fun encodeSession(session: TabsSessionSnapshot): String {
        val tabsArr = JSONArray()
        session.tabs.forEach { tabsArr.put(it.toJson()) }
        return JSONObject()
            .put("activeTabId", session.activeTabId)
            .put("tabs", tabsArr)
            .toString()
    }

    private fun parseSession(raw: String): TabsSessionSnapshot = runCatching {
        val root = JSONObject(raw)
        TabsSessionSnapshot(
            tabs = parseTabsArray(root.optJSONArray("tabs") ?: JSONArray()),
            activeTabId = root.optString("activeTabId").ifBlank { null },
        )
    }.getOrDefault(TabsSessionSnapshot(emptyList(), null))

    private fun parseTabsArray(raw: String): List<TabSnapshot> {
        if (raw.isBlank()) return emptyList()
        return runCatching { parseTabsArray(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    private fun parseTabsArray(arr: JSONArray): List<TabSnapshot> = buildList {
        for (i in 0 until arr.length()) {
            add(arr.getJSONObject(i).toTabSnapshot())
        }
    }.filter { it.id.isNotBlank() }

    private fun TabSnapshot.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("url", url)
        .put("isHome", isHome)
        .put("isScriptManager", isScriptManager)
        .put("isCookieManager", isCookieManager)
        .put("useDesktopUa", useDesktopUa)

    private fun JSONObject.toTabSnapshot(): TabSnapshot = TabSnapshot(
        id = optString("id"),
        title = optString("title"),
        url = optString("url"),
        isHome = optBoolean("isHome", optString("url").isBlank()),
        isScriptManager = optBoolean("isScriptManager", false),
        isCookieManager = optBoolean("isCookieManager", false),
        useDesktopUa = optBoolean("useDesktopUa", false),
    )
}
