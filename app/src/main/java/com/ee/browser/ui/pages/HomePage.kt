package com.ee.browser.ui.pages

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.ee.browser.ui.components.BookmarkEditDialog
import com.ee.browser.ui.components.BrowserDialog
import com.ee.browser.ui.components.BrowserSearchField
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings

data class ShortcutBookmark(
    val id: String,
    val title: String,
    val url: String,
    val glyph: String,
    val iconPath: String? = null,
)

private const val SHORTCUT_COLUMNS = 5

/**
 * Home content: logo, decoy search field (activates top omnibox), shortcut grid
 * (5 per row) with tap / long-press edit / drag reorder.
 */
@Composable
fun HomePage(
    shortcuts: List<ShortcutBookmark>,
    onActivateSearch: () -> Unit,
    searchFieldAlpha: Float = 1f,
    searchFieldEnabled: Boolean = true,
    onSearchFieldBoundsInWindow: ((Rect) -> Unit)? = null,
    onShortcutClick: (ShortcutBookmark) -> Unit,
    onShortcutEdit: (ShortcutBookmark, String, String) -> Unit,
    onShortcutDelete: (ShortcutBookmark) -> Unit,
    onShortcutReorder: (List<Long>) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val str = LocalEeStrings.current
    var editing by remember { mutableStateOf<ShortcutBookmark?>(null) }
    var confirmDelete by remember { mutableStateOf<ShortcutBookmark?>(null) }

    var localShortcuts by remember { mutableStateOf(shortcuts) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var hasReordered by remember { mutableStateOf(false) }
    val itemBounds = remember { mutableStateMapOf<Int, Rect>() }

    LaunchedEffect(shortcuts) {
        if (draggingIndex < 0) {
            localShortcuts = shortcuts
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EeColor.SurfaceContainerLowest)
            .padding(horizontal = EeSpacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HomeEeLogo(
            modifier = Modifier.padding(top = 120.dp, bottom = EeSpacing.Lg),
        )

        BrowserSearchField(
            onActivate = onActivateSearch,
            enabled = searchFieldEnabled,
            alpha = searchFieldAlpha,
            onBoundsInWindow = onSearchFieldBoundsInWindow,
            modifier = Modifier.padding(bottom = 36.dp),
        )

        val rows = localShortcuts.chunked(SHORTCUT_COLUMNS)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = EeSpacing.Lg)
                .pointerInput(localShortcuts.size) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startOffset ->
                            val hit = itemBounds.entries.firstOrNull { (_, rect) ->
                                rect.contains(startOffset)
                            }?.key ?: -1
                            if (hit in localShortcuts.indices) {
                                draggingIndex = hit
                                dragOffset = Offset.Zero
                                hasReordered = false
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (draggingIndex !in localShortcuts.indices) return@detectDragGesturesAfterLongPress
                            change.consume()
                            dragOffset += dragAmount
                            val currentRect = itemBounds[draggingIndex] ?: return@detectDragGesturesAfterLongPress
                            val center = currentRect.center + dragOffset
                            val targetIndex = itemBounds.entries.firstOrNull { (idx, rect) ->
                                idx != draggingIndex && rect.contains(center)
                            }?.key
                            if (targetIndex != null && targetIndex in localShortcuts.indices) {
                                val mutable = localShortcuts.toMutableList()
                                val moved = mutable.removeAt(draggingIndex)
                                mutable.add(targetIndex, moved)
                                val targetRect = itemBounds[targetIndex]
                                localShortcuts = mutable
                                if (targetRect != null) {
                                    dragOffset -= (targetRect.center - currentRect.center)
                                }
                                draggingIndex = targetIndex
                                hasReordered = true
                            }
                        },
                        onDragEnd = {
                            val idx = draggingIndex
                            val reordered = hasReordered
                            draggingIndex = -1
                            dragOffset = Offset.Zero
                            hasReordered = false
                            if (reordered) {
                                val ids = localShortcuts.mapNotNull { it.id.toLongOrNull() }
                                if (ids.isNotEmpty()) {
                                    onShortcutReorder(ids)
                                }
                            } else if (idx in localShortcuts.indices) {
                                editing = localShortcuts[idx]
                            }
                        },
                        onDragCancel = {
                            draggingIndex = -1
                            dragOffset = Offset.Zero
                            hasReordered = false
                            localShortcuts = shortcuts
                        },
                    )
                },
            verticalArrangement = Arrangement.spacedBy(EeSpacing.Md),
        ) {
            rows.forEachIndexed { rowIndex, rowItems ->
                var rowTop by remember(rowIndex) { mutableStateOf(0f) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            rowTop = coords.positionInParent().y
                        },
                    horizontalArrangement = Arrangement.spacedBy(EeSpacing.Sm),
                ) {
                    rowItems.forEachIndexed { colIndex, item ->
                        val flatIndex = rowIndex * SHORTCUT_COLUMNS + colIndex
                        val isDragging = draggingIndex == flatIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .zIndex(if (isDragging) 1f else 0f)
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInParent()
                                    itemBounds[flatIndex] = Rect(
                                        left = b.left,
                                        top = rowTop + b.top,
                                        right = b.right,
                                        bottom = rowTop + b.bottom,
                                    )
                                }
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationX = dragOffset.x
                                        translationY = dragOffset.y
                                        scaleX = 1.06f
                                        scaleY = 1.06f
                                        alpha = 0.92f
                                    }
                                },
                        ) {
                            ShortcutItem(
                                item = item,
                                onClick = {
                                    if (draggingIndex < 0) onShortcutClick(item)
                                },
                            )
                        }
                    }
                    repeat(SHORTCUT_COLUMNS - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    editing?.let { target ->
        BookmarkEditDialog(
            dialogTitle = str.editShortcutTitle,
            initialTitle = target.title,
            initialUrl = target.url,
            onSave = { title, url ->
                onShortcutEdit(target, title, url)
                editing = null
            },
            onDismiss = { editing = null },
            onDelete = {
                editing = null
                confirmDelete = target
            },
        )
    }

    confirmDelete?.let { target ->
        BrowserDialog(
            title = str.deleteShortcutTitle,
            message = str.deleteShortcutMessage(target.title),
            confirmText = str.delete,
            confirmDestructive = true,
            onConfirm = {
                onShortcutDelete(target)
                confirmDelete = null
            },
            onDismiss = { confirmDelete = null },
        )
    }
}

