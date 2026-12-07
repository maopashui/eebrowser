package com.ee.browser.ui.util

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.core.content.ContextCompat

object UiFeedback {
    fun toast(context: Context, message: String, long: Boolean = false) {
        if (message.isBlank()) return
        Toast.makeText(
            context.applicationContext,
            message,
            if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
        ).show()
    }

    fun copyText(context: Context, text: String, toastMessage: String? = null): Boolean {
        if (text.isBlank()) return false
        val cm = ContextCompat.getSystemService(context, ClipboardManager::class.java) ?: return false
        cm.setPrimaryClip(ClipData.newPlainText("ee", text))
        if (!toastMessage.isNullOrBlank()) toast(context, toastMessage)
        return true
    }

    fun shareText(
        context: Context,
        text: String,
        title: String = "",
        chooserTitle: String? = null,
    ): Boolean {
        if (text.isBlank()) return false
        val cleanTitle = title.trim()
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            addCategory(Intent.CATEGORY_DEFAULT)
            putExtra(Intent.EXTRA_TEXT, text)
            if (cleanTitle.isNotBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, cleanTitle)
            }
            clipData = ClipData.newPlainText(cleanTitle.ifBlank { text }, text)
        }
        // Put EXTRA_TITLE on the chooser (not the SEND intent) to match prior behavior
        // and avoid sharesheet / window side-effects under edge-to-edge.
        val chooser = Intent.createChooser(send, chooserTitle).apply {
            if (cleanTitle.isNotBlank()) {
                putExtra(Intent.EXTRA_TITLE, cleanTitle)
            }
        }
        return startActivitySafely(context, chooser)
    }

    fun shareUrl(context: Context, url: String, title: String = "", chooserTitle: String? = null): Boolean {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return false
        val cleanTitle = title.trim()
        val body = if (cleanTitle.isNotBlank() && cleanTitle != cleanUrl) {
            "$cleanTitle\n$cleanUrl"
        } else {
            cleanUrl
        }
        return shareText(context, body, cleanTitle, chooserTitle)
    }

    /**
     * Starts [intent] on the hosting [Activity] when available so we never need
     * [Intent.FLAG_ACTIVITY_NEW_TASK] (which under edge-to-edge can shove the status bar).
     */
    fun startActivitySafely(context: Context, intent: Intent): Boolean {
        return runCatching {
            val activity = context.findActivity()
            if (activity != null) {
                activity.startActivity(intent)
            } else {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            true
        }.getOrDefault(false)
    }

    fun startChooser(context: Context, target: Intent, title: CharSequence?): Boolean {
        // Never stamp NEW_TASK onto the target intent; only the chooser may need it
        // when no Activity is available (handled inside startActivitySafely).
        return startActivitySafely(context, Intent.createChooser(target, title))
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
