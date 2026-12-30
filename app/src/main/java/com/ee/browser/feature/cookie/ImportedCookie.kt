package com.ee.browser.feature.cookie

object CookieUrls {
    const val TAB_URL = "ee://cookies"
}

data class ImportedCookie(
    val name: String,
    val value: String,
    val domain: String,
    val path: String = "/",
    val secure: Boolean = false,
    val httpOnly: Boolean = false,
    val expiresAt: Long? = null,
) {
    fun toSetCookieHeader(): String = buildString {
        append(name)
        append('=')
        append(value)
        val host = domain.trim().removePrefix(".")
        if (host.isNotBlank()) {
            append("; Domain=")
            append(if (domain.trim().startsWith(".")) ".$host" else host)
        }
        append("; Path=")
        append(path.ifBlank { "/" })
        expiresAt?.takeIf { it > 0L }?.let { epochSeconds ->
            append("; Max-Age=")
            val remain = epochSeconds - (System.currentTimeMillis() / 1000L)
            append(remain.coerceAtLeast(0L))
        }
        if (secure) append("; Secure")
        if (httpOnly) append("; HttpOnly")
    }

    fun toEditLine(): String = "$name=$value"
}

data class ImportedCookieGroup(
    val id: String,
    val host: String,
    val cookies: List<ImportedCookie>,
    val enabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun cookieHeader(): String = cookies.joinToString("; ") { it.toEditLine() }
}
