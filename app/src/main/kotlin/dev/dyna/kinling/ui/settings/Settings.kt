package dev.dyna.kinling.ui.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.ParentVibe
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.connect.*
import dev.dyna.kinling.ui.games.rememberArcade
import dev.dyna.kinling.ui.nursery.feel
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.widget.*
import dev.dyna.nullblock.ui.settings.*
import dev.dyna.nullblock.ui.Tab as ArcadePage

/** The one settings menu. The first page is the family's, the other three are the puzzle arcade's. */
internal enum class SettingsPage(val title:String,val icon:String,val pane:ArcadePane?) {
    Kinling("Kinling","heart",null),
    Look("Arcade look","paint",ArcadePane.LOOK),
    Feel("Arcade feel","sparkle",ArcadePane.FEEL),
    Data("Arcade data","chart",ArcadePane.DATA),
}

@Composable
internal fun Settings(home:Family,wide:Boolean,silence:()->Unit,time:Daylight) {
    val top: @Composable ()->Unit = { SettingsMenu(home,wide) }
    val pane=home.settingsPage.pane
    if(pane==null) HouseSettings(home,wide,silence,time,top)
    else BoxWithConstraints { ArcadeSettings(rememberArcade().graph,pane,wide && maxWidth>=740.dp,top) }
}

