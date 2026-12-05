package com.ee.browser.feature.scan

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Size
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ee.browser.ui.components.BrowserIcon
import com.ee.browser.ui.components.BrowserIconButton
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTheme
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Full-screen camera scanner for QR codes and common barcodes.
 * Returns [EXTRA_RESULT] with the decoded payload on success.
 */
class BarcodeScanActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        enableEdgeToEdge()
        setContent {
            EeTheme {
                ScanScreen(
                    onClose = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                    onResult = { value ->
                        setResult(
                            RESULT_OK,
                            Intent().putExtra(EXTRA_RESULT, value),
                        )
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_RESULT = "scan_result"

        fun createIntent(context: Context): Intent =
            Intent(context, BarcodeScanActivity::class.java)
    }
}

@Composable
private fun ScanScreen(
    onClose: () -> Unit,
    onResult: (String) -> Unit,
) {
    val str = LocalEeStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnResult = rememberUpdatedState(onResult)
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val handled = remember { AtomicBoolean(false) }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build(),
        )
    }
    var bindError by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var torchAvailable by remember { mutableStateOf(false) }
    var decodingAlbum by remember { mutableStateOf(false) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    fun deliverResult(value: String) {
        if (handled.compareAndSet(false, true)) {
            latestOnResult.value(value)
        }
    }

    fun scanUri(uri: Uri) {
        if (handled.get() || decodingAlbum) return
        decodingAlbum = true
        runCatching {
            InputImage.fromFilePath(context, uri)
        }.onSuccess { image ->
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val value = barcodes.firstNotNullOfOrNull { barcode ->
                        barcode.rawValue?.trim()?.takeIf { it.isNotEmpty() }
                    }
                    if (value != null) {
                        deliverResult(value)
                    } else {
                        Toast.makeText(context, str.scanNoCodeInImage, Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener {
                    Toast.makeText(context, str.scanNoCodeInImage, Toast.LENGTH_SHORT).show()
                }
                .addOnCompleteListener { decodingAlbum = false }
        }.onFailure {
            decodingAlbum = false
            Toast.makeText(context, str.scanNoCodeInImage, Toast.LENGTH_SHORT).show()
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) scanUri(uri)
    }

    LaunchedEffect(torchOn, camera) {
        val cam = camera ?: return@LaunchedEffect
        if (!cam.cameraInfo.hasFlashUnit()) return@LaunchedEffect
        runCatching { cam.cameraControl.enableTorch(torchOn) }
    }

    DisposableEffect(lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        val listener = Runnable {
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1280, 720),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    )
                    .build()
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .build()

                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    if (handled.get()) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val mediaImage = imageProxy.image
                    if (mediaImage == null) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val input = InputImage.fromMediaImage(
                        mediaImage,
                        imageProxy.imageInfo.rotationDegrees,
                    )
                    scanner.process(input)
                        .addOnSuccessListener { barcodes ->
                            val value = barcodes.firstNotNullOfOrNull { barcode ->
                                barcode.rawValue?.trim()?.takeIf { it.isNotEmpty() }
                            }
                            if (value != null) {
                                mainExecutor.execute { deliverResult(value) }
                            }
                        }
                        .addOnCompleteListener { imageProxy.close() }
                }

                cameraProvider.unbindAll()
                val bound = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
                camera = bound
                torchAvailable = bound.cameraInfo.hasFlashUnit()
                bindError = false
            }.onFailure {
                bindError = true
                camera = null
                torchAvailable = false
                Toast.makeText(context, str.scanUnavailable, Toast.LENGTH_SHORT).show()
            }
        }
        cameraProviderFuture.addListener(listener, mainExecutor)

        onDispose {
            runCatching {
                camera?.cameraControl?.enableTorch(false)
            }
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
            camera = null
            scanner.close()
            analysisExecutor.shutdown()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val frame = minOf(size.width, size.height) * 0.68f
            val left = (size.width - frame) / 2f
            val top = (size.height - frame) / 2f
            val scrim = Color.Black.copy(alpha = 0.45f)
            drawRect(scrim, size = ComposeSize(size.width, top))
            drawRect(
                scrim,
                topLeft = Offset(0f, top + frame),
                size = ComposeSize(size.width, size.height - top - frame),
            )
            drawRect(scrim, topLeft = Offset(0f, top), size = ComposeSize(left, frame))
            drawRect(
                scrim,
                topLeft = Offset(left + frame, top),
                size = ComposeSize(size.width - left - frame, frame),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.9f),
                topLeft = Offset(left, top),
                size = ComposeSize(frame, frame),
                cornerRadius = CornerRadius(18f, 18f),
                style = Stroke(width = 3f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = EeSpacing.Sm, vertical = EeSpacing.Sm),
        ) {
            BrowserIconButton(
                imageVector = EeIcons.Close,
                contentDescription = str.close,
                onClick = onClose,
                tint = Color.White,
                iconSize = 22.dp,
                hitSize = 44.dp,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = EeSpacing.Lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (bindError) str.scanUnavailable else str.scanHint,
                style = EeTypography.bodyMedium.copy(color = Color.White),
                modifier = Modifier.padding(horizontal = EeSpacing.Xl),
            )
            Spacer(modifier = Modifier.height(EeSpacing.Lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScanBottomAction(
                    icon = if (torchOn) EeIcons.FlashOn else EeIcons.FlashOff,
                    label = if (torchOn) str.scanTorchOn else str.scanTorchOff,
                    enabled = torchAvailable && !bindError,
                    highlighted = torchOn,
                    onClick = { torchOn = !torchOn },
                )
                ScanBottomAction(
                    icon = EeIcons.PhotoLibrary,
                    label = str.scanFromAlbum,
                    enabled = !decodingAlbum && !handled.get(),
                    onClick = {
                        pickImageLauncher.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly,
                            ),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun ScanBottomAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    highlighted: Boolean = false,
) {
    val tint = when {
        !enabled -> Color.White.copy(alpha = 0.35f)
        highlighted -> Color(0xFFFFD54F)
        else -> Color.White
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = EeSpacing.Md, vertical = EeSpacing.Sm),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = if (highlighted) 0.22f else 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            BrowserIcon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                size = 24.dp,
            )
        }
        Spacer(modifier = Modifier.height(EeSpacing.Xs))
        Text(
            text = label,
            style = EeTypography.labelSmall.copy(color = tint),
            modifier = Modifier.width(96.dp),
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
