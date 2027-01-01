package dev.dyna.kinling

import android.content.*
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.compose.runtime.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import dev.dyna.kinling.audio.PcmPlayer
import dev.dyna.kinling.notify.CareNotifier
import dev.dyna.kinling.ui.KinlingRoot
import dev.dyna.kinling.ui.theme.palette

class MainActivity : ComponentActivity() {
    private var kidLink by mutableStateOf<String?>(null)
    private val player = PcmPlayer()
    private val store get() = (application as KinlingApp).store
    private val arcade get() = (application as KinlingApp).arcade

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The theme turns the icons of the bars to suit whatever it is wearing.
        enableEdgeToEdge()
        window.setBackgroundDrawable(ColorDrawable(store.theme.palette().paper.toArgb()))
        kidLink = intent.getStringExtra("kid")
        setContent {
            KinlingRoot(store, player, arcade, kidLink) {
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

    override fun onStart() {
        super.onStart()
        arcade.onStart()
    }

    override fun onResume() {
        super.onResume()
        store.looking = true
        arcade.onResume()
    }

    override fun onPause() {
        player.silence()
        arcade.onPause()
        // Whatever is on screen now has been seen, so it won't knock as soon as the door closes.
        CareNotifier.family(this, store)
        store.looking = false
        super.onPause()
    }

    override fun onStop() {
        arcade.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        player.close()
        if (isFinishing) arcade.onDestroy()
        super.onDestroy()
    }

    companion object {
        /** Opens the nursery with this kid on the rug, from a widget or a notification. */
        fun visit(context: Context, kid: String?): Intent =
            Intent(context, MainActivity::class.java).putExtra("kid", kid)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
