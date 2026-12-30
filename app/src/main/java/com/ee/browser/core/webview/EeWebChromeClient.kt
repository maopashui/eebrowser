package com.ee.browser.core.webview

import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView

class EeWebChromeClient(
    private val tabId: String,
    private val onEvent: (WebViewEvent) -> Unit,
    private val onEnterFullscreen: (View, CustomViewCallback) -> Unit = { _, _ -> },
    private val onExitFullscreen: () -> Unit = {},
    private val onShowFileChooser: (
        ValueCallback<Array<Uri>>,
        FileChooserParams,
    ) -> Boolean = { _, _ -> false },
    private val onCreateWindow: (
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message,
    ) -> Boolean = { _, _, _ -> false },
    private val onCloseWindow: () -> Unit = {},
    private val onGeolocationPrompt: (
        origin: String,
        callback: GeolocationPermissions.Callback,
    ) -> Unit = { origin, callback -> callback.invoke(origin, false, false) },
    private val onGeolocationHidePrompt: () -> Unit = {},
    private val onMediaPermissionRequest: (PermissionRequest) -> Unit = { it.deny() },
    private val onMediaPermissionCanceled: (PermissionRequest) -> Unit = {},
) : WebChromeClient() {

    private var lastEmittedProgress = -1
    private var lastEmitAtMs = 0L

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        val clamped = newProgress.coerceIn(0, 100)
        val now = System.currentTimeMillis()
        val delta = if (lastEmittedProgress < 0) 100 else clamped - lastEmittedProgress
        val shouldEmit = clamped == 0 ||
            clamped >= 100 ||
            delta >= PROGRESS_STEP ||
            now - lastEmitAtMs >= PROGRESS_MIN_INTERVAL_MS
        if (!shouldEmit) return

        lastEmittedProgress = clamped
        lastEmitAtMs = now
        onEvent(
            WebViewEvent.Progress(
                tabId = tabId,
                progress = (clamped / 100f),
                isLoading = clamped < 100,
            ),
        )
        if (clamped >= 100) {
            lastEmittedProgress = -1
            onEvent(
                WebViewEvent.NavigationCapability(
                    tabId,
                    view?.canGoBack() == true,
                    view?.canGoForward() == true,
                ),
            )
        }
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        onEvent(WebViewEvent.TitleChanged(tabId, title.orEmpty()))
    }

    override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
        if (icon == null || icon.isRecycled) return
        val pageUrl = view?.url?.trim().orEmpty()
        if (pageUrl.isEmpty() || pageUrl.startsWith("about:") || pageUrl.startsWith("data:")) {
            return
        }
        val copy = runCatching {
            icon.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull() ?: return
        onEvent(WebViewEvent.IconReceived(tabId = tabId, pageUrl = pageUrl, icon = copy))
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?,
    ): Boolean {
        if (filePathCallback == null || fileChooserParams == null) {
            filePathCallback?.onReceiveValue(null)
            return false
        }
        return onShowFileChooser(filePathCallback, fileChooserParams)
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view != null && callback != null) {
            onEnterFullscreen(view, callback)
        } else {
            super.onShowCustomView(view, callback)
        }
    }

    override fun onHideCustomView() {
        onExitFullscreen()
    }

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?,
    ): Boolean {
        if (resultMsg == null) return false
        return onCreateWindow(isDialog, isUserGesture, resultMsg)
    }

    override fun onCloseWindow(window: WebView?) {
        onCloseWindow()
    }

    override fun onGeolocationPermissionsShowPrompt(
        origin: String?,
        callback: GeolocationPermissions.Callback?,
    ) {
        if (callback == null) return
        val safeOrigin = origin.orEmpty()
        if (safeOrigin.isBlank()) {
            callback.invoke(safeOrigin, false, false)
            return
        }
        onGeolocationPrompt(safeOrigin, callback)
    }

    override fun onGeolocationPermissionsHidePrompt() {
        onGeolocationHidePrompt()
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        if (request == null) return
        onMediaPermissionRequest(request)
    }

    override fun onPermissionRequestCanceled(request: PermissionRequest?) {
        if (request == null) return
        onMediaPermissionCanceled(request)
    }

    companion object {
        private const val PROGRESS_STEP = 5
        private const val PROGRESS_MIN_INTERVAL_MS = 80L
    }
}
