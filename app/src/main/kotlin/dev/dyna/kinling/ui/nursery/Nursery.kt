package dev.dyna.kinling.ui.nursery

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.title
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.connect.Avatar
import dev.dyna.kinling.ui.theme.*
import dev.dyna.nullblock.ui.components.shrunk
import java.time.Instant
import kotlin.math.*
import kotlinx.coroutines.delay

@Composable
internal fun NurseryScreen(home: Family,kid: KidSummary,wide: Boolean,time: Daylight,covered: Boolean) {
    BoxWithConstraints(Modifier.widthIn(max=1320.dp).fillMaxSize().padding(horizontal=12.dp)) {
        val split = wide && maxWidth >= 575.dp
        val height = maxHeight
        val spacing = Arrangement.spacedBy(6.dp)
        val scroll = rememberScrollState()
        val focus = LocalFocusManager.current
        LaunchedEffect(home.thinking,home.speech) {
            if (home.thinking) focus.clearFocus()
            if (home.thinking || home.speech != null) scroll.scrollTo(0)
        }
        if (split) {
            Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1.24f).verticalScroll(rememberScrollState()).padding(vertical=10.dp),verticalArrangement=spacing) {
                    Header(home,kid)
                    StageView(home,kid,(height-150.dp).coerceIn(185.dp,535.dp),time,covered)
                }
                Column(Modifier.weight(1f).verticalScroll(scroll).padding(vertical=10.dp),verticalArrangement=spacing) {
                    CareBody(home,kid,covered)
                }
            }
        } else {
            val pinDock=height in 405.dp..660.dp && kid.stage!=Stage.egg
            Column(Modifier.widthIn(max=570.dp).fillMaxSize().align(Alignment.TopCenter)) {
                Column(Modifier.weight(1f).verticalScroll(scroll).padding(vertical=7.dp),verticalArrangement=spacing) {
                    Header(home,kid)
                    // Whatever a tall phone has left once every button fits. Shorter ones scroll anyway.
                    val controls = if(home.shortage!=null || kid.pressing!=null) 648.dp else 585.dp
                    StageView(home,kid,(if(pinDock) height*.295f-4.dp else maxOf(height*.25f,height-controls)).coerceIn(155.dp,325.dp),time,covered)
                    CareBody(home,kid,covered,pinDock)
                }
                if(pinDock) Box(Modifier.padding(vertical=5.dp)) { Dock(home) }
            }
        }
    }
}

@Composable
internal fun KidPicker(home: Family, kid: KidSummary) {
    if (home.kids.size > 1) {
        val scroll = rememberScrollState()
        Row(Modifier.horizontalScroll(scroll),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            for (child in home.kids.sortedByDescending { it.id==kid.id }) Pill(child.name,child.id == kid.id,enabled=!home.busy,compact=true) {
                home.choose(child.id)
            }
        }
    }
}

@Composable
private fun Header(home: Family,kid: KidSummary) {
    val p = palette
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val narrow = maxWidth < 335.dp
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        Column(Modifier.weight(1f)) {
            if(home.kids.size>1) KidPicker(home,kid)
            else BoxWithConstraints {
                // A long name takes a second line between two words. In the middle of one it would be somebody else's.
                Text(kid.name,style=shrunk(kid.name.split(' '),if(kid.name.length>8 || narrow) type.titleLarge else type.headlineMedium,maxWidth))
            }
        }
        CoinPill(home)
        Row(Modifier.heightIn(min=46.dp).clip(CircleShape).background(if(kid.unreadNotesCount>0) p.rose else p.card)
            .border(p.borderWidth,p.edge,CircleShape)
            .clickable(role=Role.Button) { home.error=null; home.panel=Panel.Notes }
            .semantics { contentDescription="Fridge notes, ${kid.unreadNotesCount} unread" }
            .padding(horizontal=9.dp),verticalAlignment=Alignment.CenterVertically) {
            Doodle("bell",Modifier.size(26.dp))
            if (kid.unreadNotesCount > 0) Text(kid.unreadNotesCount.toString(),style=type.labelMedium)
        }
        Pill(if(narrow) "+" else "+ Adopt",false,if(narrow) Modifier.widthIn(min=46.dp).semantics { contentDescription="Adopt" } else Modifier,
            compact=true,enabled=!home.busy,ground=p.card) { home.error=null; home.adopting=true }
    }
    }
}

