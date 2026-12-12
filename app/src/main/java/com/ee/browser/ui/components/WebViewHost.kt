package com.ee.browser.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * WebView + collapsing chrome treated as one rigid block:
 * AddressBar and page share a single [collapse] offset (no scrollBy fighting).
 *
 * [onTopBarCollapsePx] is for the Compose AddressBar `graphicsLayer` only — do not
 * read that state during composition of large subtrees or every scroll frame will jank.
 */
@Composable
fun WebViewHost(
    webView: WebView,
    barHeightPx: Float,
    forceExpanded: Boolean = false,
    collapseResetKey: Any? = null,
    onTopBarCollapsePx: (Float) -> Unit = {},
    onSwipeBack: () -> Boolean = { false },
    onSwipeForward: () -> Boolean = { false },
    onPullRefresh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val str = LocalEeStrings.current
    var pullOffsetPx by remember { mutableFloatStateOf(0f) }
    var pullReady by remember { mutableStateOf(false) }
    val safeBarHeight = barHeightPx.coerceAtLeast(1f)

    val onCollapseUpdated = rememberUpdatedState(onTopBarCollapsePx)
    val onSwipeBackUpdated = rememberUpdatedState(onSwipeBack)
    val onSwipeForwardUpdated = rememberUpdatedState(onSwipeForward)
    val onPullRefreshUpdated = rememberUpdatedState(onPullRefresh)

    // Stable container ref so resets don't require reading live collapse in composition.
    val layoutRef = remember { arrayOfNulls<SwipeNavigationLayout>(1) }

    LaunchedEffect(forceExpanded, collapseResetKey) {
        layoutRef[0]?.forceCollapse(0f)
    }

    Box(modifier = modifier.clipToBounds()) {
        AndroidView(
            factory = { context ->
                SwipeNavigationLayout(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    layoutRef[0] = this
                }
            },
            update = { container ->
                layoutRef[0] = container
                container.barHeightPx = safeBarHeight
                container.onTopBarCollapsePx = { onCollapseUpdated.value(it) }
                container.onSwipeBack = { onSwipeBackUpdated.value() }
                container.onSwipeForward = { onSwipeForwardUpdated.value() }
                container.onPullStateChanged = { offsetPx, ready ->
                    pullOffsetPx = offsetPx
                    pullReady = ready
                }
                container.onPullRefresh = { onPullRefreshUpdated.value() }
                if (forceExpanded) {
                    container.forceCollapse(0f)
                }
                if (webView.parent === container) {
                    container.applyChromeTranslation()
                    return@AndroidView
                }
                (webView.parent as? ViewGroup)?.removeView(webView)
                container.removeAllViews()
                container.addView(
                    webView,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
                container.applyChromeTranslation()
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (pullOffsetPx > 1f) {
            val progress = (pullOffsetPx / 120f).coerceIn(0f, 1f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    // Pull only arms when chrome is expanded; sit just under the bar.
                    .graphicsLayer { translationY = safeBarHeight }
                    .offset { IntOffset(0, (pullOffsetPx * 0.55f).roundToInt()) }
                    .alpha(progress.coerceAtLeast(0.25f))
                    .clip(EeShape.Lg)
                    .background(EeColor.Surface)
                    .border(EeSpacing.ThinBorder, EeColor.Hairline, EeShape.Lg)
                    .padding(horizontal = EeSpacing.Md, vertical = EeSpacing.Xs),
            ) {
                Icon(
                    imageVector = EeIcons.Refresh,
                    contentDescription = null,
                    tint = if (pullReady) EeColor.TextPrimary else EeColor.TextMuted,
                    modifier = Modifier
                        .size(15.dp)
                        .rotate(if (pullReady) 180f else progress * 150f),
                )
                Spacer(modifier = Modifier.width(EeSpacing.Xs))
                Text(
                    text = if (pullReady) str.releaseToRefresh else str.pullToRefresh,
                    style = EeTypography.bodySmall.copy(
                        color = if (pullReady) EeColor.TextPrimary else EeColor.TextMuted,
                    ),
                )
            }
        }
    }
}

/**
 * Address bar + WebView move as one rigid block via [collapsePx]:
 * - WebView.translationY = barHeight - collapse
 * - Compose AddressBar should use graphicsLayer { translationY = -collapse }
 *
 * Finger travel is one continuum: collapse bar ↔ page scrollY (no scrollBy undo
 * fight). Leftover dy crosses the junction in the same MOVE so push/pull feels
 * like Alook — bar and page as one piece.
 */
private class SwipeNavigationLayout(context: Context) : FrameLayout(context) {
    var barHeightPx: Float = 0f
    var onTopBarCollapsePx: (Float) -> Unit = {}
    var onSwipeBack: () -> Boolean = { false }
    var onSwipeForward: () -> Boolean = { false }
    var onPullStateChanged: (offsetPx: Float, ready: Boolean) -> Unit = { _, _ -> }
    var onPullRefresh: () -> Unit = {}

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val density = resources.displayMetrics.density
    private val edgeZonePx = 32 * density
    private val triggerDistance = 64 * density
    private val flingRevealVelocity = 900 * density
    private val revealWhileMovingPx = 1600 * density
    private val pullStartSlop = touchSlop * 2.5f
    private val pullTriggerDistance = 80 * density
    private val pullMaxDistance = 120 * density
    /** Away from top: skip chrome continuum / heavy scroll listener (fast-fling hot path). */
    private val midPageScrollSlop = (80f * density).coerceAtLeast(1f)

    private var downX = 0f
    private var downRawY = 0f
    private var lastRawY = 0f
    private var collapsePx = 0f
    private var collapseAnimator: ValueAnimator? = null
    private var velocityTracker: VelocityTracker? = null

    private var owningChromeGesture = false
    private var sentCancelToChild = false
    private var edgeBackEligible = false
    private var edgeForwardEligible = false
    private var triggered = false
    private var fingerDown = false

    private var pullArmed = false
    private var pullBlocked = false
    private var innerScrolledDown = false
    private var pulling = false
    private var pullOffset = 0f
    private var pullDownRawY = 0f

    private var waitingFlingReveal = false
    private var flingPeakAbsVel = 0f
    private var revealArmedAtMs = 0L
    private var lastScrollAtMs = 0L
    private var scrollVelocityY = 0f
    /** True while we apply continuum leftover via scrollTo/scrollBy (skip safety-net). */
    private var applyingHandoffScroll = false
    private var cachedAtTop = true
    private var atTopCacheValid = false

    private val flingRevealRunnable = Runnable {
        if (!waitingFlingReveal || fingerDown) return@Runnable
        startFlingReveal(scrollVelocityY.takeIf { abs(it) > 1f } ?: flingPeakAbsVel)
    }

    private fun currentWebView(): WebView? = getChildAt(0) as? WebView

    fun forceCollapse(px: Float) {
        collapseAnimator?.cancel()
        collapseAnimator = null
        owningChromeGesture = false
        val height = barHeightPx.coerceAtLeast(1f)
        val next = px.coerceIn(0f, height)
        if (abs(next - collapsePx) < 0.5f) {
            applyChromeTranslation()
            return
        }
        collapsePx = next
        applyChromeTranslation()
        onTopBarCollapsePx(next)
    }

    fun applyChromeTranslation() {
        val height = barHeightPx.coerceAtLeast(1f)
        currentWebView()?.translationY = (height - collapsePx).coerceAtLeast(0f)
    }

    private fun publishCollapse(px: Float) {
        val height = barHeightPx.coerceAtLeast(1f)
        val next = px.coerceIn(0f, height)
        if (abs(next - collapsePx) < 0.5f) return
        collapsePx = next
        applyChromeTranslation()
        onTopBarCollapsePx(next)
    }

    private fun setCollapseImmediate(px: Float) {
        collapseAnimator?.cancel()
        collapseAnimator = null
        publishCollapse(px)
    }

    private fun animateCollapseTo(target: Float, durationMs: Long = 200L) {
        val height = barHeightPx.coerceAtLeast(1f)
        val end = target.coerceIn(0f, height)
        collapseAnimator?.cancel()
        val start = collapsePx
        if (abs(start - end) < 1f) {
            publishCollapse(end)
            return
        }
        collapseAnimator = ValueAnimator.ofFloat(start, end).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener { anim ->
                publishCollapse(anim.animatedValue as Float)
            }
            start()
        }
    }

    private fun revealDurationForVelocity(velocityPxPerSec: Float): Long {
        val v = abs(velocityPxPerSec)
        return when {
            v > 3500f * density -> 140L
            v > 2000f * density -> 170L
            v > 1200f * density -> 200L
            else -> 240L
        }
    }

    private fun revealFallbackDelay(velocityPxPerSec: Float): Long {
        val v = abs(velocityPxPerSec)
        return when {
            v > 2500f * density -> 40L
            v > 1500f * density -> 56L
            else -> 72L
        }
    }

    private fun cancelFlingReveal() {
        waitingFlingReveal = false
        removeCallbacks(flingRevealRunnable)
    }

    private fun startFlingReveal(velocityHint: Float) {
        if (fingerDown || owningChromeGesture) return
        if (collapsePx <= 0.5f) {
            cancelFlingReveal()
            return
        }
        cancelFlingReveal()
        animateCollapseTo(0f, revealDurationForVelocity(velocityHint))
    }

    private fun requestFlingReveal(releaseYVel: Float) {
        waitingFlingReveal = true
        flingPeakAbsVel = abs(releaseYVel)
        revealArmedAtMs = SystemClock.uptimeMillis()
        removeCallbacks(flingRevealRunnable)
        postDelayed(flingRevealRunnable, revealFallbackDelay(releaseYVel))
    }

    private fun expandBarAsPageContinuation(velocityHint: Float) {
        cancelFlingReveal()
        if (collapsePx <= 0.5f || owningChromeGesture || fingerDown) return
        animateCollapseTo(0f, revealDurationForVelocity(velocityHint))
    }

    /**
     * Scroll listener no longer undoes WebView scrolling. It only:
     * - blocks pull-to-refresh after leaving the top
     * - keeps the bar fully collapsed once the page has scrolled
     * - drives fling-to-reveal when returning to the top
     *
     * Mid-page + tucked chrome skips velocity/reveal work so fast flings stay smooth.
     */
    private fun handleWebScroll(scrollY: Int, oldScrollY: Int) {
        val dy = scrollY - oldScrollY
        val height = barHeightPx.coerceAtLeast(1f)

        if (scrollY > midPageScrollSlop) {
            cachedAtTop = false
            atTopCacheValid = true
        } else {
            atTopCacheValid = false
        }

        if (fingerDown && scrollY > 1) {
            // Only blocks pull-to-refresh — must NOT block chrome expand on the
            // same gesture after the page returns to top (Alook-style continuum).
            pullBlocked = true
            pullArmed = false
            if (pulling) resetPull()
        }

        val barTucked = collapsePx >= height - 0.5f
        // Hot path: tucked bar, away from top, not chasing fling-reveal.
        if (barTucked &&
            !waitingFlingReveal &&
            !owningChromeGesture &&
            scrollY > midPageScrollSlop
        ) {
            return
        }

        val now = SystemClock.uptimeMillis()
        val dt = (now - lastScrollAtMs).coerceAtLeast(1L)
        if (lastScrollAtMs != 0L) {
            scrollVelocityY = dy * 1000f / dt
        }
        lastScrollAtMs = now

        // Page moved while chrome still showing — tuck remaining bar with dy
        // instead of snapping the whole height (avoids a one-frame jump).
        if (!applyingHandoffScroll &&
            !barTucked &&
            dy > 0 &&
            scrollY > 1 &&
            !owningChromeGesture
        ) {
            cancelFlingReveal()
            val room = height - collapsePx
            setCollapseImmediate(collapsePx + dy.toFloat().coerceAtMost(room))
            return
        }

        if (scrollY <= 1 && dy <= 0 && !owningChromeGesture && !fingerDown) {
            if (waitingFlingReveal || abs(scrollVelocityY) > flingRevealVelocity) {
                expandBarAsPageContinuation(
                    velocityHint = maxOf(abs(scrollVelocityY), flingRevealVelocity),
                )
            }
            return
        }

        if (waitingFlingReveal && !fingerDown && dy <= 0) {
            val speed = abs(scrollVelocityY)
            if (speed > flingPeakAbsVel) flingPeakAbsVel = speed

            val elapsed = now - revealArmedAtMs
            val decelerating = speed < flingPeakAbsVel * 0.88f
            val midBand = (flingPeakAbsVel * 0.62f).coerceAtLeast(revealWhileMovingPx)
            val earlyStart =
                (decelerating && speed <= midBand) ||
                    (elapsed >= 24L && decelerating && speed > revealWhileMovingPx * 0.35f)

            if (earlyStart) {
                removeCallbacks(flingRevealRunnable)
                startFlingReveal(maxOf(speed, flingRevealVelocity))
            }
        }
    }

    private fun pageAtTop(): Boolean {
        val wv = currentWebView() ?: return true
        return wv.scrollY <= 1 && !wv.canScrollVertically(-1)
    }

    private fun pageAtTopCached(): Boolean {
        if (!atTopCacheValid) {
            cachedAtTop = pageAtTop()
            atTopCacheValid = true
        }
        return cachedAtTop
    }

    /** True when touch can go straight to WebView (mid-page, bar tucked). */
    private fun inMidPageTouchFastPath(height: Float): Boolean {
        if (owningChromeGesture || pulling || waitingFlingReveal) return false
        if (collapsePx < height - 0.5f) return false
        if (edgeBackEligible || edgeForwardEligible) return false
        val scrollY = currentWebView()?.scrollY ?: return false
        return scrollY > midPageScrollSlop
    }

    private fun resetPull() {
        if (pulling || pullOffset > 0f) {
            pulling = false
            pullOffset = 0f
            onPullStateChanged(0f, false)
        }
    }

    private fun probeInnerScrollAt(webView: WebView, viewX: Float, viewY: Float) {
        val cssX = (viewX / density).roundToInt()
        val cssY = (viewY / density).roundToInt()
        val js = """
            (function(){
              if ((window.scrollY || document.documentElement.scrollTop || document.body.scrollTop || 0) > 2) return '1';
              var el = document.elementFromPoint($cssX, $cssY);
              while (el && el !== document.body && el !== document.documentElement) {
                if (el.scrollTop > 2) return '1';
                el = el.parentElement;
              }
              return '0';
            })();
        """.trimIndent()
        webView.evaluateJavascript(js) { res ->
            if (res == "\"1\"" || res == "1") {
                innerScrolledDown = true
                pullBlocked = true
                pullArmed = false
                if (pulling) resetPull()
            }
        }
    }

    private fun canPullRefreshNow(): Boolean {
        return pullArmed &&
            !pullBlocked &&
            !innerScrolledDown &&
            !triggered &&
            pageAtTop() &&
            collapsePx < 1f
    }

    private fun updatePullFromFinger(totalPullDy: Float) {
        if (totalPullDy <= pullStartSlop) {
            if (pulling) resetPull()
            return
        }
        if (!pulling) {
            pulling = true
            edgeBackEligible = false
            edgeForwardEligible = false
        }
        val rawPull = (totalPullDy - pullStartSlop) * 0.45f
        pullOffset = rawPull.coerceIn(0f, pullMaxDistance)
        onPullStateChanged(pullOffset, pullOffset >= pullTriggerDistance)
    }

    private fun cancelChildTouch(ev: MotionEvent) {
        if (sentCancelToChild) return
        sentCancelToChild = true
        val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
    }

    private fun resumeChildTouch(ev: MotionEvent) {
        if (!sentCancelToChild) return
        sentCancelToChild = false
        val down = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_DOWN }
        super.dispatchTouchEvent(down)
        down.recycle()
    }

    /**
     * Single continuum (Alook-style): page scrollY and chrome collapse share one
     * finger stroke.
     *
     * - Finger up (dy < 0): collapse bar first; leftover → WebView.scrollBy
     * - Finger down (dy > 0): scroll page to top first; leftover → expand bar;
     *   further leftover arms pull-to-refresh
     *
     * @return true if this MOVE was fully consumed (caller should not dispatch to child)
     */
    private fun tryConsumeChromeContinuum(
        fingerDy: Float,
        ev: MotionEvent,
        height: Float,
    ): Boolean {
        if (pulling || abs(fingerDy) < 0.1f) return false
        val wv = currentWebView()
        val atTop = pageAtTopCached()

        // Finger up → collapse chrome, then page scroll.
        if (fingerDy < -0.1f) {
            val canCollapse =
                owningChromeGesture ||
                    collapsePx > 0.5f ||
                    (atTop && collapsePx < height - 0.5f)
            if (!canCollapse || collapsePx >= height - 0.5f) return false

            val prev = collapsePx
            val unconstrained = prev - fingerDy
            val next = unconstrained.coerceIn(0f, height)
            setCollapseImmediate(next)
            owningChromeGesture = next in 0.5f..(height - 0.5f)
            cancelChildTouch(ev)

            if (next >= height - 0.5f) {
                owningChromeGesture = false
                val leftover = unconstrained - height
                if (leftover > 0.5f && wv != null) {
                    applyingHandoffScroll = true
                    wv.scrollBy(0, leftover.roundToInt())
                    applyingHandoffScroll = false
                    cachedAtTop = false
                    atTopCacheValid = true
                }
                // Fresh DOWN for later MOVEs; leftover already applied.
                resumeChildTouch(ev)
            }
            return true
        }

        // Finger down → page to top, then expand chrome, then pull-refresh.
        if (fingerDy > 0.1f) {
            var remaining = fingerDy

            if (wv != null && wv.scrollY > 1) {
                val scrollY = wv.scrollY.toFloat()
                // Whole delta still inside page scroll — let WebView handle it.
                if (remaining <= scrollY + 0.5f) return false
                applyingHandoffScroll = true
                wv.scrollTo(wv.scrollX, 0)
                applyingHandoffScroll = false
                remaining -= scrollY
                cachedAtTop = true
                atTopCacheValid = true
                cancelChildTouch(ev)
            } else if (!atTop) {
                return false
            }

            if (collapsePx > 0.5f && remaining > 0.1f) {
                val prev = collapsePx
                val unconstrained = prev - remaining
                val next = unconstrained.coerceIn(0f, height)
                setCollapseImmediate(next)
                owningChromeGesture = next in 0.5f..(height - 0.5f)
                cancelChildTouch(ev)

                if (next <= 0.5f) {
                    owningChromeGesture = false
                    // Same gesture may continue into pull-to-refresh.
                    pullBlocked = false
                    pullArmed = true
                    val leftoverDown = (-unconstrained).coerceAtLeast(0f)
                    pullDownRawY = ev.rawY - leftoverDown
                }
                return true
            }
        }

        return false
    }

    override fun onViewAdded(child: View?) {
        super.onViewAdded(child)
        (child as? WebView)?.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            handleWebScroll(scrollY, oldScrollY)
        }
        applyChromeTranslation()
    }

    override fun onDetachedFromWindow() {
        cancelFlingReveal()
        collapseAnimator?.cancel()
        velocityTracker?.recycle()
        velocityTracker = null
        super.onDetachedFromWindow()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val height = barHeightPx.coerceAtLeast(1f)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().also { it.addMovement(ev) }
                collapseAnimator?.cancel()
                cancelFlingReveal()
                downX = ev.x
                downRawY = ev.rawY
                lastRawY = ev.rawY
                pullDownRawY = ev.rawY
                fingerDown = true
                owningChromeGesture = false
                sentCancelToChild = false
                triggered = false
                edgeBackEligible = downX <= edgeZonePx
                edgeForwardEligible = width > 0 && downX >= width - edgeZonePx

                val wv = currentWebView()
                val atTop = pageAtTop()
                cachedAtTop = atTop
                atTopCacheValid = true
                innerScrolledDown = false
                pullArmed = atTop && collapsePx < 1f
                pullBlocked = !atTop
                if (pullArmed && wv != null) {
                    probeInnerScrollAt(wv, ev.x, ev.y)
                }
                resetPull()
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(ev)
                val fingerDy = ev.rawY - lastRawY
                lastRawY = ev.rawY

                // Mid-page + tucked bar: skip continuum / pull / edge math — touch
                // goes straight to WebView (cuts main-thread work on fast flings).
                if (inMidPageTouchFastPath(height)) {
                    return super.dispatchTouchEvent(ev)
                }

                val totalDx = ev.x - downX
                val totalDy = ev.rawY - downRawY
                val verticalIntent = abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.2f

                if (pulling) {
                    val pullDy = ev.rawY - pullDownRawY
                    updatePullFromFinger(pullDy)
                    if (pulling) {
                        cancelChildTouch(ev)
                        return true
                    }
                    pullDownRawY = ev.rawY
                    resumeChildTouch(ev)
                }

                // Rigid chrome continuum: collapse ↔ page scroll share one stroke.
                // pullBlocked only gates pull-to-refresh, not chrome expand.
                if (verticalIntent && tryConsumeChromeContinuum(fingerDy, ev, height)) {
                    // Expand→pull handoff may have armed pull with credited leftover.
                    if (canPullRefreshNow()) {
                        val fromPull = ev.rawY - pullDownRawY
                        if (fromPull > pullStartSlop &&
                            fromPull > abs(ev.x - downX) * 2.0f
                        ) {
                            updatePullFromFinger(fromPull)
                            if (pulling) return true
                        }
                    }
                    return true
                }

                // Enter pull-to-refresh when armed at the expanded top.
                val fromAnchor = ev.rawY - pullDownRawY
                if (canPullRefreshNow() &&
                    fromAnchor > pullStartSlop &&
                    fromAnchor > abs(ev.x - downX) * 2.0f
                ) {
                    updatePullFromFinger(fromAnchor)
                    if (pulling) {
                        cancelChildTouch(ev)
                        return true
                    }
                }

                if ((edgeBackEligible || edgeForwardEligible) && !triggered) {
                    if (abs(totalDy) > touchSlop * 2 && abs(totalDy) > abs(totalDx)) {
                        edgeBackEligible = false
                        edgeForwardEligible = false
                    } else if (abs(totalDx) >= triggerDistance && abs(totalDx) > abs(totalDy) * 1.8f) {
                        val handled = when {
                            totalDx > 0 && edgeBackEligible -> onSwipeBack()
                            totalDx < 0 && edgeForwardEligible -> onSwipeForward()
                            else -> false
                        }
                        if (handled) {
                            triggered = true
                            edgeBackEligible = false
                            edgeForwardEligible = false
                            cancelChildTouch(ev)
                            return true
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                velocityTracker?.addMovement(ev)
                velocityTracker?.computeCurrentVelocity(1000)
                val yVel = velocityTracker?.yVelocity ?: 0f
                velocityTracker?.recycle()
                velocityTracker = null
                fingerDown = false
                owningChromeGesture = false
                edgeBackEligible = false
                edgeForwardEligible = false
                pullArmed = false
                pullBlocked = false

                if (collapsePx >= height - 0.5f &&
                    yVel > flingRevealVelocity &&
                    !pageAtTop()
                ) {
                    requestFlingReveal(yVel)
                } else if (
                    collapsePx >= height - 0.5f &&
                    yVel > flingRevealVelocity &&
                    pageAtTop()
                ) {
                    expandBarAsPageContinuation(yVel)
                }

                if (pulling) {
                    val shouldRefresh = pullOffset >= pullTriggerDistance
                    resetPull()
                    if (shouldRefresh) onPullRefresh()
                    return true
                }
                if (triggered) {
                    triggered = false
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                velocityTracker?.recycle()
                velocityTracker = null
                fingerDown = false
                owningChromeGesture = false
                cancelFlingReveal()
                edgeBackEligible = false
                edgeForwardEligible = false
                pullArmed = false
                pullBlocked = false
                resetPull()
                if (triggered) {
                    triggered = false
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
