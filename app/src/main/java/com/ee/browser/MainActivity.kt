package com.ee.browser

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.ee.browser.ui.pages.BrowserScreen
import com.ee.browser.ui.theme.EeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EeTheme {
                BrowserScreen(modifier = Modifier.fillMaxSize())
            }
        }
    }
}