@Composable
private fun SettingsMenu(home:Family,wide:Boolean) {
    val p=palette
    Column(Modifier.fillMaxWidth().padding(start=10.dp,end=10.dp,top=10.dp,bottom=8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        home.interrupted?.let { left ->
            val to=if(left==ArcadePage.TELEMETRY) "Telemetry Lab" else "your game"
            Pill("‹ Back to $to",false,Modifier.padding(bottom=8.dp),ground=p.butter) {
                home.back()
                home.sound(Cue.Drop)
            }
        }
        Row(Modifier.widthIn(max=if(wide) 760.dp else 530.dp).fillMaxWidth().height(IntrinsicSize.Min).semantics { selectableGroup() },
            horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            for(page in SettingsPage.entries) {
                val on=page==home.settingsPage
                val shape=RoundedCornerShape(18.dp)
                val cell=Modifier.weight(1f).fillMaxHeight().heightIn(min=48.dp).clip(shape).background(if(on) p.chosen else p.card)
                    .border(if(on) 2.5.dp else 1.dp,if(on) p.primary else p.edge,shape)
                    .semantics { selected=on }
                    .clickable(role=Role.Tab) {
                        if(!on) home.sound(Cue.Drop)
                        home.error=null
                        home.settingsPage=page
                    }.padding(horizontal=3.dp,vertical=6.dp)
                val name: @Composable ()->Unit = {
                    Text(page.title,style=if(wide) type.labelMedium else type.labelSmall,textAlign=TextAlign.Center)
                }
                if(wide) Row(cell,Arrangement.spacedBy(6.dp,Alignment.CenterHorizontally),Alignment.CenterVertically) {
                    Doodle(page.icon,Modifier.size(28.dp))
                    name()
                } else Column(cell,Arrangement.spacedBy(3.dp,Alignment.CenterVertically),Alignment.CenterHorizontally) {
                    Doodle(page.icon,Modifier.size(27.dp))
                    name()
                }
            }
        }
    }
}

@Composable
private fun HouseSettings(home:Family,wide:Boolean,silence:()->Unit,time:Daylight,top:@Composable ()->Unit) {
    val p=palette
    val context=LocalContext.current
    val view=LocalView.current
    val store=home.store
    val parent=home.me
    var edit by remember { mutableStateOf(false) }
    var removal by remember { mutableStateOf<KidSummary?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf<String?>(null) }
    var local by remember { mutableStateOf(false) }
    LaunchedEffect(home.revision) {
        try {
            val list=home.api.parents()
            home.parents=list.parents.filterNot { it.id==parent.id }
        } catch(e:ApiError) { if(e.status==401) home.fail(e) }
    }
    val modal=edit || removal!=null
    fun close() {
        if(home.busy) return
        edit=false
        removal=null
        home.error=null
    }
    BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
        val split=wide && maxWidth>=740.dp
        val look: @Composable ColumnScope.()->Unit = {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Avatar(parent.color,parent.badge,57)
                Column(Modifier.weight(1f)) {
                    Text(parent.displayName,style=type.headlineMedium)
                    Text("Called “${parent.kidCallsMe}”",style=type.labelMedium,color=p.primary)
                }
                Pill("Edit profile",false,ground=p.chosen,enabled=!home.busy) {
                    home.error=null
                    edit=true
                }
            }
            Paper {
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Text("Make it yours",style=type.titleLarge)
                    Text("The rooms, the puzzles and the widget all dress together.",style=type.bodyMedium)
                    val room=home.selected?.room ?: Room.nursery
                    val kid=home.selected?.portrait() ?: Portrait()
                    for(shelf in ThemeShelf.entries) {
                        Column(Modifier.padding(top=3.dp)) {
                            Text(shelf.title,style=type.labelLarge,modifier=Modifier.semantics { heading() })
                            Text(shelf.line,style=type.labelMedium,color=p.quiet)
                        }
                        Cells(Theme.entries.filter { it.shelf==shelf },72.dp) { theme,cell ->
                            ThemeCard(theme,theme==store.theme,room,kid,time,cell) {
                                store.appearance(theme)
                                home.sound(Cue.Chime)
                            }
                        }
                    }
                    Column(Modifier.padding(top=3.dp)) {
                        Text("Atmosphere",style=type.labelLarge,modifier=Modifier.semantics { heading() })
                        Text(store.weather.line,style=type.labelMedium,color=p.quiet)
                    }
                    Cells(SpaceWeather.entries,72.dp) { weather,cell ->
                        WeatherCard(weather,weather==store.weather,kid,time,cell) {
                            store.atmosphere(weather)
                            home.sound(Cue.Chime)
                        }
                    }
                    Text("Motion",style=type.labelLarge)
                    Wrap {
                        for(m in Motion.entries) Pill(m.label(),m==store.motion) { store.animate(m) }
                    }
                    Wrap {
                        Text("Sounds",style=type.labelLarge,modifier=Modifier.padding(top=12.dp,bottom=12.dp,end=7.dp))
                        Pill("On",store.sound) { store.audio(true); home.sound(Cue.Chime) }
                        Pill("Quiet",!store.sound) { store.audio(false); silence() }
                    }
                    Wrap {
                        Text("Vibration",style=type.labelLarge,modifier=Modifier.padding(top=12.dp,bottom=12.dp,end=7.dp))
                        Pill("On",store.haptics) { store.touch(true); view.feel(Cue.Perfect) }
                        Pill("Off",!store.haptics) { store.touch(false) }
                    }
                }
            }
            if(!split) CareAlerts(home)
            Paper(color=p.sky) {
                Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("Home screen widget",style=type.titleLarge)
                    val kid=store.widget
                    val decor=store.decor(kid?.room ?: Room.nursery)
                    val preview=remember(kid,store.theme,store.weather,decor,store.widgetStyle,store.vibe,time) {
                        WidgetRenderer.render(context,kid,store.theme,660,320,time,store.weather,decor,store.widgetStyle,store.vibe).asImageBitmap()
                    }
                    Image(preview,"Widget preview, ${store.widgetStyle.label}",Modifier.fillMaxWidth().aspectRatio(660/320f))
                    Column {
                        Text("Style",style=type.labelLarge,modifier=Modifier.semantics { heading() })
                        Text(store.widgetStyle.line,style=type.labelMedium,color=p.legible(p.ink,p.sky))
                    }
                    Cells(WidgetStyle.entries,70.dp) { style,cell ->
                        // The room itself wears no badge, so it needn't be painted again for one.
                        val vibe=if(style==WidgetStyle.LIVING_ROOM) ParentVibe.NONE else store.vibe
                        val small=remember(kid,store.theme,store.weather,decor,vibe,time) {
                            WidgetRenderer.render(context,kid,store.theme,300,300,time,store.weather,decor,style,vibe).asImageBitmap()
                        }
                        StyleCard(style,style==store.widgetStyle,small,cell) {
                            store.frame(style)
                            home.sound(Cue.Chime)
                        }
                    }
                    Column(Modifier.padding(top=3.dp)) {
                        Text("My badge",style=type.labelLarge,modifier=Modifier.semantics { heading() })
                        Text(if(store.widgetStyle==WidgetStyle.LIVING_ROOM) "The Status Card and the Pocket Window wear it." else "Only on this phone’s widget.",
                            style=type.labelMedium,color=p.legible(p.ink,p.sky))
                    }
                    Wrap {
                        for(vibe in ParentVibe.entries) VibePill(vibe,vibe==store.vibe) {
                            store.feel(vibe)
                            home.sound(Cue.Drop)
                        }
                    }
                    Text("Long-press your home screen, open Widgets and drag Kinling into a free spot. Stretch it for a longer thought.",style=type.bodyMedium)
                    Continue("Refresh widget now",!home.busy) {
                        home.action {
                            refresh=if(Widgets.refresh(context,store,force=true)) "Fresh from the nursery." else if(store.widget==null) "Your nursery is waiting." else "Offline · showing your last visit."
                        }
                    }
                    refresh?.let { Text(it,style=type.labelMedium) }
                }
            }
        }
        val household: @Composable ColumnScope.()->Unit = {
            if(split) CareAlerts(home)
            Paper {
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text(store.nursery?.householdName ?: home.session.householdName,style=type.titleLarge)
                    Text(store.server,style=type.bodyMedium,color=p.quiet)
                    for(other in home.parents) Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                        Avatar(other.color,other.badge,42)
                        Column {
                            Text(other.displayName,style=type.titleMedium)
                            Text(if(home.connection==Connection.Live && other.id in home.online) "Online"
                                else other.lastSeenAt?.let { "Last seen ${timestamp(it)}" } ?: "Away",style=type.labelMedium,color=p.primary)
                        }
                    }
                    Text("Our Kinlings",style=type.titleMedium)
                    for(kid in home.kids) Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Kinling(kid.portrait().awake(),Modifier.size(55.dp),frozen)
                        Text(kid.name,style=type.titleMedium,modifier=Modifier.weight(1f))
                        Pill("Archive",false,enabled=!home.busy,compact=true) {
                            home.error=null
                            confirm=false
                            removal=kid
                        }
                    }
                    Continue("+ Adopt another Kinling",!home.busy) {
                        home.error=null
                        home.adopting=true
                    }
                }
            }
            if(!modal) Feedback(home.error)
            Text("Switching parent or server signs you out. You’ll need the household password to come back.",style=type.bodyMedium)
            fun logout() {
                home.action {
                    local=true
                    home.api.logout()
                    if(home.active) store.signOut()
                }
            }
            Continue("Switch parent or server",!home.busy) { logout() }
            BackLink("Sign out") { logout() }
            if(local && home.error!=null) BackLink("Forget session on this device") { store.signOut() }
        }
        val container=Modifier.widthIn(max=if(split) 1024.dp else 530.dp).fillMaxSize()
            .verticalScroll(rememberScrollState()).padding(start=15.dp,end=15.dp,bottom=15.dp,top=7.dp)
        val spacing=Arrangement.spacedBy(14.dp)
        Column(Modifier.fillMaxSize().then(if(modal) Modifier.clearAndSetSemantics {} else Modifier),horizontalAlignment=Alignment.CenterHorizontally) {
            top()
            if(split) Row(container,horizontalArrangement=spacing) {
                Column(Modifier.weight(1f),verticalArrangement=spacing,content=look)
                Column(Modifier.weight(1f),verticalArrangement=spacing,content=household)
            } else Column(container,verticalArrangement=spacing) { look(); household() }
        }

        if(edit) Sheet("My parent profile","heart",wide,::close) {
            Profile(parent,home.busy,home.error) { fields ->
                home.action {
                    val updated=home.api.updateParent(fields)
                    if(home.active) store.profile(updated)
                    home.sound(Cue.Chime)
                    edit=false
                }
            }
        }
        removal?.let { kid ->
            Sheet(if(confirm) "One last check" else "Archive ${kid.name}?","heart",wide,
                ::close,true) {
                Kinling(kid.portrait().awake(),Modifier.size(124.dp).align(Alignment.CenterHorizontally),frozen)
                Text(if(confirm) "Remove ${kid.name} from everyone’s nursery? You can’t undo this here."
                    else "This affects both parents. You’ll lose access to ${kid.name} and their scrapbook.",style=type.bodyLarge)
                Feedback(home.error)
                Continue(if(confirm) "Archive ${kid.name} for everyone" else "Review removal",!home.busy) {
                    if(!confirm) confirm=true
                    else home.action {
                        home.api.archive(kid.id)
                        if(home.active) home.remove(kid.id)
                        removal=null
                    }
                }
                BackLink("Keep ${kid.name}") { close() }
            }
        }
    }
}

