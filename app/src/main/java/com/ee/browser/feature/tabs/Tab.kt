package com.ee.browser.feature.tabs

/**
 * Browser tab metadata. Runtime WebView state lives in WebViewManager.
 */
data class Tab(
    val id: String,
    val title: String,
    val url: String = "",
    val isPrivate: Boolean = false,
    val isHome: Boolean = true,
    /** Per-tab desktop UA; menu toggle only affects the active tab. */
    val useDesktopUa: Boolean = false,
    /** Tab that opened this one (popup / video-ad jump). Not persisted. */
    val openerTabId: String? = null,
    /**
     * When true, Back closes this tab and returns to [openerTabId] (not Home).
     * Used for popup / video-ad jumps so one press restores the opener's media.
     */
    val closeOnBack: Boolean = false,
)

data class TabSnapshot(
    val id: String,
    val title: String,
    val url: String,
    val isHome: Boolean,
    val useDesktopUa: Boolean = false,
)

/** Persisted normal-tab session, including which tab was active on exit. */
data class TabsSessionSnapshot(
    val tabs: List<TabSnapshot>,
    val activeTabId: String?,
)
