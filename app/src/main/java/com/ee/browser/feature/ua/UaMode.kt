package com.ee.browser.feature.ua

enum class UaMode(val id: String, val label: String) {
    Default("default", "默认"),
    Desktop("desktop", "桌面"),
    Custom("custom", "自定义"),
    ;

    companion object {
        fun fromId(id: String?): UaMode =
            entries.find { it.id == id } ?: Default
    }
}