/** One theme, painted in itself: the kid at home in it, its name in its own ink, and the colours it is made of. */
@Composable
private fun ThemeCard(theme:Theme,chosen:Boolean,room:Room,kid:Portrait,time:Daylight,modifier:Modifier,choose:()->Unit) {
    val house=palette
    val p=theme.palette()
    val shape=RoundedCornerShape(16.dp)
    Column(modifier.clip(shape).background(p.paper)
        .border(if(chosen) 3.dp else 1.dp,if(chosen) house.primary else house.edge,shape)
        .semantics { selected=chosen }
        .clickable(role=Role.RadioButton,onClick=choose).padding(6.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)) {
        CompositionLocalProvider(LocalPalette provides p) {
            // Painted once. Scrolling past a dozen rooms moves finished pictures.
            Playroom(room,time,kid,Modifier.fillMaxWidth().height(75.dp).clip(RoundedCornerShape(11.dp))
                .graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen },frozen)
        }
        Box(Modifier.weight(1f),contentAlignment=Alignment.Center) { Text(theme.title,style=type.labelSmall,color=p.ink,textAlign=TextAlign.Center) }
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            for(tone in listOf(p.primary,p.butter,p.rose,p.sky)) Box(Modifier.size(9.dp).background(tone,CircleShape)
                .border(.75.dp,p.edge,CircleShape))
        }
    }
}

