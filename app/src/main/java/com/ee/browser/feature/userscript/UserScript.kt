package com.ee.browser.feature.userscript

data class UserScript(
    val id: String,
    val name: String,
    val match: String = "*",
    val source: String,
    val enabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
)

object UserScriptUrls {
    const val TAB_URL = "ee://scripts"
}
