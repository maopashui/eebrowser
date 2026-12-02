package com.ee.browser.feature.bookmark

fun glyphForTitle(title: String): String {
    val t = title.trim()
    if (t.isEmpty()) return "?"
    return if (t[0].code > 0x7F) t.take(1) else t.take(2).uppercase()
}