private fun Family.status() = when {
        connection == Connection.Live -> "Online"
        syncError != null || connection == Connection.Paused -> "Offline"
        else -> "Reconnecting"
    }

/** Each of them has a voice, and something to say for itself. */
internal val RoomProp.cue get() = when (this) {
    RoomProp.WINDOW -> Cue.Breeze
    RoomProp.CLOCK -> Cue.Cuckoo
    RoomProp.BUNTING -> Cue.Star
    RoomProp.KETTLE -> Cue.Kettle
    RoomProp.DUCK -> Cue.Squeak
    RoomProp.TUB -> Cue.Bubbles
    RoomProp.TREE -> Cue.Rustle
    RoomProp.NOOK -> Cue.Blip
    RoomProp.EASEL -> Cue.Brush
    RoomProp.TRAY -> Cue.Clink
    RoomProp.BASKET -> Cue.Tumble
    RoomProp.BEANBAG -> Cue.Pouf
}

private val RoomProp.word get() = when (this) {
    RoomProp.WINDOW -> "Whoosh!"
    RoomProp.CLOCK -> "Cuckoo!"
    RoomProp.BUNTING -> "Flutter!"
    RoomProp.KETTLE -> "Toot toot!"
    RoomProp.DUCK -> "Squeak!"
    RoomProp.TUB -> "Blub blub!"
    RoomProp.TREE -> "Rustle!"
    RoomProp.NOOK -> "Blip blop!"
    RoomProp.EASEL -> "Splish!"
    RoomProp.TRAY -> "Clink!"
    RoomProp.BASKET -> "Tumble!"
    RoomProp.BEANBAG -> "Pouf!"
}

/** Where a finger is on the stage, in the room's own units. A keyboard or a screen reader never has one. */
private class Finger {
    var down = false
    var x = 0f
    var y = 0f
    /** What was under it when it came down. The kid, who is in front of everything, may have walked on since. */
    var prop: RoomProp? = null
}