/** The yard is where one sees at a glance what the weather is like. */
@Composable
private fun WeatherCard(weather:SpaceWeather,chosen:Boolean,kid:Portrait,time:Daylight,modifier:Modifier,choose:()->Unit) {
    val p=palette
    val shape=RoundedCornerShape(16.dp)
    Column(modifier.clip(shape).background(if(chosen) p.chosen else p.paper)
        .border(if(chosen) 3.dp else 1.dp,if(chosen) p.primary else p.edge,shape)
        .semantics { selected=chosen }
        .clickable(role=Role.RadioButton,onClick=choose).padding(6.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Playroom(Room.backyard,time,kid,Modifier.fillMaxWidth().height(75.dp).clip(RoundedCornerShape(11.dp))
            .graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen },frozen,weather)
        Doodle(weather.icon,Modifier.size(24.dp))
        Text(weather.label(),style=type.labelSmall,textAlign=TextAlign.Center)
    }
}

/** One way to hang the kid on the home screen, as it would look there today. */
@Composable
private fun StyleCard(style:WidgetStyle,chosen:Boolean,picture:ImageBitmap,modifier:Modifier,choose:()->Unit) {
    val p=palette
    val shape=RoundedCornerShape(16.dp)
    Column(modifier.clip(shape).background(if(chosen) p.chosen else p.paper)
        .border(if(chosen) 3.dp else 1.dp,if(chosen) p.primary else p.edge,shape)
        .semantics { selected=chosen }
        .clickable(role=Role.RadioButton,onClick=choose).padding(6.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Image(picture,null,Modifier.fillMaxWidth().widthIn(max=116.dp).aspectRatio(1f))
        Box(Modifier.weight(1f).heightIn(min=34.dp),contentAlignment=Alignment.Center) {
            Text(style.label,style=type.labelSmall,textAlign=TextAlign.Center,color=p.legible(p.ink,if(chosen) p.chosen else p.paper))
        }
    }
}

@Composable
private fun VibePill(vibe:ParentVibe,chosen:Boolean,choose:()->Unit) {
    val p=palette
    val shape=RoundedCornerShape(23.dp)
    val ground=if(chosen) p.chosen else p.card
    Row(Modifier.defaultMinSize(minHeight=46.dp).clip(shape).background(ground)
        .border(if(chosen) 3.dp else p.borderWidth,if(chosen) p.primary else p.edge,shape)
        .semantics { selected=chosen }
        .clickable(role=Role.RadioButton,onClick=choose).padding(start=if(vibe==ParentVibe.NONE) 13.dp else 9.dp,end=13.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        if(vibe!=ParentVibe.NONE) Doodle(vibe.icon,Modifier.size(24.dp))
        Text(vibe.label,style=type.labelMedium,color=p.legible(p.ink,ground))
    }
}

@Composable
private fun Profile(parent:Parent,busy:Boolean,error:String?,save:(ParentFields)->Unit) {
    var name by remember { mutableStateOf(parent.displayName) }
    var called by remember { mutableStateOf(parent.kidCallsMe) }
    var color by remember { mutableStateOf(parent.color) }
    var badge by remember { mutableStateOf(parent.badge) }
    val p=palette
    Avatar(color,badge,68)
    Field("Your name",name,"Display name",!busy) { if(it.length<=24) name=it }
    Field("What should I call you?",called,"A nickname",!busy) { if(it.length<=20) called=it }
    Text("Color · ${color.label()}",style=type.labelLarge)
    Choices(AvatarColor.entries,color,{ color=it }) { Box(Modifier.size(31.dp).background(p.tints[it.ordinal],CircleShape)) }
    Text("Badge · ${badge.label()}",style=type.labelLarge)
    Choices(Badge.entries,badge,{ badge=it }) { BadgeArt(it,Modifier.size(33.dp)) }
    Feedback(error)
    Continue("Save profile",!busy && name.isNotBlank() && called.isNotBlank()) {
        save(ParentFields(name.trim(),called.trim(),color,badge))
    }
}
