package com.ee.browser.feature.bookmark

data class DefaultShortcut(
    val title: String,
    val url: String,
)

val DefaultShortcutSeeds = listOf(
    DefaultShortcut("GitHub", "https://github.com"),
    DefaultShortcut("V2EX", "https://www.v2ex.com"),
    DefaultShortcut("知乎", "https://www.zhihu.com"),
    DefaultShortcut("少数派", "https://sspai.com"),
    DefaultShortcut("维基", "https://zh.wikipedia.org"),
)

fun glyphForTitle(title: String): String {
    val t = title.trim()
    if (t.isEmpty()) return "?"
    return if (t[0].code > 0x7F) t.take(1) else t.take(2).uppercase()
}