@Composable
private fun StageView(home: Family,kid: KidSummary,height: Dp,time: Daylight,covered: Boolean) {
    val p = palette
    val current = home.pendingRoom ?: kid.room
    var pats by remember { mutableIntStateOf(0) }
    var pet by remember { mutableStateOf(false) }
    LaunchedEffect(pats) {
        if (pats > 0) {
            pet = true
            delay(1450)
            pet = false
        }
    }
    val store = home.store
    val decor = store.decor(current)
    val motion = LocalMotion.current
    val impulse = remember(current) { RoomImpulse() }
    val finger = remember { Finger() }
    // What the room has to say, in the corner where the kid's mood is otherwise.
    var said by remember(current) { mutableStateOf<Pair<String,String>?>(null) }
    var words by remember { mutableIntStateOf(0) }
    LaunchedEffect(words) {
        if (said != null) {
            delay(1450)
            said = null
        }
    }
    fun say(text: String,icon: String) {
        said = text to icon
        words++
    }
    fun play(prop: RoomProp,x: Float=prop.x,y: Float=prop.y) {
        if (motion != Motion.STILL) impulse.tap(prop,x,y)
        home.sound(prop.cue)
        pet = false
        say(prop.word,"sparkle")
    }
    val portrait = when {
        pet -> kid.portrait().copy(pose=if (kid.isSleeping) Pose.sleep else if (pats%2==1) Pose.cuddle else Pose.bounce,
            mood=if (pats%2==1 || kid.isSleeping) Mood.cozy else Mood.excited)
        home.thinking -> kid.portrait().copy(pose=home.pending?.pose ?: Pose.think)
        else -> kid.portrait()
    }
    // Somebody's care is worth a few seconds before the kid goes back to its own things.
    var cared by remember(kid.id) { mutableStateOf(false) }
    val before = remember(kid.id) { arrayOf(kid.pose) }
    LaunchedEffect(kid.id,home.thinking,kid.pose) {
        if (home.thinking) cared = true
        else if (cared || before[0]!=kid.pose) {
            before[0] = kid.pose
            cared = true
            delay(4600)
            cared = false
        }
    }
    val held = pet || home.thinking || cared
    // Only a lively room has somebody walking about in it. In the others the kid stands still and looks at you.
    val hangout = if (motion==Motion.LIVELY) remember(kid.id,kid.species,kid.stage) {
        Hangout(kid.species,kid.stage,kid.id.hashCode()).apply { mind(current,time,portrait,held,decor.toy) }
    } else null
    SideEffect { hangout?.mind(current,time,portrait,held,decor.toy) }
    Paper {
        BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
            // The click decides what it was for. All the finger does is say where.
            Playroom(current,time,portrait,Modifier.fillMaxSize().pointerInput(current,hangout,decor.toy) {
                awaitEachGesture {
                    val at = awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial).position
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    finger.x = RoomArt.across(at.x,w,h)
                    finger.y = RoomArt.down(at.y,w,h)
                    finger.prop = if (hangout==null) RoomProp.at(current,finger.x,finger.y,RoomArt.kid(w,h),toy=decor.toy)
                        else RoomProp.at(current,finger.x,finger.y,1f,RoomArt.across(hangout.middle,w,h),
                            RoomArt.across(hangout.middle+hangout.half,w,h)-RoomArt.across(hangout.middle,w,h),
                            RoomArt.down(hangout.top,w,h),RoomArt.down(hangout.bottom,w,h),decor.toy)
                    finger.down = true
                    try {
                        do { val event = awaitPointerEvent(PointerEventPass.Final) } while (event.changes.any { it.pressed })
                    } finally { finger.down = false }
                }
            }.semantics {
                customActions = RoomProp.within(current,decor.toy).map { CustomAccessibilityAction(it.deed) { play(it); true } }
            }.clickable(role=Role.Button,onClickLabel="Pet ${kid.name}") {
                val prop = finger.prop.takeIf { finger.down }
                if (prop != null) play(prop,finger.x,finger.y)
                else {
                    said = null
                    pats++
                    home.sound(if(pats%2==1) Cue.Chime else Cue.Giggle)
                }
            }, weather=store.weather,impulse=impulse,covered=covered,hangout=hangout,decor=decor)
            val word = said
            Tag(word?.first ?: if(pet) "Hee hee!" else if(kid.isSleeping) "Asleep" else kid.mood.label(),
                p.card,word?.second ?: if (kid.isSleeping) "moon" else "heart",Modifier.padding(10.dp))
            SmallPrint(home,kid,hangout,maxWidth-18.dp,Modifier.align(Alignment.BottomCenter).padding(horizontal=9.dp,vertical=6.dp))
            // On a low stage they shrink, or they would hide the clock and the lid of the kettle. A thumb still finds them.
            val low=height<230.dp
            Row(Modifier.align(Alignment.TopEnd).padding(if(low) 4.dp else 8.dp),horizontalArrangement=Arrangement.spacedBy(if(low) 0.dp else 6.dp)) {
                for ((name,icon,drawer) in listOf(Triple("Decorate","decor",Panel.Decor),Triple("Wardrobe","crown",Panel.Clothes)))
                    Box(Modifier.size(if(low) 44.dp else 46.dp).clip(CircleShape)
                        .clickable(enabled=!home.busy,role=Role.Button) { home.error=null; home.panel=drawer }
                        .semantics { contentDescription=name }.padding(if(low) 3.dp else 0.dp)
                        .background(if(drawer==Panel.Decor) p.sky else p.butter,CircleShape),contentAlignment=Alignment.Center) {
                        Doodle(icon,Modifier.size(if(low) 26.dp else 30.dp))
                    }
            }
        }
        RoomStrip(home,current,::say)
    }
}

/** Along the floor: what the kid is up to, as long as we'd know if that were different, and when its kind is awake. */
@Composable
private fun SmallPrint(home: Family,kid: KidSummary,hangout: Hangout?,room: Dp,modifier: Modifier) {
    val p = palette
    val live = home.connection==Connection.Live
    val profile = kid.speciesProfile
    // Measured with the longest it will ever say, or the letters would change size with every new idea.
    val words = remember(hangout,profile) { (hangout?.vocabulary ?: listOf("Reconnecting")).map { it+profile?.sleepSchedule?.title.orEmpty() } }
    val style = shrunk(words,type.labelSmall,room-(33.dp+if(profile!=null) 70.dp else 0.dp))
    Row(modifier.fillMaxWidth(),Arrangement.SpaceBetween,Alignment.CenterVertically) {
        Row(Modifier.background(if(live) p.sage else p.peach,CircleShape).padding(horizontal=9.dp,vertical=4.dp)
            .semantics(mergeDescendants=true) {
                contentDescription = if(live && hangout!=null) "${home.status()}. ${kid.name}: ${hangout.caption}" else home.status()
            },Arrangement.spacedBy(5.dp),Alignment.CenterVertically) {
            if (live && hangout!=null) Box(Modifier.size(7.dp).background(p.primary,CircleShape))
            Text(if(live && hangout!=null) hangout.caption else home.status(),style=style,
                color=p.legible(p.ink,if(live) p.sage else p.peach),maxLines=1)
        }
        if (profile!=null) RhythmChip(profile,style=style)
    }
}

