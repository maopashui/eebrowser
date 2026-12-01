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
                tabs = parseLegacyTabs(prefs[legacyKey].orEmpty()),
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

    private fun encodeSession(session: TabsSessionSnapshot): String {
        val tabsArr = JSONArray()
        session.tabs.forEach { snap ->
            tabsArr.put(
                JSONObject()
                    .put("id", snap.id)
                    .put("title", snap.title)
                    .put("url", snap.url)
                    .put("isHome", snap.isHome)
                    .put("useDesktopUa", snap.useDesktopUa),
            )
        }
        return JSONObject()
            .put("activeTabId", session.activeTabId)
            .put("tabs", tabsArr)
            .toString()
    }

    private fun parseSession(raw: String): TabsSessionSnapshot = runCatching {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("tabs") ?: JSONArray()
        val tabs = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    TabSnapshot(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        url = obj.optString("url"),
                        isHome = obj.optBoolean("isHome", obj.optString("url").isBlank()),
                        useDesktopUa = obj.optBoolean("useDesktopUa", false),
                    ),
                )
            }
        }.filter { it.id.isNotBlank() }
        TabsSessionSnapshot(
            tabs = tabs,
            activeTabId = root.optString("activeTabId").ifBlank { null },
        )
    }.getOrDefault(TabsSessionSnapshot(emptyList(), null))

    private fun parseLegacyTabs(raw: String): List<TabSnapshot> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        TabSnapshot(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            url = obj.optString("url"),
                            isHome = obj.optBoolean("isHome", obj.optString("url").isBlank()),
                            useDesktopUa = obj.optBoolean("useDesktopUa", false),
                        ),
                    )
                }
            }.filter { it.id.isNotBlank() }
        }.getOrDefault(emptyList())
    }
}
