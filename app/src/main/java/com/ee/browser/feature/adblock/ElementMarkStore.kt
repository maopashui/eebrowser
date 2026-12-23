package com.ee.browser.feature.adblock

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persisted per-host CSS selectors for user-marked page elements.
 */
class ElementMarkStore(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val sessionMarks = mutableMapOf<String, MutableSet<String>>()

    fun hostKey(url: String?): String {
        val host = runCatching { Uri.parse(url.orEmpty()).host }.getOrNull()
            ?.lowercase()
            ?.removePrefix("www.")
            .orEmpty()
        return host
    }

    fun selectorsFor(url: String?, privateSession: Boolean): List<String> {
        val host = hostKey(url)
        if (host.isBlank()) return emptyList()
        val out = linkedSetOf<String>()
        if (!privateSession) {
            out += readDisk()[host].orEmpty()
        }
        out += sessionMarks[host].orEmpty()
        // Parent-domain marks also apply to subdomains.
        var parent = host
        while (true) {
            val dot = parent.indexOf('.')
            if (dot < 0 || dot == parent.lastIndex) break
            parent = parent.substring(dot + 1)
            if (!privateSession) out += readDisk()[parent].orEmpty()
            out += sessionMarks[parent].orEmpty()
        }
        return out.toList()
    }

    fun countFor(url: String?, privateSession: Boolean): Int = selectorsFor(url, privateSession).size

    fun add(url: String?, selector: String, privateSession: Boolean) {
        val host = hostKey(url)
        val rule = selector.trim()
        if (host.isBlank() || rule.isBlank()) return
        if (privateSession) {
            sessionMarks.getOrPut(host) { linkedSetOf() }.add(rule)
            return
        }
        val map = readDisk()
        val list = map.getOrPut(host) { mutableListOf() }
        if (rule !in list) list += rule
        writeDisk(map)
    }

    fun clearHost(url: String?, privateSession: Boolean) {
        val host = hostKey(url)
        if (host.isBlank()) return
        sessionMarks.remove(host)
        if (privateSession) return
        val map = readDisk()
        map.remove(host)
        writeDisk(map)
    }

    private fun readDisk(): MutableMap<String, MutableList<String>> {
        val raw = prefs.getString(KEY_MARKS, "{}").orEmpty().ifBlank { "{}" }
        val obj = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
        val out = mutableMapOf<String, MutableList<String>>()
        obj.keys().forEach { host ->
            val arr = obj.optJSONArray(host) ?: JSONArray()
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val sel = arr.optString(i).trim()
                if (sel.isNotEmpty()) list += sel
            }
            if (list.isNotEmpty()) out[host] = list
        }
        return out
    }

    private fun writeDisk(map: Map<String, List<String>>) {
        val obj = JSONObject()
        map.forEach { (host, list) ->
            val arr = JSONArray()
            list.forEach { arr.put(it) }
            obj.put(host, arr)
        }
        prefs.edit().putString(KEY_MARKS, obj.toString()).commit()
    }

    companion object {
        private const val PREFS = "ee_element_marks"
        private const val KEY_MARKS = "marks"
    }
}