/** The four rooms, and the weather around all of them. */
@Composable
private fun RoomStrip(home: Family,current: Room,say: (String,String)->Unit) {
    val p = palette
    BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
        // All four names in a line, and some air around each. Large letters on a small phone give in a little.
        val names = Room.entries.map { it.label() }
        val style = shrunk(listOf(names.joinToString("")),type.labelSmall,maxWidth-50.dp-14.dp*names.size)
        Row(verticalAlignment=Alignment.CenterVertically) {
            for (room in Room.entries) {
                val active = room==current
                Box(Modifier.weight(room.label().length+2f).heightIn(min=40.dp)
                    .clip(CircleShape).background(if(active) p.chosen else p.card)
                    .semantics { selected=active }
                    .clickable(enabled=!home.busy,role=Role.RadioButton) {
                        if (!active) home.patch(KidPatch(room=room))
                    },contentAlignment=Alignment.Center) {
                    Text(room.label(),style=style,textAlign=TextAlign.Center)
                }
            }
            // Round the weather goes, a tap at a time. Settings has all four side by side.
            val weather = home.store.weather
            Box(Modifier.padding(start=4.dp).size(46.dp,40.dp).clip(CircleShape).background(p.sky)
                .border(p.borderWidth,p.edge,CircleShape)
                .semantics { contentDescription="Atmosphere, ${weather.label()}" }
                .clickable(role=Role.Button,onClickLabel="Change to ${weather.next.label()}") {
                    home.store.atmosphere(weather.next)
                    home.sound(Cue.Drop)
                    say(weather.next.label(),weather.next.icon)
                },contentAlignment=Alignment.Center) { Doodle(weather.icon,Modifier.size(28.dp)) }
        }
    }
}

@Composable
private fun CareBody(home: Family,kid: KidSummary,covered: Boolean,pinDock:Boolean=false) {
    val p = palette
    val voice = home.speech
    val egg = kid.stage == Stage.egg
    val thought = voice?.text ?: kid.widgetThought
    val shortage = home.shortage
    val alert = kid.pressing.takeUnless { home.thinking }
    if (shortage != null) ShortagePrompt(home,shortage)
    else if (alert != null) AlertBanner(home,kid,alert)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp,22.dp,22.dp,22.dp)).background(p.card)
        .border(p.borderWidth,p.edge,RoundedCornerShape(5.dp,22.dp,22.dp,22.dp)).padding(horizontal=13.dp,vertical=10.dp)
        .semantics { liveRegion=LiveRegionMode.Polite },verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            val emote = if(home.thinking) "think" else voice?.emote ?: "heart"
            Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.widthIn(max=65.dp)) {
                Doodle(emote,Modifier.size(33.dp))
                Text(if(home.thinking) "Thinking" else emote.words(),style=type.labelSmall,color=p.primary)
            }
            if (home.thinking) {
                Text(if(egg) "A little wiggle inside…" else "${kid.name} is thinking…",modifier=Modifier.weight(1f),style=type.bodyLarge)
                val clock = artClock(!covered)
                val ink = p.primary
                Canvas(Modifier.size(42.dp,26.dp)) {
                    for (i in 0..2) drawCircle(ink,3.5.dp.toPx(),androidx.compose.ui.geometry.Offset(
                        size.width*(i+.5f)/3f, size.height*(.5f+.18f*sin(clock.floatValue*7-i*1.4f))))
                }
            } else Text(thought.ifBlank { "Come sit with me?" },style=type.bodyLarge)
        }
        if (!home.thinking && voice != null) Effects(voice.effects)
    }
    if (home.syncError!=null) {
        Feedback(home.syncError)
        BackLink("Refresh nursery") { home.refresh() }
    }
    if (!covered && shortage == null) Feedback(home.error)
    NeedsStrip(kid.needs)
    FamilyLine(home,kid)
    if (egg) {
        Paper(color=p.butter) {
            Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("A heartbeat in the shell",style=type.titleLarge)
                Text("Hatch at 50 XP, or say hello today.",style=type.bodyMedium)
                Wrap {
                    Pill("Warm Egg",true,enabled=!home.busy) { home.care(home.catalog.option("warm_hands")?.interaction() ?: Interaction(Action.warm_egg)) }
                    Pill("Help Hatch Now",false,enabled=!home.busy) { home.care(null) }
                }
                Text("More ways to cuddle", style=type.labelMedium, color=p.legible(p.primary,p.butter),
                    modifier=Modifier.clickable(role=Role.Button) { home.panel=Panel.Egg }.padding(vertical=8.dp))
            }
        }
    } else {
        if(kid.isSleeping) Continue("Gentle Wake-Up",!home.busy) { home.care(Interaction(Action.wake,"gentle_wake_up")) }
        if(!pinDock) Dock(home)
    }
    Talk(home,kid)
}

