package dev.dyna.kinling

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import dev.dyna.kinling.audio.PcmPlayer
import dev.dyna.kinling.ui.KinlingRoot

class MainActivity : ComponentActivity() {
    private val player = PcmPlayer()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContent { KinlingRoot((application as KinlingApp).store, player) }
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
