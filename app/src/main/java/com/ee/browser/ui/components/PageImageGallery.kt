package com.ee.browser.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.webkit.CookieManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun PageImageGallery(
    urls: List<String>,
    userAgent: String,
    referer: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val str = LocalEeStrings.current
    val pagerState = rememberPagerState(pageCount = { urls.size })
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {},
            ),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            GalleryPage(
                url = urls[page],
                userAgent = userAgent,
                referer = referer,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            BrowserIconButton(
                imageVector = EeIcons.Close,
                contentDescription = str.close,
                onClick = onClose,
                tint = Color.White,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            Text(
                text = str.imageModeCount(pagerState.currentPage + 1, urls.size),
                style = EeTypography.labelLarge.copy(color = Color.White),
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun GalleryPage(
    url: String,
    userAgent: String,
    referer: String,
) {
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url, userAgent, referer) {
        failed = false
        bitmap = withContext(Dispatchers.IO) {
            loadBitmap(url, userAgent, referer)
        }
        if (bitmap == null) failed = true
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val image = bitmap
        when {
            image != null -> Image(
                bitmap = image.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
            failed -> Text(
                text = url,
                style = EeTypography.bodyMedium.copy(color = EeColor.TextMuted),
                modifier = Modifier.padding(24.dp),
            )
            else -> CircularProgressIndicator(color = Color.White)
        }
    }
}

private fun loadBitmap(url: String, userAgent: String, referer: String): Bitmap? {
    if (url.startsWith("data:image")) {
        return decodeDataUri(url)
    }
    if (!url.startsWith("http://") && !url.startsWith("https://")) return null
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = true
        connectTimeout = 12_000
        readTimeout = 15_000
        setRequestProperty("User-Agent", userAgent)
        if (referer.isNotBlank()) setRequestProperty("Referer", referer)
        CookieManager.getInstance().getCookie(url)?.let { cookie ->
            setRequestProperty("Cookie", cookie)
        }
    }
    return try {
        connection.inputStream.use { input ->
            decodeSampled(input.readBytes())
        }
    } catch (_: Exception) {
        null
    } finally {
        connection.disconnect()
    }
}

private fun decodeDataUri(url: String): Bitmap? {
    val comma = url.indexOf(',')
    if (comma < 0) return null
    val payload = url.substring(comma + 1)
    val bytes = runCatching {
        android.util.Base64.decode(payload, android.util.Base64.DEFAULT)
    }.getOrNull() ?: return null
    return decodeSampled(bytes)
}

private fun decodeSampled(bytes: ByteArray): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    val maxSide = 2048
    var width = bounds.outWidth
    var height = bounds.outHeight
    while (width / sample > maxSide || height / sample > maxSide) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}