@Composable
private fun Dock(home: Family) {
    val p=palette
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            for ((i,panel) in listOf(Panel.Food,Panel.Bath,Panel.Bedtime,Panel.Play).withIndex()) {
                val name = if (panel == Panel.Food) "Feed" else panel.name
                val shape = RoundedCornerShape(19.dp)
                Column(Modifier.weight(name.length+5f).heightIn(min=66.dp)
                    .clip(shape).background(listOf(p.butter,p.sky,p.lavender,p.rose)[i]).border(p.borderWidth,p.edge,shape)
                    .semantics { contentDescription="Open $name activities" }
                    .clickable(enabled=!home.busy,role=Role.Button) {
                        home.error=null
                        home.panel=panel
                        home.sound(Cue.Drop)
                    }.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.Center) {
                    Doodle(name.lowercase(),Modifier.size(35.dp))
                    Text(name,style=type.labelMedium,textAlign=TextAlign.Center)
                }
            }
        }
}

@Composable
private fun NeedsStrip(needs: Needs) {
    val p=palette
    val names=listOf("Tummy","Rest","Clean","Cozy","Wonder")
    val levels=listOf(needs.hunger,needs.energy,needs.hygiene,needs.comfort,needs.curiosity)
    val shades=listOf(p.butter,p.lavender,p.sky,p.rose,p.sage)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // One size for all five, small enough for the longest word on the narrowest phone.
        val small=shrunk(names,type.labelSmall,(maxWidth-16.dp)/5-6.dp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            for (i in names.indices) {
                val level=levels[i].roundToInt().coerceIn(0,100)
                Box(Modifier.weight(1f).heightIn(min=38.dp).clip(RoundedCornerShape(17.dp)).background(p.card)
                    .border(1.dp,p.edge,RoundedCornerShape(17.dp))
                    .semantics(mergeDescendants=true) { stateDescription="$level percent" },contentAlignment=Alignment.Center) {
                    Box(Modifier.matchParentSize()) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(level/100f).background(shades[i]))
                    }
                    Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.padding(vertical=3.dp)) {
                        Text(names[i],style=small,textAlign=TextAlign.Center)
                        Text("$level%",style=small,color=if(level<30) p.legible(p.danger,shades[i]) else p.ink)
                    }
                }
            }
        }
    }
}

/** How the kid has grown, and who else has been here. Whoever is here right now comes before whoever was here last. */
@Composable
private fun FamilyLine(home: Family,kid: KidSummary) {
    val live=home.connection==Connection.Live
    val other=home.detail?.coParents?.maxWithOrNull(compareBy({ live && it.parentId in home.online },{ it.lastInteractionAt.orEmpty() }))
    val p=palette
    val latest=other?.lastInteractionAt ?: kid.lastInteractionAt
    var now by remember { mutableStateOf(Instant.now()) }
    val life=LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(latest,life) {
        if(latest!=null) life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while(true) {
                now=Instant.now()
                delay(60000)
            }
        }
    }
    val grown="${kid.stage.label()} · ${kid.growthXp} XP"
    if(other==null) Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Tag(grown,p.butter,"star")
        if(kid.lastParentName!=null) Text("With ${kid.lastParentName} ${ago(latest,now)}",style=type.labelSmall)
    } else BoxWithConstraints(Modifier.fillMaxWidth()) {
        val large=LocalDensity.current.fontScale
        val news: @Composable (Modifier)->Unit = { CoParentChip(home,other,live && other.parentId in home.online,now,it) }
        // Side by side for as long as what the other one did still has room for a few words.
        if(maxWidth<345.dp*large) Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Tag(grown,p.butter,"star")
            news(Modifier.fillMaxWidth())
        } else Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Tag(grown,p.butter,"star")
            news(Modifier.weight(1f))
        }
    }
}

