package dev.dyna.kinling.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.dyna.kinling.Host
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.*
import dev.dyna.kinling.data.KinlingStore
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.adopt.AdoptScreen
import dev.dyna.kinling.ui.connect.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlinx.coroutines.*

internal enum class Tab {
    Nursery,
    Scrapbook,
    Settings,
}

@Composable
fun KinlingRoot(store: KinlingStore, player: PcmPlayer) {
    val sound: (Cue) -> Unit = { if (store.sound) player.play(it) }
    KinlingTheme(store.theme) {
        CompositionLocalProvider(LocalMotion provides store.motion) {
            Page(framed = store.session == null) {
                val session = store.session
                if (session == null) Connect(store, sound)
                else
                    key(session.parent.id, store.server) {
                        Household(store, session, sound, player::silence)
                    }
            }
        }
    }
}

@Composable
private fun Household(
    store: KinlingStore,
    session: Session,
    sound: (Cue) -> Unit,
    silence: () -> Unit,
) {
    val api = remember(session) { KinlingApiClient(store.server, session.token) }
    val socket = remember(session) { KinlingSocketClient(store.server, session.token) }
    val state by socket.state.collectAsState()
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var tab by rememberSaveable { mutableStateOf(Tab.Nursery) }
    var adopting by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var syncError by remember { mutableStateOf<String?>(null) }
    var arrival by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val selected = store.nursery?.kids?.find { it.id == store.widget?.kidId }
    fun action(work: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                work()
            } catch (e: ApiError) {
                if (e.status == 401) store.signOut() else error = e.detail
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(lifecycle, socket, refresh) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var pending: Job? = null
            fun fetch() {
                pending?.cancel()
                pending = launch {
                    try {
                        // Retry a snapshot overtaken by a push. Dropping it outright can
                        // strand a brand-new session with only the last kid that changed.
                        while (isActive) {
                            val before = store.nursery
                            val result = api.kids()
                            if (store.session != session) return@launch
                            if (store.nursery === before) {
                                store.cache(result)
                                break
                            }
                        }
                        syncError = null
                    } catch (e: ApiError) {
                        if (e.status == 401) store.signOut() else syncError = e.detail
                    }
                }
            }
            fetch()
            launch(start = CoroutineStart.UNDISPATCHED) {
                socket.events.collect { event ->
                    if (store.session != session) return@collect
                    when (event) {
                        is Event.Connected -> fetch()
                        is Event.Updated -> {
                            if (
                                event.kidId == store.widget?.kidId &&
                                    event.kid != store.nursery?.kids?.find { it.id == event.kidId }
                            )
                                arrival = null
                            store.update(event.kid)
                        }
                        is Event.Interaction -> {
                            if (event.kidId == store.widget?.kidId) arrival = null
                            store.update(event.kid)
                        }
                        is Event.Note -> if (event.targetParentId == session.parent.id) fetch()
                        else -> Unit
                    }
                }
            }
            launch { socket.state.collect { if (it == Connection.Unauthorized) store.signOut() } }
            socket.run()
        }
    }
    BackHandler(!adopting && tab != Tab.Nursery) {
        tab = Tab.Nursery
        error = null
    }
    if (adopting) {
        AdoptScreen(
            busy,
            error,
            {
                adopting = false
                error = null
            },
        ) { choice ->
            action {
                val result = api.adopt(choice)
                store.update(result.kid.kid, true)
                arrival = result.arrivalReply.text
                sound(if (choice.startAsEgg) Cue.Lullaby else Cue.Giggle)
                adopting = false
            }
        }
        return
    }
    Shell(
        tab,
        {
            tab = it
            error = null
            sound(Cue.Drop)
        },
    ) { wide ->
        when (tab) {
            Tab.Nursery ->
                when {
                    selected == null ->
                        ScrollPage {
                            Kinling(
                                Portrait(Species.bunny, stage = Stage.egg),
                                Modifier.size(200.dp),
                            )
                            Text(
                                session.householdName,
                                style = type.headlineMedium,
                                textAlign = TextAlign.Center,
                            )
                            Feedback(syncError)
                            if (store.nursery == null) {
                                if (syncError == null) Text("Opening the nursery…")
                                else Continue("Try again") { refresh++ }
                            } else {
                                Text(
                                    "A little nest is waiting for your first Kinling.",
                                    style = type.bodyLarge,
                                    textAlign = TextAlign.Center,
                                )
                                Continue("Adopt a Kinling") { adopting = true }
                            }
                        }
                    else ->
                        NurseryPreview(
                            wide,
                            session,
                            store.nursery!!.kids,
                            selected,
                            state,
                            arrival,
                            store.theme,
                            {
                                store.appearance(it)
                                sound(Cue.Chime)
                            },
                            {
                                store.cache(store.nursery!!, it)
                                arrival = null
                                sound(Cue.Drop)
                            },
                            { adopting = true },
                            syncError,
                            { refresh++ },
                        )
                }
            Tab.Scrapbook ->
                ScrollPage {
                    Kinling(
                        Portrait(Species.otter, pose = Pose.draw, mood = Mood.proud),
                        Modifier.size(205.dp),
                    )
                    Text("Our scrapbook", style = type.headlineLarge)
                    Text(
                        "A place for first words, favorite things and family stories. More to come!",
                        textAlign = TextAlign.Center,
                    )
                    BackLink("Back to the nursery") { tab = Tab.Nursery }
                }
            Tab.Settings ->
                ScrollPage {
                    Avatar(session.parent.color, session.parent.badge, 72)
                    Text(session.parent.displayName, style = type.headlineLarge)
                    Text(session.householdName, style = type.titleMedium)
                    Paper {
                        Column(
                            Modifier.padding(17.dp),
                            verticalArrangement = Arrangement.spacedBy(13.dp),
                        ) {
                            Text("Appearance", style = type.titleLarge)
                            ThemePicker(store.theme) {
                                store.appearance(it)
                                sound(Cue.Chime)
                            }
                            Text("Motion", style = type.titleLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (value in Motion.entries) Pill(
                                    value.label(),
                                    store.motion == value,
                                ) {
                                    store.animate(value)
                                }
                            }
                            Text("Sounds", style = type.titleLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Pill("On", store.sound) {
                                    store.audio(true)
                                    sound(Cue.Chime)
                                }
                                Pill("Off", !store.sound) {
                                    store.audio(false)
                                    silence()
                                }
                            }
                        }
                    }
                    Feedback(error)
                    Continue(if (busy) "Signing out…" else "Sign out", !busy) {
                        action {
                            api.logout()
                            store.signOut()
                        }
                    }
                    if (error != null)
                        BackLink("Forget this session on this device") { store.signOut() }
                }
        }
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
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    content(false)
                }
                Row(
                    Modifier.fillMaxWidth().background(palette.card).padding(7.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    for (item in Tab.entries) NavItem(item, tab, Modifier.weight(1f), navigate)
                }
            }
        }
    }
}

