package com.ee.browser.feature.userscript

object UserScriptParser {
    private const val HEADER_START = "==UserScript=="
    private const val HEADER_END = "==/UserScript=="

    data class Parsed(
        val name: String?,
        val match: String?,
    )

    fun parseHeader(source: String): Parsed {
        val start = source.indexOf(HEADER_START)
        val end = source.indexOf(HEADER_END)
        if (start < 0 || end < 0 || end <= start) return Parsed(null, null)
        val block = source.substring(start, end)
        var name: String? = null
        val matches = mutableListOf<String>()
        block.lineSequence().forEach { line ->
            val trimmed = line.trim().removePrefix("//").trim()
            when {
                trimmed.startsWith("@name") -> {
                    name = trimmed.removePrefix("@name").trim().ifBlank { null }
                }
                trimmed.startsWith("@match") -> {
                    val value = trimmed.removePrefix("@match").trim()
                    if (value.isNotEmpty()) matches += value
                }
                trimmed.startsWith("@include") -> {
                    val value = trimmed.removePrefix("@include").trim()
                    if (value.isNotEmpty()) matches += value
                }
            }
        }
        return Parsed(
            name = name,
            match = matches.takeIf { it.isNotEmpty() }?.joinToString(", "),
        )
    }
}
