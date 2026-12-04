package com.cleankets.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.cleankets.app.ui.CleanketsApp
import com.cleankets.app.ui.theme.CleanketsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate(): the compat library swaps the splash
        // theme for Theme.Cleankets once the first frame is ready.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            CleanketsTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CleanketsApp()
                }
            }
        }
    }
}
