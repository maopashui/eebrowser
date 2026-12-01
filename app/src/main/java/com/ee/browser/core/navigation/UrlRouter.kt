package com.ee.browser.core.navigation

import java.net.URLEncoder
import java.util.Locale

object UrlRouter {
    private val bareHostRegex = Regex(
        pattern = """^(?![a-zA-Z][a-zA-Z0-9+.-]*:)([a-zA-Z0-9-]+\.)+[a-zA-Z]{2,}(/.*)?$""",
    )

    /**
     * Resolve address-bar input to a navigable URL.
     * Keywords become a search query against [searchEngineUrl] template with `%s`.
     */
    fun resolve(input: String, searchEngineUrl: String = DEFAULT_SEARCH): String {
        val raw = input.trim()
        if (raw.isEmpty()) return ""

        val lower = raw.lowercase(Locale.US)
        when {
            lower.startsWith("http://") || lower.startsWith("https://") -> return raw
            lower.startsWith("about:") || lower.startsWith("file:") -> return raw
            looksLikeUrl(raw) -> return "https://$raw"
            else -> {
                val encoded = URLEncoder.encode(raw, Charsets.UTF_8.name())
                return searchEngineUrl.replace("%s", encoded)
            }
        }
    }

    private fun looksLikeUrl(raw: String): Boolean {
        if (raw.contains(' ') || raw.contains('　')) return false
        if (raw.startsWith("localhost") || raw.startsWith("127.0.0.1")) return true
        return bareHostRegex.matches(raw)
    }

    const val DEFAULT_SEARCH = "https://www.bing.com/search?q=%s"
}
