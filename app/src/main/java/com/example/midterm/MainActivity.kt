package com.example.midterm

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.midterm.ui.MainApp
import com.example.midterm.ui.theme.MidtermTheme
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val userAgent = "MidtermLandmarksApp/1.0 ($packageName)"
        val osmdroidConfig = Configuration.getInstance()

        // 1. Load SharedPreferences FIRST so default settings do not override custom properties
        osmdroidConfig.load(applicationContext, getSharedPreferences("osmdroid", Context.MODE_PRIVATE))

        // 2. Set custom User-Agent and headers AFTER load()
        osmdroidConfig.userAgentValue = userAgent
        osmdroidConfig.additionalHttpRequestProperties["User-Agent"] = userAgent
        osmdroidConfig.additionalHttpRequestProperties["Accept"] = "image/png,image/*;q=0.8,*/*;q=0.5"

        // 3. Set custom tile cache directory (preserves valid cached tiles across sessions)
        osmdroidConfig.osmdroidBasePath = File(cacheDir, "osmdroid")
        osmdroidConfig.osmdroidTileCache = File(osmdroidConfig.osmdroidBasePath, "tiles")

        // 4. Save configuration to SharedPreferences
        osmdroidConfig.save(applicationContext, getSharedPreferences("osmdroid", Context.MODE_PRIVATE))

        Log.d("OsmDroidConfig", "OsmDroid configured with User-Agent: $userAgent (tile cache preserved)")

        enableEdgeToEdge()
        setContent {
            MidtermTheme {
                MainApp()
            }
        }
    }
}
