package com.ee.browser.feature.search

enum class SearchEngine(
    val id: String,
    val label: String,
    val queryTemplate: String,
) {
    Bing("bing", "必应", "https://www.bing.com/search?q=%s"),
    Google("google", "Google", "https://www.google.com/search?q=%s"),
    Baidu("baidu", "百度", "https://www.baidu.com/s?wd=%s"),
    DuckDuckGo("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    ;

    companion object {
        fun fromId(id: String): SearchEngine =
            entries.find { it.id == id } ?: Bing
    }
}
