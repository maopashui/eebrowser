package com.ee.browser.feature.userscript

import android.content.Context
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class UserScriptStore(
    context: Context,
) {
    private val file = File(context.applicationContext.filesDir, "userscripts.json")
    private val lock = Any()
    private val _scripts = MutableStateFlow(readDisk())
    val scripts: StateFlow<List<UserScript>> = _scripts.asStateFlow()

    fun upsert(script: UserScript) {
        synchronized(lock) {
            val next = _scripts.value.toMutableList()
            val index = next.indexOfFirst { it.id == script.id }
            val normalized = script.copy(
                name = script.name.trim().ifBlank { "未命名脚本" },
                match = script.match.trim().ifBlank { "*" },
                updatedAt = System.currentTimeMillis(),
            )
            if (index >= 0) {
                next[index] = normalized
            } else {
                next.add(0, normalized)
            }
            persist(next)
        }
    }

    fun setEnabled(id: String, enabled: Boolean) {
        synchronized(lock) {
            val next = _scripts.value.map {
                if (it.id == id) it.copy(enabled = enabled, updatedAt = System.currentTimeMillis()) else it
            }
            persist(next)
        }
    }

    fun delete(id: String) {
        synchronized(lock) {
            persist(_scripts.value.filterNot { it.id == id })
        }
    }

    fun importSource(fileName: String, source: String): UserScript {
        val clipped = if (source.length > MAX_SOURCE_CHARS) source.take(MAX_SOURCE_CHARS) else source
        val header = UserScriptParser.parseHeader(clipped)
        val fallbackName = fileName.substringBeforeLast('.').ifBlank { "导入脚本" }
        val script = UserScript(
            id = UUID.randomUUID().toString(),
            name = header.name ?: fallbackName,
            match = header.match ?: "*",
            source = clipped,
            enabled = true,
        )
        upsert(script)
        return script
    }

    fun newDraft(): UserScript = UserScript(
        id = UUID.randomUUID().toString(),
        name = "",
        match = "*",
        source = "",
        enabled = true,
    )

    fun injectInto(webView: WebView, url: String?) {
        val pageUrl = url.orEmpty()
        val matching = synchronized(lock) {
            _scripts.value.filter { it.enabled && UserScriptMatcher.matches(pageUrl, it.match) }
        }
        matching.forEach { script ->
            val js = wrap(script.source)
            webView.evaluateJavascript(js, null)
        }
    }

    private fun persist(list: List<UserScript>) {
        _scripts.value = list
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        file.writeText(arr.toString())
    }

    private fun readDisk(): List<UserScript> {
        if (!file.exists()) return emptyList()
        val raw = runCatching { file.readText() }.getOrDefault("[]")
        val arr = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val source = obj.optString("source")
                if (id.isBlank()) continue
                add(
                    UserScript(
                        id = id,
                        name = obj.optString("name").ifBlank { "未命名脚本" },
                        match = obj.optString("match").ifBlank { "*" },
                        source = source,
                        enabled = obj.optBoolean("enabled", true),
                        updatedAt = obj.optLong("updatedAt", 0L),
                    ),
                )
            }
        }
    }

    private fun UserScript.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("match", match)
        .put("source", source)
        .put("enabled", enabled)
        .put("updatedAt", updatedAt)

    companion object {
        const val MAX_SOURCE_CHARS = 512 * 1024

        fun wrap(source: String): String = buildString {
            append("(function(){\ntry{\n")
            append(source)
            append("\n}catch(e){console.error('[EE script]', e);}\n})();")
        }
    }
}
