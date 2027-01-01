package dev.dyna.kinling.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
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
    // Only what the home screen shows. Another room can be done up without bothering the launcher.
    LaunchedEffect(store.widget, store.theme, store.weather, store.widget?.let { store.decor(it.room) }, store.widgetStyle, store.vibe, store.session?.token) {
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
    val labs = remember(home) { Labs() }
    if (home.adopting) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
            AdoptScreen(home.busy,home.error,{
                home.adopting = false
                home.error = null
            },home.catalog::nature,home::adopt)
        }
        return
    }
    // The board or the lab, while Games is open on one.
    val page = home.arcade.takeIf { tab == Tab.Games }
    // The top belongs to the page. A puzzle's own ground reaches up under the clock.
    val inside = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
    BoxWithConstraints(inside) {
        val wide = Host.wide(maxWidth.value,maxHeight.value)
        val covered = home.panel != null || home.game != null || home.celebration != null
        Box(if(covered) Modifier.clearAndSetSemantics {} else Modifier) {
            Shell(tab,{
                home.navigate(it)
                home.sound(Cue.Drop)
            }, home.marks(LocalArcade.current), edge = page != null) { split ->
                when {
                    page != null -> Arcade(home, page, labs, covered, edge = !split)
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
            NurseryOverlay(home,kid,wide,time)
        } else if (home.panel == Panel.Coins) CoinJarSheet(home, wide)
    }
}

/** What a tab has to say from afar: how many letters wait on the fridge, whether a kid needs somebody, whether a run is paused. */
@Immutable
internal data class Marks(val notes: Int = 0, val care: Boolean = false, val paused: Boolean = false)

/**
 * Only what is out of sight is worth a mark, so a tab says nothing about itself while it is open, except in the nursery
 * about a kid that isn't the one on show.
 */
private fun Family.marks(arcade: ArcadeHost) = Marks(
    notes = if (tab == Tab.Scrapbook) 0 else selected?.unreadNotesCount ?: 0,
    care = kids.any { it.pressing != null && (tab != Tab.Nursery || it.id != selected?.id) },
    // Never asked over a live board, whose every move would then compose the tabs again.
    paused = tab != Tab.Games && arcade.visited?.waiting() != null,
)

/**
 * The four tabs around every page there is, along the bottom of a phone and down the side of a wide window. The page keeps
 * its place in the tree either way, so a phone that is turned loses neither a board nor a scroll position. With [edge] the
 * page reaches up under the clock, where there are no tabs beside it. A phone on its side gets a narrow rail without the
 * name on it: all four tabs are in sight there, and a board needs the width more.
 */
@Composable
internal fun Shell(tab: Tab, navigate: (Tab) -> Unit, marks: Marks = Marks(), edge: Boolean = false, content: @Composable (Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = Host.wide(maxWidth.value, maxHeight.value)
        // Four names in a row, on a small phone or in large print.
        val large = LocalDensity.current.fontScale
        val low = maxHeight < if (wide) 480.dp else 700.dp
        val tight = if (wide) low else maxWidth.value / large < 350
        val clear = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        Layout({
            Box(if (edge && !wide) Modifier else clear, contentAlignment = Alignment.Center) { content(wide) }
            if (wide) Column(
                Modifier.width(if (low) (76 * large).coerceIn(80f, 112f).dp else 112.dp)
                    .fillMaxHeight()
                    .background(palette.card)
                    .then(clear)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (low) 4.dp else 7.dp, vertical = if (low) 8.dp else 15.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (low) 6.dp else 12.dp, Alignment.CenterVertically),
            ) {
                if (!low) Text("Kinling", style = type.titleLarge, color = palette.primary)
                for (item in Tab.entries) NavItem(item, tab, marks, Modifier.fillMaxWidth(), navigate, tight, low)
            }
            else Row(
                Modifier.fillMaxWidth().background(palette.card).padding(horizontal = 7.dp, vertical = if (low) 4.dp else 7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                // Each gets the room its name needs, so large print still fits a small phone.
                for (item in Tab.entries) NavItem(item, tab, marks, Modifier.weight(item.name.length + 4f), navigate, tight, low)
            }
        }) { (page, tabs), room ->
            val width = room.maxWidth
            val height = room.maxHeight
            val nav = tabs.measure(if (wide) Constraints(maxWidth = width, minHeight = height, maxHeight = height)
                else Constraints(minWidth = width, maxWidth = width, maxHeight = height))
            val body = page.measure(if (wide) Constraints.fixed((width - nav.width).coerceAtLeast(0), height)
                else Constraints.fixed(width, height - nav.height))
            layout(width, height) {
                body.placeRelative(if (wide) nav.width else 0, 0)
                nav.placeRelative(0, if (wide) 0 else height - nav.height)
            }
        }
    }
}

@Composable
private fun NavItem(item: Tab, tab: Tab, marks: Marks, mod: Modifier, choose: (Tab) -> Unit, tight: Boolean = false, low: Boolean = false) {
    val p = palette
    val brush = remember(p) { Sketch(p) }
    Column(
        mod.clip(RoundedCornerShape(21.dp))
            .background(if (item == tab) p.chosen else p.card)
            .semantics {
                selected = item == tab
                item.says(marks)?.let { stateDescription = it }
            }
            .clickable(role = Role.Tab) { choose(item) }
            .padding(vertical = if (low) 4.dp else 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Canvas(Modifier.size(if (low) 27.dp else 31.dp)) {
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
            Mark(item, marks, Modifier.align(Alignment.TopEnd))
        }
        Text(item.name, style = if (tight) type.labelSmall else type.labelMedium, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
    }
}

/** The same in words, for anybody who hears the tabs instead of seeing them. */
private fun Tab.says(marks: Marks) = when (this) {
    Tab.Nursery -> "Somebody needs you".takeIf { marks.care }
    Tab.Games -> "A game is paused".takeIf { marks.paused }
    Tab.Scrapbook -> if (marks.notes == 1) "1 unread note" else "${marks.notes} unread notes".takeIf { marks.notes > 0 }
    Tab.Settings -> null
}

/** A little seal on the corner of a tab's picture. It hangs over the edge, so no picture or name moves for it. */
@Composable
private fun Mark(item: Tab, marks: Marks, modifier: Modifier) {
    val p = palette
    val count = if (item == Tab.Scrapbook) marks.notes else 0
    if (count == 0 && !(item == Tab.Nursery && marks.care) && !(item == Tab.Games && marks.paused)) return
    val ground = if (item == Tab.Nursery) p.danger else p.primary
    val ink = p.legible(p.ink, ground)
    // A ring in the colour of the bar cuts it out of the picture behind it.
    val seal = modifier.offset(x = 9.dp, y = (-4).dp).clearAndSetSemantics {}.background(p.card, CircleShape).padding(2.dp)
        .background(ground, CircleShape)
    // The size of a seal and not of a text. In large print the name below grows, and says the same.
    if (count > 0) Box(seal.defaultMinSize(17.dp, 17.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
        val size = with(LocalDensity.current) { 11.dp.toSp() }
        Text(if (count > 9) "9+" else "$count", style = type.labelSmall.copy(fontSize = size, lineHeight = size), color = ink, maxLines = 1, softWrap = false)
    }
    else Canvas(seal.size(15.dp)) {
        val c = center
        if (item == Tab.Games) for (side in listOf(-1f, 1f)) drawLine(ink, c + Offset(side * size.width * .13f, -size.height * .17f),
            c + Offset(side * size.width * .13f, size.height * .17f), size.width * .13f, StrokeCap.Round)
        else {
            drawLine(ink, c - Offset(0f, size.height * .22f), c + Offset(0f, size.height * .06f), size.width * .15f, StrokeCap.Round)
            drawCircle(ink, size.width * .085f, c + Offset(0f, size.height * .25f))
        }
    }
}
