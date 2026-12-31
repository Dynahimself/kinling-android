package dev.dyna.kinling.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.dyna.kinling.Host
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.*
import dev.dyna.kinling.data.KinlingStore
import dev.dyna.kinling.net.*
import dev.dyna.kinling.notify.CareNotifier
import dev.dyna.kinling.ui.adopt.AdoptScreen
import dev.dyna.kinling.ui.connect.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import dev.dyna.kinling.data.Catalog
import dev.dyna.kinling.ui.games.*
import dev.dyna.kinling.ui.nursery.*
import dev.dyna.kinling.ui.scrapbook.*
import dev.dyna.kinling.ui.settings.*
import dev.dyna.kinling.widget.Widgets
import dev.dyna.nullblock.ArcadeHost
import dev.dyna.nullblock.ui.theme.LocalHouse

internal enum class Tab {
    Nursery,
    Games,
    Scrapbook,
    Settings,
}

/** How long a phone keeps listening after the nursery is closed. */
private const val LINGER = 10 * 60_000L

@Composable
fun KinlingRoot(store: KinlingStore, player: PcmPlayer, arcade: ArcadeHost, link: String? = null, consumed: () -> Unit = {}) {
    val context = LocalContext.current
    val sound: (Cue) -> Unit = { if (store.sound) player.play(it) }
    LaunchedEffect(store.widget, store.theme, store.session?.token) {
        Widgets.publish(context, store)
    }
    LaunchedEffect(store.session?.token, store.alerts) { Widgets.schedule(context, store) }
    LaunchedEffect(Unit) {
        // Collected rather than composed, because nothing is composed while another app is in front.
        snapshotFlow { listOf(store.session?.token, store.nursery, store.alerts, store.quietHours, store.muted) }
            .collect { CareNotifier.family(context, store) }
    }
    KinlingTheme(store.theme) {
        CompositionLocalProvider(LocalMotion provides store.motion, LocalArcade provides arcade, LocalHouse provides store.theme) {
            Page(framed = store.session == null, inset = store.session == null) {
                val session = store.session
                if (session == null) Connect(store, sound)
                else key(session.token, store.server) {
                    val scope = rememberCoroutineScope()
                    val home = remember { Family(store,session,scope,Catalog.bundled(context),sound=sound) }
                    val lifecycle = LocalLifecycleOwner.current.lifecycle
                    val socket = remember { KinlingSocketClient(store.server, session.token) }
                    LaunchedEffect(lifecycle) {
                        launch(start=CoroutineStart.UNDISPATCHED) { socket.events.collect(home::event) }
                        launch {
                            socket.state.collect {
                                home.connection = it
                                if (it == Connection.Unauthorized && home.active) store.signOut()
                            }
                        }
                        var live: Job? = null
                        lifecycle.currentStateFlow.map { it.isAtLeast(Lifecycle.State.RESUMED) }.distinctUntilChanged().collectLatest { here ->
                            home.away = !here
                            socket.resting = !here
                            if (here) {
                                // Always a new connection. The old one may have died in our pocket.
                                live?.cancelAndJoin()
                                home.refresh()
                                live = this@LaunchedEffect.launch { socket.run() }
                                try {
                                    home.catalog = Catalog.decode(home.api.catalog(),home.catalog)
                                } catch (e: ApiError) {
                                    if (e.status == 401) home.fail(e)
                                }
                            } else if (!Host.waydroid) {
                                // Long enough to notice a co-parent helping. After that the half-hourly check takes over.
                                withContext(Dispatchers.Main) { delay(LINGER) }
                                live?.cancel()
                            }
                        }
                    }
                    LaunchedEffect(link,store.nursery,home.busy) {
                        if (link != null && store.nursery != null && !home.busy) {
                            home.adopting = false
                            home.navigate(Tab.Nursery)
                            home.choose(link)
                            consumed()
                        }
                    }
                    OpenDoor(home)
                    Household(home, player::silence)
                }
            }
        }
    }
}