@Composable
private fun NavItem(item: Tab, tab: Tab, mod: Modifier, choose: (Tab) -> Unit) {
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
        Text(item.name, style = type.labelMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ThemePicker(selected: Theme, change: (Theme) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        for (theme in Theme.entries) Pill(
            theme.label(),
            selected == theme,
            ground =
                when (theme) {
                    Theme.STORYBOOK -> palette.butter
                    Theme.STICKERBOOK -> palette.rose
                    Theme.COTTAGE -> palette.sage
                },
        ) {
            change(theme)
        }
    }
}

@Composable
internal fun NurseryPreview(
    wide: Boolean,
    session: Session,
    kids: List<KidSummary>,
    kid: KidSummary,
    state: Connection,
    arrival: String?,
    theme: Theme,
    change: (Theme) -> Unit,
    choose: (String) -> Unit,
    adopt: () -> Unit,
    problem: String? = null,
    retry: () -> Unit = {},
    time: Daylight = roomLight(),
) {
    val p = palette
    val live = state == Connection.Live
    val title: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(session.parent.color, session.parent.badge, 47)
            Column(Modifier.weight(1f)) {
                Text(session.householdName, style = type.titleLarge)
                Text(
                    if (live) "●  Online" else "Saved on this device",
                    style = type.labelMedium,
                    color = p.primary,
                )
            }
            Pill("+ Adopt", false, ground = p.butter, onClick = adopt)
        }
    }
    val details: @Composable () -> Unit = {
        if (kids.size > 1)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (child in kids) Pill(child.name, kid.id == child.id) { choose(child.id) }
            }
        Paper {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text(kid.name, style = type.headlineLarge, modifier = Modifier.weight(1f))
                    Row(
                        Modifier.clip(RoundedCornerShape(24.dp))
                            .background(p.rose)
                            .padding(8.dp, 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BadgeArt(Badge.heart, Modifier.size(22.dp))
                        Text(kid.mood.label(), style = type.labelMedium)
                    }
                }
                Text(
                    "${kid.stage.label()}  ·  ${kid.species.label()}  ·  ${kid.spark.label()}",
                    color = p.primary,
                    style = type.labelMedium,
                )
                val thought = arrival ?: kid.widgetThought
                if (thought.isNotBlank()) {
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(top = 5.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(p.paper)
                            .padding(horizontal = 11.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BadgeArt(Badge.star, Modifier.size(23.dp))
                        Text(thought, style = type.bodyLarge)
                    }
                }
            }
        }
        if (problem != null) {
            Feedback(problem)
            BackLink("Refresh", retry)
        }
        Text("Room style", style = type.titleLarge)
        ThemePicker(theme, change)
    }
    BoxWithConstraints(Modifier.widthIn(max = 1320.dp).fillMaxSize().padding(horizontal = 15.dp)) {
        val split = wide && maxWidth >= 640.dp
        val banner =
            if (wide) minOf(360.dp, maxWidth * .57f)
            else (maxHeight * .49f).coerceIn(220.dp, 450.dp)
        if (split) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(17.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Paper(Modifier.weight(1.52f)) {
                    Playroom(
                        kid.room,
                        time,
                        kid.portrait(),
                        Modifier.fillMaxWidth()
                            .height(
                                minOf(
                                    this@BoxWithConstraints.maxHeight * .89f,
                                    this@BoxWithConstraints.maxWidth * .55f,
                                )
                            ),
                    )
                }
                Column(
                    Modifier.weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp),
                ) {
                    title()
                    details()
                }
            }
        } else {
            Column(
                Modifier.widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                title()
                Paper {
                    Playroom(kid.room, time, kid.portrait(), Modifier.fillMaxWidth().height(banner))
                }
                details()
            }
        }
    }
}
