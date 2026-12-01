package com.ee.browser.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ee.browser.feature.search.SearchEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.searchEngineDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ee_search_engine",
)

class SearchEngineStore(
    private val context: Context,
) {
    private val key = stringPreferencesKey("search_engine_id")

    val engine: Flow<SearchEngine> = context.searchEngineDataStore.data.map { prefs ->
        SearchEngine.fromId(prefs[key].orEmpty())
    }

    suspend fun setEngine(engine: SearchEngine) {
        context.searchEngineDataStore.edit { prefs ->
            prefs[key] = engine.id
        }
    }

    suspend fun cycleNext(current: SearchEngine): SearchEngine {
        val all = SearchEngine.entries
        val next = all[(all.indexOf(current) + 1) % all.size]
        setEngine(next)
        return next
    }
}
