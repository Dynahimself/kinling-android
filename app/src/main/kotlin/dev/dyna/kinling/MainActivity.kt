package dev.dyna.kinling

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import dev.dyna.kinling.audio.PcmPlayer
import dev.dyna.kinling.ui.KinlingRoot

class MainActivity : ComponentActivity() {
    private var kidLink by mutableStateOf<String?>(null)
    private val player = PcmPlayer()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        kidLink = intent.getStringExtra("kid")
        setContent {
            KinlingRoot((application as KinlingApp).store, player, kidLink) {
                kidLink = null
                intent.removeExtra("kid")
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        kidLink = intent.getStringExtra("kid")
    }

    override fun onPause() {
        player.silence()
        super.onPause()
    }

    override fun onDestroy() {
        player.close()
        super.onDestroy()
    }
}
