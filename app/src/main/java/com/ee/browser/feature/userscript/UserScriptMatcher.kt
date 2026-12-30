package com.ee.browser.feature.userscript

import java.util.regex.Pattern

object UserScriptMatcher {
    fun matches(url: String, patterns: String): Boolean {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return false
        val parts = patterns.split(',', '\n', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.isEmpty() || parts.any { it == "*" || it == "*://*/*" || it == "<all_urls>" }) {
            return true
        }
        return parts.any { matchOne(url, it) }
    }

    private fun matchOne(url: String, raw: String): Boolean {
        val pattern = when {
            raw.contains("://") -> raw
            raw.startsWith("*.") -> "*://$raw/*"
            raw.contains('*') -> raw
            else -> "*://*.$raw/*"
        }
        val regex = buildString {
            append('^')
            pattern.forEach { ch ->
                when (ch) {
                    '*' -> append(".*")
                    else -> append(Pattern.quote(ch.toString()))
                }
            }
            append('$')
        }
        return runCatching { Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(url).matches() }
            .getOrDefault(false)
    }
}
