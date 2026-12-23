package com.ee.browser

import android.app.Application
import io.github.edsuns.adfilter.AdFilter

class EeBrowserApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AdFilter.create(this)
    }
}
