package com.ee.browser.core.webview

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.webkit.PermissionRequest
import androidx.core.content.ContextCompat

/**
 * Maps WebView [PermissionRequest] capture resources to Android runtime permissions.
 */
object WebMediaPermissions {
    val captureResources: Set<String> = setOf(
        PermissionRequest.RESOURCE_VIDEO_CAPTURE,
        PermissionRequest.RESOURCE_AUDIO_CAPTURE,
    )

    fun requestedCapture(request: PermissionRequest): List<String> =
        request.resources.orEmpty().filter { it in captureResources }

    fun wantsCamera(resources: Collection<String>): Boolean =
        PermissionRequest.RESOURCE_VIDEO_CAPTURE in resources

    fun wantsMicrophone(resources: Collection<String>): Boolean =
        PermissionRequest.RESOURCE_AUDIO_CAPTURE in resources

    fun androidPermissionsFor(resources: Collection<String>): Array<String> = buildList {
        if (wantsCamera(resources)) add(Manifest.permission.CAMERA)
        if (wantsMicrophone(resources)) add(Manifest.permission.RECORD_AUDIO)
    }.toTypedArray()

    fun hasAndroidPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun grantableCapture(context: Context, resources: Collection<String>): List<String> =
        resources.filter { resource ->
            when (resource) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE ->
                    hasAndroidPermission(context, Manifest.permission.CAMERA)
                PermissionRequest.RESOURCE_AUDIO_CAPTURE ->
                    hasAndroidPermission(context, Manifest.permission.RECORD_AUDIO)
                else -> false
            }
        }

    fun otherGrantable(request: PermissionRequest): List<String> =
        request.resources.orEmpty().filter { resource ->
            resource == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
        }
}
