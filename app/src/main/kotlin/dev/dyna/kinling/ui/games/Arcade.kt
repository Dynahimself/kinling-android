package dev.dyna.kinling.ui.games

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.runtime.*
import androidx.compose.ui.platform.*
import androidx.core.view.*
import dev.dyna.kinling.net.Connection
import dev.dyna.kinling.ui.Family
import dev.dyna.nullblock.*
import dev.dyna.nullblock.ui.NullBlockRoot
import dev.dyna.nullblock.ui.Tab as ArcadePage

/** The app's one puzzle arcade, handed down from the activity. */
internal val LocalArcade = staticCompositionLocalOf<ArcadeHost> { error("Nobody built an arcade") }

/** Keeps the arcade awake for as long as this is on screen. Its last guest turns off every clock and sound. */
@Composable
internal fun rememberArcade(): ArcadeHost {
    val host = LocalArcade.current
    DisposableEffect(host) {
        host.enter()
        onDispose { host.leave() }
    }
    return host
}

/** Everything the games may know about this family, and everything they may do for it. */
internal fun Family.bridge() = ArcadeBridge(
    theme = { store.theme },
    coins = { coins },
    full = { jarFull },
    online = { connection == Connection.Live },
    household = { store.nursery?.householdName ?: session.householdName },
    onRunCompleted = ::earnArcade,
    onBackToHub = { enterHub() },
    onOpenSettings = ::tuneArcade,
)

/** The door stays open for the whole visit: a run may end while its board is already leaving the screen. */
@Composable
internal fun OpenDoor(home: Family) {
    val host = LocalArcade.current
    DisposableEffect(host, home) {
        val bridge = home.bridge()
        host.bridge = bridge
        onDispose { if (host.bridge === bridge) host.bridge = null }
    }
}

/** The puzzles take the whole window, from edge to edge, and leave it as they found it. */
@Composable
internal fun Arcade(home: Family, page: ArcadePage) {
    val host = rememberArcade()
    val view = LocalView.current
    val across = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val bars = remember(view) { (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) } }
    // A dark skin may have turned the clock and the battery white. Kinling is always bright. Only leaving may undo it:
    // the skin sets them once, so whatever a turned phone or a resized window took back would stay lost.
    DisposableEffect(bars) {
        onDispose {
            bars?.isAppearanceLightStatusBars = true
            bars?.isAppearanceLightNavigationBars = true
        }
    }
    DisposableEffect(bars, across) {
        if (bars == null || !across) return@DisposableEffect onDispose {}
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
    val bridge = remember(host, home) { home.bridge() }
    NullBlockRoot(host.graph, page, bridge = bridge)
}