/**
 * Home mark: “ee” with a small star orbiting like a planet.
 * Star draws behind the letters on the far side of the ellipse, in front when nearer.
 */
@Composable
private fun HomeEeLogo(modifier: Modifier = Modifier) {
    val spin = rememberInfiniteTransition(label = "eeOrbit")
    val orbitDeg by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "eeOrbitDeg",
    )
    val starColor = EeColor.TextPrimary

    Box(
        modifier = modifier.size(88.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(88.dp)) {
            drawOrbitingStar(orbitDeg = orbitDeg, front = false, color = starColor)
        }
        Text(
            text = "ee",
            style = EeTypography.headlineLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
                color = EeColor.TextPrimary,
            ),
        )
        Canvas(modifier = Modifier.size(88.dp)) {
            drawOrbitingStar(orbitDeg = orbitDeg, front = true, color = starColor)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOrbitingStar(
    orbitDeg: Float,
    front: Boolean,
    color: Color,
) {
    val rad = Math.toRadians(orbitDeg.toDouble())
    val rx = size.width * 0.38f
    val ry = size.height * 0.22f
    val localX = (rx * cos(rad)).toFloat()
    val localY = (ry * sin(rad)).toFloat()
    // Far side of the orbit (upper half) sits behind “ee”.
    val onFront = localY >= 0f
    if (onFront != front) return

    val tilt = Math.toRadians(-22.0)
    val cosT = cos(tilt).toFloat()
    val sinT = sin(tilt).toFloat()
    val cx = size.width / 2f + localX * cosT - localY * sinT
    val cy = size.height / 2f + localX * sinT + localY * cosT
    val depth = ((localY / ry) + 1f) / 2f
    val starR = (3.1f + depth * 1.3f).dp.toPx()
    drawSparkStar(center = Offset(cx, cy), radius = starR, color = color.copy(alpha = 0.55f + depth * 0.45f))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSparkStar(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val path = Path()
    val inner = radius * 0.38f
    for (i in 0 until 8) {
        val a = Math.toRadians((-90.0 + i * 45.0))
        val r = if (i % 2 == 0) radius else inner
        val x = center.x + (r * cos(a)).toFloat()
        val y = center.y + (r * sin(a)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

@Composable
private fun ShortcutItem(
    item: ShortcutBookmark,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(EeColor.SurfaceContainerLow, EeShape.Shortcut)
                .clip(EeShape.Shortcut),
            contentAlignment = Alignment.Center,
        ) {
            val iconBitmap = remember(item.iconPath) {
                item.iconPath?.let { path ->
                    runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                }
            }
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap.asImageBitmap(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                )
            } else {
                Text(
                    text = item.glyph,
                    style = EeTypography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = EeColor.TextPrimary,
                    ),
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Text(
            text = item.title,
            style = EeTypography.labelMedium.copy(
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = EeColor.OnSurfaceVariant,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.None,
                ),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
        )
    }
}
