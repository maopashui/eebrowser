# EE Browser release shrink rules.

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-dontwarn androidx.room.paging.**

# Enum / converters used by Room
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.ee.browser.data.db.** { *; }

# DataStore / Kotlin metadata
-dontwarn kotlinx.coroutines.**

# WebView / Chromium bindings (defensive)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class com.ee.browser.core.webview.VideoNavHelper$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class com.ee.browser.feature.adblock.ElementMarkHelper$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class com.ee.browser.feature.pagemode.PageTextModeController$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}

# AdblockAndroid / JNI
-keep class io.github.edsuns.** { *; }
-keep class io.github.edsuns.adblockclient.** { *; }
-dontwarn org.jetbrains.anko.**
-dontwarn timber.log.**

# ML Kit barcode scanning
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class com.google.android.gms.internal.mlkit_vision_barcode.** { *; }
