package com.ee.browser.core.webview

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.webkit.WebChromeClient
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

/**
 * Builds / parses intents for WebView [WebChromeClient.onShowFileChooser]
 * (gallery, files, optional camera for image accepts).
 */
object WebFileUploadHelper {
    fun buildChooserIntent(
        context: Context,
        params: WebChromeClient.FileChooserParams,
    ): Pair<Intent, Uri?> {
        val contentIntent = runCatching { params.createIntent() }.getOrElse {
            Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
        }.apply {
            if (params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            if (type.isNullOrBlank()) {
                type = "*/*"
            }
        }

        var cameraOutput: Uri? = null
        val initialIntents = ArrayList<Intent>()
        if (shouldOfferCamera(context, params)) {
            val photoFile = File(
                File(context.cacheDir, "camera").apply { mkdirs() },
                "upload_${System.currentTimeMillis()}.jpg",
            )
            val outputUri = runCatching {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    photoFile,
                )
            }.getOrNull()
            if (outputUri != null) {
                cameraOutput = outputUri
                val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    putExtra(MediaStore.EXTRA_OUTPUT, outputUri)
                    addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                // Grant camera apps write access to our FileProvider URI.
                context.packageManager
                    .queryIntentActivities(cameraIntent, PackageManager.MATCH_DEFAULT_ONLY)
                    .forEach { info ->
                        context.grantUriPermission(
                            info.activityInfo.packageName,
                            outputUri,
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                if (params.isCaptureEnabled) {
                    // capture= attribute: prefer camera as the primary intent.
                    return Intent.createChooser(cameraIntent, null) to cameraOutput
                }
                initialIntents += cameraIntent
            }
        }

        val chooser = Intent.createChooser(contentIntent, null).apply {
            if (initialIntents.isNotEmpty()) {
                putExtra(Intent.EXTRA_INITIAL_INTENTS, initialIntents.toTypedArray())
            }
        }
        return chooser to cameraOutput
    }

    fun parseResult(
        resultCode: Int,
        data: Intent?,
        cameraOutputUri: Uri?,
    ): Array<Uri>? {
        if (resultCode != Activity.RESULT_OK) return null
        WebChromeClient.FileChooserParams.parseResult(resultCode, data)?.let { return it }
        data?.clipData?.let { clip ->
            if (clip.itemCount > 0) {
                return Array(clip.itemCount) { index -> clip.getItemAt(index).uri }
            }
        }
        data?.data?.let { return arrayOf(it) }
        // Camera apps often return RESULT_OK with empty data when EXTRA_OUTPUT was set.
        if (cameraOutputUri != null) {
            return arrayOf(cameraOutputUri)
        }
        return null
    }

    private fun shouldOfferCamera(
        context: Context,
        params: WebChromeClient.FileChooserParams,
    ): Boolean {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            return false
        }
        if (
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val types = params.acceptTypes?.filter { it.isNotBlank() }.orEmpty()
        if (types.isEmpty()) return params.isCaptureEnabled
        return types.any { type ->
            type == "*/*" ||
                type.equals("image/*", ignoreCase = true) ||
                type.startsWith("image/", ignoreCase = true)
        } || params.isCaptureEnabled
    }
}
