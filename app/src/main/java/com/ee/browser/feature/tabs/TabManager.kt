package com.ee.browser.feature.tabs

import com.ee.browser.core.common.TabTitles
import com.ee.browser.core.common.UrlUtils

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

data class CreateTabResult(
    val tab: Tab,
    val evictedIds: List<Pair<String, Boolean>>,
)

/**
 * Unified tab list manager.
 * - 「新建标签」→ normal tab
 * - 「无痕标签」→ private tab (same list, marked private)
 */
class TabManager(
    private val maxTabs: Int = DEFAULT_MAX_TABS,
    initialTabs: List<Tab> = emptyList(),
) {
    private val seq = AtomicInteger(1)

    private val _tabs = MutableStateFlow(
        if (initialTabs.isEmpty()) {
            listOf(newHomeTab())
        } else {
            initialTabs
        },
    )
    val tabs: StateFlow<List<Tab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(_tabs.value.first().id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    /** Last focused normal tab — used when exiting while a private tab is active. */
    private var lastNormalActiveId: String? = _tabs.value.firstOrNull { !it.isPrivate }?.id

    val activeTab: Tab?
        get() = _tabs.value.find { it.id == _activeTabId.value }

    fun create(
        private: Boolean,
        useDesktopUa: Boolean = false,
        openerTabId: String? = null,
        closeOnBack: Boolean = false,
        startAsHome: Boolean = true,
        title: String? = null,
        url: String = "",
        isScriptManager: Boolean = false,
        isCookieManager: Boolean = false,
    ): CreateTabResult {
        val evicted = mutableListOf<Pair<String, Boolean>>()
        while (_tabs.value.size >= maxTabs) {
            val victim = _tabs.value.firstOrNull { it.id != _activeTabId.value }
                ?: break
            _tabs.update { list -> list.filterNot { it.id == victim.id } }
            evicted += victim.id to victim.isPrivate
        }

        val tab = Tab(
            id = nextId(private),
            title = title ?: when {
                closeOnBack -> "打开的页面"
                private -> TabTitles.PRIVATE_HOME
                else -> "新标签页"
            },
            url = url,
            isPrivate = private,
            isHome = startAsHome,
            isScriptManager = isScriptManager,
            isCookieManager = isCookieManager,
            useDesktopUa = useDesktopUa,
            openerTabId = openerTabId,
            closeOnBack = closeOnBack,
        )
        _tabs.update { it + tab }
        _activeTabId.value = tab.id
        if (!private) lastNormalActiveId = tab.id
        return CreateTabResult(tab = tab, evictedIds = evicted)
    }

    fun select(id: String): Tab? {
        val tab = _tabs.value.find { it.id == id } ?: return null
        _activeTabId.value = id
        if (!tab.isPrivate) lastNormalActiveId = id
        return tab
    }

    /**
     * @param preferSelectId when closing the active tab, prefer selecting this id if still open
     * @return closed tab id to isPrivate (for resource cleanup)
     */
    fun close(id: String, preferSelectId: String? = null): List<Pair<String, Boolean>> {
        val current = _tabs.value
        val target = current.find { it.id == id } ?: return emptyList()
        val remaining = current.filterNot { it.id == id }
        val closed = listOf(target.id to target.isPrivate)

        if (remaining.isEmpty()) {
            val fresh = newHomeTab()
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
            lastNormalActiveId = fresh.id
            return closed
        }

        _tabs.value = remaining
        if (_activeTabId.value == id) {
            val preferred = preferSelectId
                ?.takeIf { pid -> remaining.any { it.id == pid } }
            val next = preferred?.let { pid -> remaining.first { it.id == pid } }
                ?: remaining.last()
            _activeTabId.value = next.id
            if (!next.isPrivate) lastNormalActiveId = next.id
        }
        if (lastNormalActiveId == id) {
            lastNormalActiveId = remaining.lastOrNull { !it.isPrivate }?.id
        }
        return closed
    }

    fun closeAll(): List<Pair<String, Boolean>> {
        val closed = _tabs.value.map { it.id to it.isPrivate }
        val fresh = newHomeTab()
        _tabs.value = listOf(fresh)
        _activeTabId.value = fresh.id
        lastNormalActiveId = fresh.id
        return closed
    }

    fun updateMeta(
        id: String,
        title: String? = null,
        url: String? = null,
        isHome: Boolean? = null,
        isScriptManager: Boolean? = null,
        isCookieManager: Boolean? = null,
    ) {
        val current = _tabs.value.find { it.id == id } ?: return
        val next = current.copy(
            title = title ?: current.title,
            url = url ?: current.url,
            isHome = isHome ?: current.isHome,
            isScriptManager = isScriptManager ?: current.isScriptManager,
            isCookieManager = isCookieManager ?: current.isCookieManager,
        )
        if (next == current) return
        _tabs.update { list ->
            list.map { if (it.id == id) next else it }
        }
    }

    /** @return new useDesktopUa value, or null if tab missing */
    fun toggleDesktopUa(id: String): Boolean? {
        val tab = _tabs.value.find { it.id == id } ?: return null
        val next = !tab.useDesktopUa
        _tabs.update { list ->
            list.map { if (it.id == id) it.copy(useDesktopUa = next) else it }
        }
        return next
    }

    fun replaceAll(session: TabsSessionSnapshot) {
        val restored = session.tabs.map {
            Tab(
                id = it.id,
                title = it.title.ifBlank {
                    when {
                        it.isScriptManager -> "脚本"
                        it.isCookieManager -> "Cookies"
                        it.isHome -> TabTitles.HOME
                        else -> UrlUtils.displayTitle(it.title, it.url)
                    }
                },
                url = it.url,
                isPrivate = false,
                isHome = if (it.isScriptManager || it.isCookieManager) false else (it.isHome || it.url.isBlank()),
                isScriptManager = it.isScriptManager,
                isCookieManager = it.isCookieManager,
                useDesktopUa = it.useDesktopUa,
            )
        }.ifEmpty {
            listOf(newHomeTab())
        }
        restored.forEach { tab ->
            val num = tab.id.filter { it.isDigit() }.toIntOrNull() ?: 0
            if (num >= seq.get()) seq.set(num + 1)
        }
        _tabs.value = restored
        val preferred = session.activeTabId
            ?.takeIf { id -> restored.any { it.id == id } }
            ?: restored.first().id
        _activeTabId.value = preferred
        lastNormalActiveId = preferred
    }

    fun snapshotSession(): TabsSessionSnapshot {
        val normal = _tabs.value.filterNot { it.isPrivate }
        val activeNormalId = activeTab
            ?.takeIf { !it.isPrivate }
            ?.id
            ?: lastNormalActiveId?.takeIf { id -> normal.any { it.id == id } }
            ?: normal.firstOrNull()?.id
        return TabsSessionSnapshot(
            tabs = normal.map {
                TabSnapshot(
                    id = it.id,
                    title = it.title,
                    url = it.url,
                    isHome = it.isHome,
                    isScriptManager = it.isScriptManager,
                    isCookieManager = it.isCookieManager,
                    useDesktopUa = it.useDesktopUa,
                )
            },
            activeTabId = activeNormalId,
        )
    }

    private fun newHomeTab(): Tab =
        Tab(id = nextId(private = false), title = TabTitles.HOME, isHome = true)

    private fun nextId(private: Boolean): String {
        val n = seq.getAndIncrement()
        return if (private) "p$n" else "n$n"
    }

    companion object {
        const val DEFAULT_MAX_TABS = 20
    }
}