@Composable
internal fun Household(home: Family, silence: () -> Unit = {}, time: Daylight = roomLight()) {
    val tab = home.tab
    val kid = home.selected
    BackHandler(!home.adopting && tab != Tab.Nursery) { home.back() }
    home.arcade?.let { page ->
        // Nothing of the house is composed meanwhile, so nothing of it draws.
        Arcade(home, page)
        return
    }
    val inside = Modifier.fillMaxSize().safeDrawingPadding().imePadding()
    if (home.adopting) {
        Box(inside, contentAlignment = Alignment.Center) {
            AdoptScreen(home.busy,home.error,{
                home.adopting = false
                home.error = null
            },home.catalog::nature,home::adopt)
        }
        return
    }
    BoxWithConstraints(inside) {
        val wide = Host.wide(maxWidth.value,maxHeight.value)
        val covered = home.panel != null || home.game != null || home.celebration != null
        Box(if(covered) Modifier.clearAndSetSemantics {} else Modifier) {
            Shell(tab,{
                home.navigate(it)
                home.sound(Cue.Drop)
            }) { split ->
                when {
                    tab == Tab.Settings -> Settings(home, split, silence, time)
                    tab == Tab.Games -> GamesHub(home, kid, split)
                    kid == null -> ScrollPage {
                        Kinling(Portrait(Species.bunny, stage = Stage.egg), Modifier.size(200.dp))
                        Text(home.session.householdName,style=type.headlineMedium,textAlign=TextAlign.Center)
                        Feedback(home.syncError)
                        if (home.store.nursery == null) {
                            if (home.syncError == null) Text("Opening the nursery…")
                            else Continue("Try again") { home.refresh() }
                        } else {
                            Text("A little nest is waiting for your first Kinling.",style=type.bodyLarge,textAlign=TextAlign.Center)
                            Continue("Adopt a Kinling") { home.error = null; home.adopting = true }
                        }
                    }
                    else -> key(kid.id) {
                        if (tab == Tab.Nursery) NurseryScreen(home,kid,split,time,covered)
                        else Scrapbook(home,kid,split)
                    }
                }
            }
        }
        if (kid != null) key(kid.id) {
            NurseryOverlay(home,kid,wide)
        } else if (home.panel == Panel.Coins) CoinJarSheet(home, wide)
    }
}

@Composable
internal fun Shell(tab: Tab, navigate: (Tab) -> Unit, content: @Composable (Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = Host.wide(maxWidth.value, maxHeight.value)
        if (wide) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.width(112.dp)
                        .fillMaxHeight()
                        .background(palette.card)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 7.dp, vertical = 15.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    Text("Kinling", style = type.titleLarge, color = palette.primary)
                    for (item in Tab.entries) NavItem(item, tab, Modifier.fillMaxWidth(), navigate)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { content(true) }
            }
        } else {
            // Four names in a row, on a small phone or in large print.
            val tight = maxWidth.value / LocalDensity.current.fontScale < 350
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    content(false)
                }
                Row(
                    Modifier.fillMaxWidth().background(palette.card).padding(7.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    // Each gets the room its name needs, so large print still fits a small phone.
                    for (item in Tab.entries) NavItem(item, tab, Modifier.weight(item.name.length + 4f), navigate, tight)
                }
            }
        }
    }
}

@Composable
private fun NavItem(item: Tab, tab: Tab, mod: Modifier, choose: (Tab) -> Unit, tight: Boolean = false) {
    val p = palette
    val brush = remember(p) { Sketch(p) }
    Column(
        mod.clip(RoundedCornerShape(21.dp))
            .background(if (item == tab) p.sage else p.card)
            .semantics { selected = item == tab }
            .clickable(role = Role.Tab) { choose(item) }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(31.dp)) {
            with(brush) {
                c = drawContext.canvas.nativeCanvas
                at(size.width / 2, size.height / 2, size.width / 44) {
                    when (item) {
                        Tab.Nursery -> {
                            shape("M-14,0 L0,-13 L14,0 V15 H-14Z", butter, rim, 2.5f)
                            stroke("M-18,0 L0,-16 L18,0", rim, 8f)
                            stroke("M-18,0 L0,-16 L18,0", P.coral, 4f)
                            heart(0f, 5f, .61f, P.coral)
                        }
                        Tab.Games -> doodle("arcade")
                        Tab.Scrapbook -> {
                            box(-15f, -16f, 30f, 34f, 5f, sky, rim, 2.5f)
                            dash(-8f, -15f, -8f, 17f, rim, 2f)
                            star(3f, -2f, .62f, P.lemon, 10f, rim)
                        }
                        Tab.Settings -> {
                            daisy(0f, 0f, 1f, rose)
                            oval(0f, 0f, 6f, 6f, card, rim, 2f)
                        }
                    }
                }
            }
        }
        Text(item.name, style = if (tight) type.labelSmall else type.labelMedium, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
    }
}
