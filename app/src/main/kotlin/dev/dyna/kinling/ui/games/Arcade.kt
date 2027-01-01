package dev.dyna.kinling.ui.games

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.runtime.*
import androidx.compose.ui.platform.*
import androidx.core.view.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.net.Connection
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.LocalOverhead
import dev.dyna.kinling.ui.theme.LocalPalette
import dev.dyna.nullblock.*
import dev.dyna.nullblock.ui.NullBlockRoot
import dev.dyna.nullblock.ui.stats.*
import dev.dyna.nullblock.ui.theme.palette
import dev.dyna.nullblock.ui.theme.worn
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
    kid = { selected?.name },
    onRunCompleted = ::earnArcade,
    onBackToHub = ::enterHub,
    onTurn = ::turned,
    onOpenSettings = ::tuneArcade,
    onOpenJar = {
        error = null
        panel = Panel.Coins
        sound(Cue.Drop)
    },
    onVisitNursery = {
        bringHome()
        sound(Cue.Drop)
    },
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

/** What the lab was looking at. It outlives every visit to another tab. */
internal class Labs {
    val block = LabState()
    val crystal = CrystalLabState()
    val words = WordLabState()
}

/**
 * The puzzles in the Games tab, between the tabs of the house. [covered] while something of the house lies over them, and
 * then no clock runs. With [edge] their own ground reaches up to the edge of the window, and the clock is read on it.
 */
@Composable
internal fun Arcade(home: Family, page: ArcadePage, labs: Labs, covered: Boolean, edge: Boolean) {
    val host = rememberArcade()
    val view = LocalView.current
    val across = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val bars = remember(view) { (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) } }
    // A board across a phone needs every line of it.
    DisposableEffect(bars, across) {
        if (bars == null || !across) return@DisposableEffect onDispose {}
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
    // The puzzles may wear a skin of their own, light or dark. KinlingTheme turns the icons.
    val settings by host.graph.settings.settings.collectAsState()
    val dark = !settings.theme.worn(home.store.theme).palette.isLight
    // A sheet of the house dims them with the house's own shade: to night in a dark one, hardly in a bright one.
    val night = LocalPalette.current.isDark
    val overhead = LocalOverhead.current
    DisposableEffect(overhead, dark, edge, covered, night) {
        overhead.dark = (dark || covered && night).takeIf { edge }
        onDispose { overhead.dark = null }
    }
    val bridge = remember(host, home) { home.bridge() }
    NullBlockRoot(host.graph, page, labs.block, labs.crystal, labs.words, bridge, covered)
}
