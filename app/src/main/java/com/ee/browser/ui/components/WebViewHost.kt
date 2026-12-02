package com.ee.browser.ui.components

import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs

@Composable
fun WebViewHost(
    webView: WebView,
    onSwipeBack: () -> Boolean = { false },
    onSwipeForward: () -> Boolean = { false },
    onScrollDirectionChanged: (scrollingDown: Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    AndroidView(
        factory = { context ->
            SwipeNavigationLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
        },
        update = { container ->
            container.onSwipeBack = onSwipeBack
            container.onSwipeForward = onSwipeForward
            container.onScrollDirectionChanged = onScrollDirectionChanged
            if (webView.parent === container) return@AndroidView
            (webView.parent as? ViewGroup)?.removeView(webView)
            container.removeAllViews()
            container.addView(
                webView,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        },
        modifier = modifier,
    )
}

/**
 * Detects horizontal swipe gestures on WebView to trigger back (swipe right)
 * and forward (swipe left) navigation, and reports vertical scroll direction
 * for auto-hiding the top address bar.
 */
private class SwipeNavigationLayout(context: Context) : FrameLayout(context) {
    var onSwipeBack: () -> Boolean = { false }
    var onSwipeForward: () -> Boolean = { false }
    var onScrollDirectionChanged: (scrollingDown: Boolean) -> Unit = {}

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val density = resources.displayMetrics.density
    private val triggerDistance = 64 * density
    private val verticalThreshold = 24 * density
    private var downX = 0f
    private var downY = 0f
    private var lastScrollAnchorY = 0f
    private var trackingHorizontal = false
    private var triggered = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                lastScrollAnchorY = ev.y
                trackingHorizontal = true
                triggered = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                val dy = ev.y - downY

                // Vertical scroll direction for top bar auto-hide:
                // Finger moving up (ev.y < lastScrollAnchorY) => page scrolls down => hide top bar.
                // Finger moving down (ev.y > lastScrollAnchorY) => page scrolls up => show top bar.
                val vDelta = ev.y - lastScrollAnchorY
                if (abs(vDelta) >= verticalThreshold && abs(dy) > abs(dx)) {
                    onScrollDirectionChanged(vDelta < 0)
                    lastScrollAnchorY = ev.y
                }

                if (trackingHorizontal && !triggered) {
                    if (abs(dy) > touchSlop * 2 && abs(dy) > abs(dx)) {
                        trackingHorizontal = false
                    } else if (abs(dx) >= triggerDistance && abs(dx) > abs(dy) * 1.8f) {
                        val handled = if (dx > 0) onSwipeBack() else onSwipeForward()
                        if (handled) {
                            triggered = true
                            trackingHorizontal = false
                            val cancel = MotionEvent.obtain(ev).apply {
                                action = MotionEvent.ACTION_CANCEL
                            }
                            super.dispatchTouchEvent(cancel)
                            cancel.recycle()
                            return true
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                trackingHorizontal = false
                if (triggered) {
                    triggered = false
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
