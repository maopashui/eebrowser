package com.ee.browser.feature.cookie

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

object ImportedCookieParser {
    fun parse(raw: String, fallbackHost: String = ""): List<ImportedCookie> {
        val text = raw.trim()
        if (text.isEmpty()) return emptyList()
        parseJson(text)?.takeIf { it.isNotEmpty() }?.let { return it }
        parseNetscape(text).takeIf { it.isNotEmpty() }?.let { return it }
        return parseHeader(text, fallbackHost)
    }

    fun parseHeader(raw: String, host: String): List<ImportedCookie> {
        val domain = normalizeHost(host)
        if (domain.isBlank()) return emptyList()
        val body = raw.trim()
            .removePrefix("Cookie:")
            .removePrefix("cookie:")
            .trim()
        if (body.isEmpty()) return emptyList()
        return body.split(';', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.contains('=') && !it.startsWith("#") }
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                val name = part.substring(0, idx).trim()
                val value = part.substring(idx + 1).trim()
                if (name.isBlank() || isAttribute(name)) null
                else ImportedCookie(name = name, value = value, domain = domain, path = "/")
            }
    }

    fun hostFromUrlOrHost(raw: String): String {
        val text = raw.trim()
        if (text.isEmpty()) return ""
        val uri = runCatching {
            URI(if (text.contains("://")) text else "https://$text")
        }.getOrNull()
        return normalizeHost(uri?.host ?: text)
    }

    fun domainMatches(requestHost: String, cookieDomain: String): Boolean {
        val host = normalizeHost(requestHost)
        val domain = normalizeHost(cookieDomain)
        if (host.isBlank() || domain.isBlank()) return false
        return host == domain || host.endsWith(".$domain")
    }

    private fun parseJson(text: String): List<ImportedCookie>? {
        val trimmed = text.trim()
        if (!trimmed.startsWith("[") && !trimmed.startsWith("{")) return null
        return runCatching {
            val array = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                else -> {
                    val obj = JSONObject(trimmed)
                    obj.optJSONArray("cookies")
                        ?: obj.optJSONArray("Cookies")
                        ?: JSONArray().put(obj)
                }
            }
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val name = item.optString("name").ifBlank { item.optString("Name") }
                    val value = item.optString("value").ifBlank { item.optString("Value") }
                    val domain = normalizeHost(
                        item.optString("domain").ifBlank { item.optString("Domain") },
                    )
                    if (name.isBlank() || domain.isBlank()) continue
                    val expires = when {
                        item.has("expirationDate") -> item.optDouble("expirationDate").toLong()
                        item.has("expires") -> item.optLong("expires")
                        else -> 0L
                    }.takeIf { it > 0L }
                    add(
                        ImportedCookie(
                            name = name,
                            value = value,
                            domain = domain,
                            path = item.optString("path").ifBlank { item.optString("Path") }.ifBlank { "/" },
                            secure = item.optBoolean("secure", item.optBoolean("Secure", false)),
                            httpOnly = item.optBoolean("httpOnly", item.optBoolean("HttpOnly", false)),
                            expiresAt = expires,
                        ),
                    )
                }
            }
        }.getOrNull()
    }

    private fun parseNetscape(text: String): List<ImportedCookie> {
        val cookies = mutableListOf<ImportedCookie>()
        var sawTab = false
        text.lineSequence().forEach { rawLine ->
            var line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val httpOnly = line.startsWith("#HttpOnly_")
            if (httpOnly) line = line.removePrefix("#HttpOnly_")
            if (line.startsWith("#")) return@forEach
            val parts = line.split('\t')
            if (parts.size < 7) return@forEach
            sawTab = true
            val domain = normalizeHost(parts[0])
            val name = parts[5].trim()
            if (domain.isBlank() || name.isBlank()) return@forEach
            cookies += ImportedCookie(
                name = name,
                value = parts[6],
                domain = domain,
                path = parts[2].ifBlank { "/" },
                secure = parts[3].equals("TRUE", ignoreCase = true),
                httpOnly = httpOnly,
                expiresAt = parts[4].toLongOrNull()?.takeIf { it > 0L },
            )
        }
        return if (sawTab) cookies else emptyList()
    }

    private fun isAttribute(name: String): Boolean {
        val key = name.lowercase()
        return key in setOf("path", "domain", "expires", "max-age", "secure", "httponly", "samesite")
    }

    private fun normalizeHost(raw: String): String =
        raw.trim().lowercase().removePrefix(".").removePrefix("http://").removePrefix("https://")
            .substringBefore('/')
            .substringBefore(':')
}
