package com.ee.browser.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom thin-stroke monochrome icons (1.3dp stroke on 24x24 viewport)
 * to keep visual weight uniform across toolbars and drop material-icons-extended.
 */
object EeIcons {
    private const val STROKE_WIDTH = 1.35f

    private fun thinIcon(
        name: String,
        autoMirror: Boolean = false,
        block: PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }.build()

    val ArrowBack: ImageVector by lazy {
        // Optical height ≈ 18vp (matches tab badge / home ring).
        thinIcon("ArrowBack", autoMirror = true) {
            moveTo(16.16f, 3.68f)
            lineTo(7.84f, 12f)
            lineTo(16.16f, 20.32f)
        }
    }

    val ArrowForward: ImageVector by lazy {
        thinIcon("ArrowForward", autoMirror = true) {
            moveTo(7.84f, 3.68f)
            lineTo(16.16f, 12f)
            lineTo(7.84f, 20.32f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        thinIcon("ChevronRight", autoMirror = true) {
            moveTo(9.5f, 6.5f)
            lineTo(15f, 12f)
            lineTo(9.5f, 17.5f)
        }
    }

    val HomeRing: ImageVector by lazy {
        thinIcon("HomeRing") {
            moveTo(20.33f, 12f)
            arcTo(8.33f, 8.33f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3.67f, 12f)
            arcTo(8.33f, 8.33f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20.33f, 12f)
        }
    }

    val HomeDot: ImageVector by lazy {
        ImageVector.Builder(
            name = "HomeDot",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(13.7f, 12f)
                arcTo(1.7f, 1.7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.3f, 12f)
                arcTo(1.7f, 1.7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.7f, 12f)
            }
        }.build()
    }

    val MenuOuter: ImageVector by lazy {
        // Horizontal bars read taller than chevrons/rings at the same box;
        // inset ~1vp so the hamburger optically matches the 18.dp row.
        thinIcon("MenuOuter") {
            moveTo(4.2f, 4.2f)
            horizontalLineTo(19.8f)
            moveTo(4.2f, 19.8f)
            horizontalLineTo(19.8f)
        }
    }

    val MenuMid: ImageVector by lazy {
        thinIcon("MenuMid") {
            moveTo(4.2f, 12f)
            horizontalLineTo(19.8f)
        }
    }

    val Close: ImageVector by lazy {
        thinIcon("Close") {
            moveTo(6.5f, 6.5f)
            lineTo(17.5f, 17.5f)
            moveTo(17.5f, 6.5f)
            lineTo(6.5f, 17.5f)
        }
    }

    val Add: ImageVector by lazy {
        thinIcon("Add") {
            moveTo(12f, 5.5f)
            verticalLineTo(18.5f)
            moveTo(5.5f, 12f)
            horizontalLineTo(18.5f)
        }
    }

    val MarkAd: ImageVector by lazy {
        thinIcon("MarkAd") {
            moveTo(5.5f, 8.5f)
            lineTo(5.5f, 5.5f)
            lineTo(8.5f, 5.5f)
            moveTo(15.5f, 5.5f)
            lineTo(18.5f, 5.5f)
            lineTo(18.5f, 8.5f)
            moveTo(18.5f, 15.5f)
            lineTo(18.5f, 18.5f)
            lineTo(15.5f, 18.5f)
            moveTo(8.5f, 18.5f)
            lineTo(5.5f, 18.5f)
            lineTo(5.5f, 15.5f)
            moveTo(9.2f, 12f)
            horizontalLineTo(14.8f)
            moveTo(12f, 9.2f)
            verticalLineTo(14.8f)
        }
    }

    val Search: ImageVector by lazy {
        thinIcon("Search") {
            // Circle centered at (10.5, 10.5), r = 6
            moveTo(16.5f, 10.5f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4.5f, 10.5f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16.5f, 10.5f)
            moveTo(15f, 15f)
            lineTo(19.5f, 19.5f)
        }
    }

    /** QR / barcode scan corners. */
    val QrScan: ImageVector by lazy {
        thinIcon("QrScan") {
            moveTo(5.5f, 9f)
            verticalLineTo(5.5f)
            horizontalLineTo(9f)
            moveTo(15f, 5.5f)
            horizontalLineTo(18.5f)
            verticalLineTo(9f)
            moveTo(18.5f, 15f)
            verticalLineTo(18.5f)
            horizontalLineTo(15f)
            moveTo(9f, 18.5f)
            horizontalLineTo(5.5f)
            verticalLineTo(15f)
        }
    }

    val FlashOn: ImageVector by lazy {
        thinIcon("FlashOn") {
            moveTo(8.5f, 3.5f)
            horizontalLineTo(14.5f)
            lineTo(12.2f, 10.5f)
            horizontalLineTo(15.5f)
            lineTo(8.5f, 20.5f)
            verticalLineTo(12.5f)
            horizontalLineTo(6.5f)
            close()
        }
    }

    val FlashOff: ImageVector by lazy {
        thinIcon("FlashOff") {
            moveTo(8.5f, 3.5f)
            horizontalLineTo(14.5f)
            lineTo(12.2f, 10.5f)
            horizontalLineTo(15.5f)
            lineTo(8.5f, 20.5f)
            verticalLineTo(12.5f)
            horizontalLineTo(6.5f)
            close()
            moveTo(5f, 5f)
            lineTo(19f, 19f)
        }
    }

    val Subject: ImageVector by lazy {
        thinIcon("Subject") {
            moveTo(5.5f, 7f)
            horizontalLineTo(18.5f)
            moveTo(5.5f, 12f)
            horizontalLineTo(18.5f)
            moveTo(5.5f, 17f)
            horizontalLineTo(14.5f)
        }
    }

    val Reader: ImageVector by lazy {
        thinIcon("Reader") {
            moveTo(7f, 4.5f)
            horizontalLineTo(17f)
            curveTo(18.1f, 4.5f, 19f, 5.4f, 19f, 6.5f)
            verticalLineTo(17.5f)
            curveTo(19f, 18.6f, 18.1f, 19.5f, 17f, 19.5f)
            horizontalLineTo(7f)
            curveTo(5.9f, 19.5f, 5f, 18.6f, 5f, 17.5f)
            verticalLineTo(6.5f)
            curveTo(5f, 5.4f, 5.9f, 4.5f, 7f, 4.5f)
            close()
            moveTo(8.2f, 8.5f)
            horizontalLineTo(15.8f)
            moveTo(8.2f, 12f)
            horizontalLineTo(15.8f)
            moveTo(8.2f, 15.5f)
            horizontalLineTo(13.2f)
        }
    }

    val PhotoLibrary: ImageVector by lazy {
        thinIcon("PhotoLibrary") {
            moveTo(5.5f, 7.5f)
            horizontalLineTo(16.5f)
            verticalLineTo(18.5f)
            horizontalLineTo(5.5f)
            close()
            moveTo(8f, 5.5f)
            horizontalLineTo(18.5f)
            verticalLineTo(16f)
            moveTo(8f, 14.5f)
            lineTo(10.2f, 12f)
            lineTo(11.8f, 13.8f)
            lineTo(14.2f, 10.8f)
            lineTo(16.5f, 14.5f)
            close()
        }
    }

    val Refresh: ImageVector by lazy {
        thinIcon("Refresh") {
            moveTo(19f, 12f)
            arcTo(7f, 7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16.95f, 7.05f)
            moveTo(17.5f, 4.5f)
            verticalLineTo(7.5f)
            horizontalLineTo(14.5f)
        }
    }

    val Lock: ImageVector by lazy {
        thinIcon("Lock") {
            // Shackle
            moveTo(8.5f, 10.5f)
            verticalLineTo(7.8f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.5f, 7.8f)
            verticalLineTo(10.5f)
            // Body
            moveTo(6.5f, 10.5f)
            horizontalLineTo(17.5f)
            verticalLineTo(19f)
            horizontalLineTo(6.5f)
            close()
        }
    }

    val Public: ImageVector by lazy {
        thinIcon("Public") {
            moveTo(19.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.5f, 12f)
            moveTo(4.8f, 12f)
            horizontalLineTo(19.2f)
            moveTo(12f, 4.5f)
            curveTo(14.5f, 7f, 14.5f, 17f, 12f, 19.5f)
            moveTo(12f, 4.5f)
            curveTo(9.5f, 7f, 9.5f, 17f, 12f, 19.5f)
        }
    }

    val Share: ImageVector by lazy {
        thinIcon("Share") {
            moveTo(12f, 4.5f)
            verticalLineTo(14.5f)
            moveTo(8.5f, 8f)
            lineTo(12f, 4.5f)
            lineTo(15.5f, 8f)
            moveTo(6f, 12.5f)
            verticalLineTo(19f)
            horizontalLineTo(18f)
            verticalLineTo(12.5f)
        }
    }

    val DarkMode: ImageVector by lazy {
        thinIcon("DarkMode") {
            moveTo(18.5f, 14.5f)
            arcTo(6.8f, 6.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.5f, 5.2f)
            arcTo(5.3f, 5.3f, 0f, isMoreThanHalf = false, isPositiveArc = false, 18.5f, 14.5f)
            close()
        }
    }

    val LightMode: ImageVector by lazy {
        thinIcon("LightMode") {
            moveTo(16f, 12f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8f, 12f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16f, 12f)
            moveTo(12f, 4f)
            verticalLineTo(5.8f)
            moveTo(12f, 18.2f)
            verticalLineTo(20f)
            moveTo(4f, 12f)
            horizontalLineTo(5.8f)
            moveTo(18.2f, 12f)
            horizontalLineTo(20f)
            moveTo(6.3f, 6.3f)
            lineTo(7.6f, 7.6f)
            moveTo(16.4f, 16.4f)
            lineTo(17.7f, 17.7f)
            moveTo(17.7f, 6.3f)
            lineTo(16.4f, 7.6f)
            moveTo(7.6f, 16.4f)
            lineTo(6.3f, 17.7f)
        }
    }

    val ExitToApp: ImageVector by lazy {
        thinIcon("ExitToApp", autoMirror = true) {
            moveTo(10f, 5.5f)
            horizontalLineTo(5.5f)
            verticalLineTo(18.5f)
            horizontalLineTo(10f)
            moveTo(14.5f, 8.5f)
            lineTo(18.5f, 12f)
            lineTo(14.5f, 15.5f)
            moveTo(18.5f, 12f)
            horizontalLineTo(9.5f)
        }
    }

    val StarOutline: ImageVector by lazy {
        thinIcon("StarOutline") {
            moveTo(12f, 4.5f)
            lineTo(14.3f, 9.2f)
            lineTo(19.5f, 9.9f)
            lineTo(15.7f, 13.5f)
            lineTo(16.6f, 18.7f)
            lineTo(12f, 16.2f)
            lineTo(7.4f, 18.7f)
            lineTo(8.3f, 13.5f)
            lineTo(4.5f, 9.9f)
            lineTo(9.7f, 9.2f)
            close()
        }
    }

    val StarFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "StarFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4.5f)
                lineTo(14.3f, 9.2f)
                lineTo(19.5f, 9.9f)
                lineTo(15.7f, 13.5f)
                lineTo(16.6f, 18.7f)
                lineTo(12f, 16.2f)
                lineTo(7.4f, 18.7f)
                lineTo(8.3f, 13.5f)
                lineTo(4.5f, 9.9f)
                lineTo(9.7f, 9.2f)
                close()
            }
        }.build()
    }

    val ArrowUp: ImageVector by lazy {
        thinIcon("ArrowUp") {
            moveTo(6.5f, 14.5f)
            lineTo(12f, 9f)
            lineTo(17.5f, 14.5f)
        }
    }

    val ArrowDown: ImageVector by lazy {
        thinIcon("ArrowDown") {
            moveTo(6.5f, 9.5f)
            lineTo(12f, 15f)
            lineTo(17.5f, 9.5f)
        }
    }

    val History: ImageVector by lazy {
        thinIcon("History") {
            moveTo(19.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.5f, 12f)
            moveTo(12f, 8.2f)
            verticalLineTo(12f)
            lineTo(15.2f, 14.2f)
        }
    }

    val MenuBook: ImageVector by lazy {
        thinIcon("MenuBook") {
            moveTo(4.5f, 6.5f)
            curveTo(7f, 5.5f, 10f, 5.8f, 12f, 7.2f)
            verticalLineTo(18.5f)
            curveTo(10f, 17.2f, 7f, 17f, 4.5f, 18f)
            close()
            moveTo(19.5f, 6.5f)
            curveTo(17f, 5.5f, 14f, 5.8f, 12f, 7.2f)
            verticalLineTo(18.5f)
            curveTo(14f, 17.2f, 17f, 17f, 19.5f, 18f)
            close()
        }
    }

    val Radar: ImageVector by lazy {
        thinIcon("Radar") {
            moveTo(12f, 12f)
            lineTo(18.2f, 7.4f)
            moveTo(12f, 5.2f)
            arcTo(6.8f, 6.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 18.8f)
            arcTo(6.8f, 6.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 5.2f)
            moveTo(12f, 8.2f)
            arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 15.8f)
            arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 8.2f)
        }
    }

    val Code: ImageVector by lazy {
        thinIcon("Code") {
            moveTo(8.2f, 7.2f)
            lineTo(4.2f, 12f)
            lineTo(8.2f, 16.8f)
            moveTo(15.8f, 7.2f)
            lineTo(19.8f, 12f)
            lineTo(15.8f, 16.8f)
            moveTo(13.4f, 6.4f)
            lineTo(10.6f, 17.6f)
        }
    }

    val Script: ImageVector by lazy {
        thinIcon("Script") {
            moveTo(7.2f, 4.4f)
            lineTo(14.2f, 4.4f)
            lineTo(17.6f, 7.8f)
            lineTo(17.6f, 19.6f)
            lineTo(7.2f, 19.6f)
            close()
            moveTo(14.2f, 4.4f)
            lineTo(14.2f, 7.8f)
            lineTo(17.6f, 7.8f)
            moveTo(9.4f, 11.2f)
            lineTo(14.8f, 11.2f)
            moveTo(9.4f, 14.2f)
            lineTo(14.8f, 14.2f)
            moveTo(9.4f, 17.2f)
            lineTo(12.6f, 17.2f)
        }
    }

    val Cookie: ImageVector by lazy {
        thinIcon("Cookie") {
            moveTo(12f, 4.4f)
            arcTo(7.6f, 7.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 19.6f)
            arcTo(7.6f, 7.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 4.4f)
            moveTo(9.2f, 10.2f)
            lineTo(9.2f, 10.3f)
            moveTo(13.8f, 9.4f)
            lineTo(13.8f, 9.5f)
            moveTo(11.4f, 13.6f)
            lineTo(11.4f, 13.7f)
            moveTo(15.2f, 13.2f)
            lineTo(15.2f, 13.3f)
        }
    }

    val Capture: ImageVector by lazy {
        thinIcon("Capture") {
            moveTo(5f, 8f)
            horizontalLineTo(19f)
            moveTo(5f, 12f)
            horizontalLineTo(19f)
            moveTo(5f, 16f)
            horizontalLineTo(14f)
            moveTo(16.5f, 15.2f)
            lineTo(19.2f, 17.9f)
        }
    }

    val Play: ImageVector by lazy {
        thinIcon("Play") {
            moveTo(8.5f, 6.5f)
            lineTo(17.5f, 12f)
            lineTo(8.5f, 17.5f)
            close()
        }
    }

    val Audio: ImageVector by lazy {
        thinIcon("Audio") {
            moveTo(9f, 17.5f)
            arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9f, 13.1f)
            arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9f, 17.5f)
            moveTo(11.2f, 15.3f)
            verticalLineTo(6.5f)
            lineTo(18f, 5f)
            verticalLineTo(13.6f)
            moveTo(18f, 15.8f)
            arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 18f, 11.4f)
            arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 18f, 15.8f)
        }
    }

    val Fullscreen: ImageVector by lazy {
        thinIcon("Fullscreen") {
            moveTo(5f, 9.5f)
            verticalLineTo(5f)
            horizontalLineTo(9.5f)
            moveTo(14.5f, 5f)
            horizontalLineTo(19f)
            verticalLineTo(9.5f)
            moveTo(19f, 14.5f)
            verticalLineTo(19f)
            horizontalLineTo(14.5f)
            moveTo(9.5f, 19f)
            horizontalLineTo(5f)
            verticalLineTo(14.5f)
        }
    }

    val FullscreenExit: ImageVector by lazy {
        thinIcon("FullscreenExit") {
            moveTo(9.5f, 5f)
            verticalLineTo(9.5f)
            horizontalLineTo(5f)
            moveTo(19f, 9.5f)
            horizontalLineTo(14.5f)
            verticalLineTo(5f)
            moveTo(14.5f, 19f)
            verticalLineTo(14.5f)
            horizontalLineTo(19f)
            moveTo(5f, 14.5f)
            horizontalLineTo(9.5f)
            verticalLineTo(19f)
        }
    }

    val Computer: ImageVector by lazy {
        thinIcon("Computer") {
            moveTo(4.5f, 6f)
            horizontalLineTo(19.5f)
            verticalLineTo(15.5f)
            horizontalLineTo(4.5f)
            close()
            moveTo(9f, 18.5f)
            horizontalLineTo(15f)
            moveTo(12f, 15.5f)
            verticalLineTo(18.5f)
        }
    }

    val PhoneAndroid: ImageVector by lazy {
        thinIcon("PhoneAndroid") {
            moveTo(7.5f, 4.5f)
            horizontalLineTo(16.5f)
            verticalLineTo(19.5f)
            horizontalLineTo(7.5f)
            close()
            moveTo(11f, 17f)
            horizontalLineTo(13f)
        }
    }

    val Download: ImageVector by lazy {
        thinIcon("Download") {
            moveTo(12f, 4.5f)
            verticalLineTo(15f)
            moveTo(8.5f, 11.5f)
            lineTo(12f, 15f)
            lineTo(15.5f, 11.5f)
            moveTo(5.5f, 18.5f)
            horizontalLineTo(18.5f)
        }
    }

    val Shield: ImageVector by lazy {
        thinIcon("Shield") {
            moveTo(12f, 4.5f)
            lineTo(18.5f, 7f)
            verticalLineTo(12f)
            curveTo(18.5f, 15.8f, 15.6f, 18.4f, 12f, 19.5f)
            curveTo(8.4f, 18.4f, 5.5f, 15.8f, 5.5f, 12f)
            verticalLineTo(7f)
            close()
        }
    }

    val Settings: ImageVector by lazy {
        thinIcon("Settings") {
            // Standard hex-nut / gear outer silhouette + center hole
            moveTo(12f, 4f)
            lineTo(14f, 4f)
            lineTo(14.6f, 6.1f)
            lineTo(16.4f, 6.8f)
            lineTo(18.2f, 5.7f)
            lineTo(19.6f, 7.1f)
            lineTo(18.5f, 8.9f)
            lineTo(19.2f, 10.7f)
            lineTo(21.2f, 11.3f)
            lineTo(21.2f, 12.7f)
            lineTo(19.2f, 13.3f)
            lineTo(18.5f, 15.1f)
            lineTo(19.6f, 16.9f)
            lineTo(18.2f, 18.3f)
            lineTo(16.4f, 17.2f)
            lineTo(14.6f, 17.9f)
            lineTo(14f, 20f)
            lineTo(10f, 20f)
            lineTo(9.4f, 17.9f)
            lineTo(7.6f, 17.2f)
            lineTo(5.8f, 18.3f)
            lineTo(4.4f, 16.9f)
            lineTo(5.5f, 15.1f)
            lineTo(4.8f, 13.3f)
            lineTo(2.8f, 12.7f)
            lineTo(2.8f, 11.3f)
            lineTo(4.8f, 10.7f)
            lineTo(5.5f, 8.9f)
            lineTo(4.4f, 7.1f)
            lineTo(5.8f, 5.7f)
            lineTo(7.6f, 6.8f)
            lineTo(9.4f, 6.1f)
            lineTo(10f, 4f)
            close()
            // Center hole
            moveTo(14.8f, 12f)
            arcTo(2.8f, 2.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.2f, 12f)
            arcTo(2.8f, 2.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 14.8f, 12f)
        }
    }

    val Delete: ImageVector by lazy {
        thinIcon("Delete") {
            moveTo(5.5f, 7f)
            horizontalLineTo(18.5f)
            moveTo(9.5f, 7f)
            verticalLineTo(5f)
            horizontalLineTo(14.5f)
            verticalLineTo(7f)
            moveTo(7.5f, 7f)
            lineTo(8.3f, 19f)
            horizontalLineTo(15.7f)
            lineTo(16.5f, 7f)
            moveTo(10.5f, 10.5f)
            verticalLineTo(16f)
            moveTo(13.5f, 10.5f)
            verticalLineTo(16f)
        }
    }

    val Info: ImageVector by lazy {
        thinIcon("Info") {
            moveTo(19.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.5f, 12f)
            moveTo(12f, 11f)
            verticalLineTo(16f)
            moveTo(12f, 8.2f)
            verticalLineTo(8.5f)
        }
    }

    val VisibilityOff: ImageVector by lazy {
        thinIcon("VisibilityOff") {
            moveTo(4.5f, 4.5f)
            lineTo(19.5f, 19.5f)
            moveTo(6.5f, 8.8f)
            curveTo(5.1f, 9.9f, 4.2f, 11.2f, 3.8f, 12f)
            curveTo(5.2f, 14.8f, 8.2f, 17f, 12f, 17f)
            curveTo(13.2f, 17f, 14.3f, 16.7f, 15.3f, 16.3f)
            moveTo(9.5f, 7.3f)
            curveTo(10.3f, 7.1f, 11.1f, 7f, 12f, 7f)
            curveTo(15.8f, 7f, 18.8f, 9.2f, 20.2f, 12f)
            curveTo(19.7f, 12.9f, 19f, 13.8f, 18.1f, 14.6f)
        }
    }
}