/** Another parent in one line, or two: whether they're here, what they last did, and the way to the fridge. */
@Composable
private fun CoParentChip(home: Family,other: CoParent,here: Boolean,now: Instant,modifier: Modifier) {
    val p=palette
    val did=other.lastActionSummary
    val time=ago(other.lastInteractionAt,now).replace(' ','\u00a0')
    val shape=RoundedCornerShape(19.dp)
    Row(modifier.clip(shape).background(p.card).border(p.borderWidth,p.edge,shape)
        .clickable(role=Role.Button,onClickLabel="Open fridge notes") { home.error=null; home.panel=Panel.Notes }
        .semantics(mergeDescendants=true) {}.heightIn(min=44.dp).padding(start=5.dp,end=9.dp,top=2.dp,bottom=2.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        Avatar(other.color,other.badge,29)
        Box(Modifier.weight(1f)) {
            Column {
                Row(Modifier.padding(end=21.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(other.displayName,Modifier.weight(1f,false),style=type.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                    if(here) OnlineBadge()
                }
                // The whole width, so most of what somebody does fits on one line.
                Text(if(did==null) "No visits yet" else "$did $time".trim(),style=type.labelSmall,color=p.legible(p.quiet,p.card))
            }
            Doodle("note",Modifier.size(17.dp).align(Alignment.TopEnd))
        }
    }
}

/** A light in the window across the street. */
@Composable
internal fun OnlineBadge() {
    val p=palette
    Row(Modifier.background(p.sage,CircleShape).padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(7.dp).background(p.legible(p.primary,p.sage),CircleShape))
        Text("Online",style=type.labelSmall,color=p.legible(p.ink,p.sage),maxLines=1)
    }
}

@Composable
private fun Talk(home: Family,kid: KidSummary) {
    var message by remember { mutableStateOf("") }
    var teach by remember { mutableStateOf(false) }
    val p=palette
    val focus=LocalFocusManager.current
    fun send() {
        if(message.isBlank() || home.busy) return
        home.care(if(teach) Interaction(Action.teach,"teach_new_word",message.trim()) else Interaction(Action.chat,message=message.trim()))
        message=""
        teach=false
        focus.clearFocus()
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp)).background(p.card)
        .border(p.borderWidth,p.edge,RoundedCornerShape(25.dp)).padding(start=15.dp,end=4.dp,top=4.dp,bottom=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        val hint = if(teach) "Teach a new word" else "Talk to ${kid.name}…"
        BasicTextField(message,{ if(it.length<=2000) message=it },Modifier.weight(1f).semantics { contentDescription=hint },
            singleLine=true,textStyle=type.bodyLarge.copy(color=p.ink),cursorBrush=SolidColor(p.primary),
            keyboardOptions=KeyboardOptions(imeAction=ImeAction.Send), keyboardActions=KeyboardActions(onSend={ send() }),
            decorationBox={ field ->
                Box { if(message.isEmpty()) Text(hint,style=type.bodyLarge,color=p.quiet)
                    field() }
            })
        Pill(if(teach) "Teach" else "Send",message.isNotBlank(),enabled=message.isNotBlank() && !home.busy,ground=p.chosen) { send() }
    }
    val other=home.family.getOrNull(1)?.displayName
    val egg=kid.stage==Stage.egg
    // Each line pairs a longer prompt with a shorter one, so both fit a 320dp phone.
    val prompts=listOfNotNull(if(other!=null) "What did you do with $other?" else "What made you smile?","Tell me a story",
        "Any promises waiting?".takeUnless { egg },"How was your day?",
        "Show me what you made!".takeUnless { egg },"Teach a word".takeUnless { egg })
    for(pair in prompts.chunked(2)) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        for(text in pair) {
            val word=text=="Teach a word"
            val active=word && teach
            Box(Modifier.weight(text.length+7f).fillMaxHeight().heightIn(min=38.dp).clip(RoundedCornerShape(21.dp))
                .background(if(active) p.chosen else p.card)
                .border(p.borderWidth,if(active) p.primary else p.edge,RoundedCornerShape(21.dp))
                .semantics { if(word) selected=teach }
                .clickable(enabled=!home.busy,role=Role.Button) {
                    if(word) teach=!teach else home.care(Interaction(Action.chat,message=text))
                }.padding(horizontal=6.dp,vertical=5.dp),contentAlignment=Alignment.Center) {
                Text(text,style=type.labelSmall,textAlign=TextAlign.Center)
            }
        }
    }
}
