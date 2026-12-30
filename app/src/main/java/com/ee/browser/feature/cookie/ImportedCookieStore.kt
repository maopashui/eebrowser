package com.ee.browser.feature.cookie

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ImportedCookieStore(
    context: Context,
) {
    private val file = File(context.applicationContext.filesDir, "imported_cookies.json")
    private val lock = Any()
    private val _groups = MutableStateFlow(readDisk())
    val groups: StateFlow<List<ImportedCookieGroup>> = _groups.asStateFlow()

    fun upsert(group: ImportedCookieGroup) {
        synchronized(lock) {
            val host = ImportedCookieParser.hostFromUrlOrHost(group.host)
            if (host.isBlank()) return
            val cookies = group.cookies.map { cookie ->
                cookie.copy(
                    name = cookie.name.trim(),
                    domain = ImportedCookieParser.hostFromUrlOrHost(cookie.domain).ifBlank { host },
                    path = cookie.path.ifBlank { "/" },
                )
            }.filter { it.name.isNotBlank() }
            val normalized = group.copy(
                host = host,
                cookies = cookies,
                updatedAt = System.currentTimeMillis(),
            )
            val next = _groups.value.toMutableList()
            val byId = next.indexOfFirst { it.id == normalized.id }
            val byHost = next.indexOfFirst { it.host == host }
            when {
                byId >= 0 -> next[byId] = normalized
                byHost >= 0 -> next[byHost] = normalized.copy(id = next[byHost].id)
                else -> next.add(0, normalized)
            }
            persist(next)
            if (normalized.enabled) applyGroup(normalized)
        }
    }

    fun setEnabled(id: String, enabled: Boolean) {
        synchronized(lock) {
            val next = _groups.value.map {
                if (it.id == id) it.copy(enabled = enabled, updatedAt = System.currentTimeMillis()) else it
            }
            persist(next)
            next.find { it.id == id && it.enabled }?.let(::applyGroup)
        }
    }

    fun delete(id: String) {
        synchronized(lock) {
            persist(_groups.value.filterNot { it.id == id })
        }
    }

    fun importText(raw: String, fallbackHost: String = ""): Int {
        val parsed = ImportedCookieParser.parse(raw, fallbackHost)
        if (parsed.isEmpty()) return 0
        parsed.groupBy { ImportedCookieParser.hostFromUrlOrHost(it.domain) }
            .filterKeys { it.isNotBlank() }
            .forEach { (host, cookies) ->
                val existing = synchronized(lock) { _groups.value.find { it.host == host } }
                val merged = mergeCookies(existing?.cookies.orEmpty(), cookies)
                upsert(
                    ImportedCookieGroup(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        host = host,
                        cookies = merged,
                        enabled = existing?.enabled ?: true,
                    ),
                )
            }
        return parsed.size
    }

    fun newDraft(host: String = ""): ImportedCookieGroup = ImportedCookieGroup(
        id = UUID.randomUUID().toString(),
        host = host,
        cookies = emptyList(),
        enabled = true,
    )

    fun applyForUrl(url: String?, privateSession: Boolean) {
        if (privateSession) return
        val target = url.orEmpty()
        if (!target.startsWith("http://") && !target.startsWith("https://")) return
        val host = Uri.parse(target).host.orEmpty()
        if (host.isBlank()) return
        val matching = synchronized(lock) {
            _groups.value.filter { group ->
                group.enabled && group.cookies.any { cookie ->
                    ImportedCookieParser.domainMatches(host, cookie.domain) ||
                        ImportedCookieParser.domainMatches(host, group.host)
                }
            }
        }
        matching.forEach { applyGroup(it, target) }
    }

    fun reapplyAll() {
        synchronized(lock) {
            _groups.value.filter { it.enabled }.forEach { applyGroup(it) }
        }
    }

    private fun applyGroup(group: ImportedCookieGroup, url: String? = null) {
        val manager = CookieManager.getInstance()
        manager.setAcceptCookie(true)
        val target = url?.takeIf { it.startsWith("http") } ?: "https://${group.host}/"
        group.cookies.forEach { cookie ->
            runCatching { manager.setCookie(target, cookie.toSetCookieHeader()) }
        }
        manager.flush()
    }

    private fun mergeCookies(
        current: List<ImportedCookie>,
        incoming: List<ImportedCookie>,
    ): List<ImportedCookie> {
        val map = linkedMapOf<String, ImportedCookie>()
        current.forEach { map[cookieKey(it)] = it }
        incoming.forEach { map[cookieKey(it)] = it }
        return map.values.toList()
    }

    private fun cookieKey(cookie: ImportedCookie): String =
        "${cookie.domain}|${cookie.path}|${cookie.name}"

    private fun persist(list: List<ImportedCookieGroup>) {
        _groups.value = list
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        file.writeText(arr.toString())
    }

    private fun readDisk(): List<ImportedCookieGroup> {
        if (!file.exists()) return emptyList()
        val raw = runCatching { file.readText() }.getOrDefault("[]")
        val arr = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val host = obj.optString("host")
                if (id.isBlank() || host.isBlank()) continue
                val cookiesArr = obj.optJSONArray("cookies") ?: JSONArray()
                val cookies = buildList {
                    for (j in 0 until cookiesArr.length()) {
                        val c = cookiesArr.optJSONObject(j) ?: continue
                        val name = c.optString("name")
                        if (name.isBlank()) continue
                        add(
                            ImportedCookie(
                                name = name,
                                value = c.optString("value"),
                                domain = c.optString("domain").ifBlank { host },
                                path = c.optString("path").ifBlank { "/" },
                                secure = c.optBoolean("secure", false),
                                httpOnly = c.optBoolean("httpOnly", false),
                                expiresAt = c.optLong("expiresAt").takeIf { it > 0L },
                            ),
                        )
                    }
                }
                add(
                    ImportedCookieGroup(
                        id = id,
                        host = host,
                        cookies = cookies,
                        enabled = obj.optBoolean("enabled", true),
                        updatedAt = obj.optLong("updatedAt", 0L),
                    ),
                )
            }
        }
    }

    private fun ImportedCookieGroup.toJson(): JSONObject {
        val cookiesArr = JSONArray()
        cookies.forEach { cookie ->
            cookiesArr.put(
                JSONObject()
                    .put("name", cookie.name)
                    .put("value", cookie.value)
                    .put("domain", cookie.domain)
                    .put("path", cookie.path)
                    .put("secure", cookie.secure)
                    .put("httpOnly", cookie.httpOnly)
                    .put("expiresAt", cookie.expiresAt ?: 0L),
            )
        }
        return JSONObject()
            .put("id", id)
            .put("host", host)
            .put("enabled", enabled)
            .put("updatedAt", updatedAt)
            .put("cookies", cookiesArr)
    }
}
