package dev.dyna.kinling

import android.content.*
import android.os.Bundle
import androidx.compose.runtime.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import dev.dyna.kinling.audio.PcmPlayer
import dev.dyna.kinling.notify.CareNotifier
import dev.dyna.kinling.ui.KinlingRoot

class MainActivity : ComponentActivity() {
    private var kidLink by mutableStateOf<String?>(null)
    private val player = PcmPlayer()
    private val store get() = (application as KinlingApp).store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        kidLink = intent.getStringExtra("kid")
        setContent {
            KinlingRoot(store, player, kidLink) {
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

    override fun onResume() {
        super.onResume()
        store.looking = true
    }

    override fun onPause() {
        player.silence()
        // Whatever is on screen now has been seen, so it won't knock as soon as the door closes.
        CareNotifier.family(this, store)
        store.looking = false
        super.onPause()
    }

    override fun onDestroy() {
        player.close()
        super.onDestroy()
    }

    companion object {
        /** Opens the nursery with this kid on the rug, from a widget or a notification. */
        fun visit(context: Context, kid: String?): Intent =
            Intent(context, MainActivity::class.java).putExtra("kid", kid)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
