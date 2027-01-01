package dev.dyna.kinling.ui.nursery

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.scrapbook.*
import dev.dyna.kinling.ui.theme.*
import kotlinx.coroutines.delay

@Composable
internal fun NurseryOverlay(home: Family, kid: KidSummary,wide: Boolean,time: Daylight) {
    val panel=home.panel
    val game=home.game
    val up=home.celebration
    val p=palette
    fun close() {
        home.panel=null
        home.game=null
        home.celebration=null
        home.error=null
    }
    when {
        up!=null -> Sheet(if(up.previousStage==Stage.egg) "Hello, little one!" else "A big little day", "star", wide, ::close,true) {
            Box(Modifier.fillMaxWidth().background(Brush.radialGradient(listOf(p.butter,p.paper))), contentAlignment=Alignment.Center) {
                Kinling(kid.portrait().copy(mood=Mood.proud,pose=Pose.wave),Modifier.size(208.dp),act=Act.CHEER)
                Doodle("star",Modifier.align(Alignment.TopEnd).padding(14.dp).size(39.dp))
                Doodle("heart",Modifier.align(Alignment.BottomStart).padding(21.dp).size(37.dp))
            }
            Text("${kid.name} · ${up.newStage.label()}",style=type.headlineMedium)
            Text(up.celebrationNote,style=type.bodyLarge)
            for(a in up.unlockedAccessories.filter { it!=Accessory.none }) Tag("Unlocked · ${a.label()}",p.butter,"crown")
            Continue("A big squeeze") { close() }
        }
        game!=null -> BoxWithConstraints(Modifier.fillMaxSize()) {
            val availableHeight=maxHeight-WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
            Sheet(home.catalog.option(game.name)?.label ?: game.label(),if(game==Game.star_catch) "star" else "blocks",wide,::close,game=true) {
            MiniGame(home,game,kid,availableHeight)
            }
        }
        panel==Panel.Notes -> Sheet("Fridge notes","note",wide,::close) { Notes(home,kid) }
        panel==Panel.Coins -> CoinJarSheet(home,wide)
        panel==Panel.Clothes -> Sheet("Wardrobe","crown",wide,::close) { Wardrobe(home,kid) }
        panel==Panel.Decor -> Sheet("Decorate","decor",wide,::close) { Decorate(home,kid,time) }
        panel!=null -> {
            val (title,icon)=when(panel) {
                Panel.Food -> "In the kitchen" to "feed"
                Panel.Bath -> "Splish, splash!" to "bath"
                Panel.Bedtime -> "Under the quilt" to "moon"
                Panel.Play -> "Let’s play" to "play"
                Panel.Cuddle -> "Come here, you" to "heart"
                else -> "A cozy little nest" to "egg"
            }
            // Keyed, because one drawer can lead straight into another.
            Sheet(title,icon,wide,::close) { key(panel) { Activities(home,kid,panel) } }
        }
    }
}

@Composable
private fun Activities(home: Family,kid: KidSummary,panel: Panel) {
    val cat=home.catalog
    val groups=when (panel) {
        Panel.Food -> listOf("foods")
        Panel.Bath -> listOf("bath_routines")
        Panel.Bedtime -> listOf("sleep_routines")
        // An egg can't hear about it yet, but anyone may still play for the jar.
        Panel.Play -> if(kid.stage==Stage.egg) listOf("minigames")
            else listOf("minigames","play","art_and_learning","adventures","comfort_actions")
        Panel.Cuddle -> listOf("comfort_actions")
        else -> listOf("egg_care","comfort_actions","sleep_routines")
    }
    val p=palette
    var note by remember { mutableStateOf("") }
    var theme by remember { mutableStateOf("") }
    var section by remember { mutableStateOf(groups.first()) }
    if (groups.size>1) Wrap {
        for (group in groups) {
            val label=when(group) {
                "minigames" -> "Games"
                "play" -> "Play"
                "art_and_learning" -> "Make & learn"
                "adventures" -> "Explore"
                "comfort_actions" -> "Cuddle"
                "sleep_routines" -> "Story"
                else -> "Nest"
            }
            Pill(label,group==section,compact=true) { section=group }
        }
    }
    val options=cat[section].filter {
        (kid.stage!=Stage.egg || it.game!=null || it.action in listOf(Action.warm_egg,Action.story,Action.comfort,Action.chat)) &&
            (it.action!=Action.wake || kid.isSleeping)
    }.sortedBy {
        // Never by what's affordable: rows mustn't trade places while the jar changes under a finger.
        when {
            it.action==Action.wake -> 0
            it.suits(kid) -> 1
            it.annoys(kid) || it.id=="music_jam" -> 4
            it.cost==0 -> 2
            else -> 3
        }
    }
    val profile=kid.speciesProfile
    if(profile!=null && panel in listOf(Panel.Food,Panel.Bath,Panel.Bedtime) && profile.careTip.isNotBlank())
        Row(Modifier.semantics(mergeDescendants=true) {},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            Doodle(if(panel==Panel.Bath) profile.bathStyle.motif else profile.sleepSchedule.motif,Modifier.size(32.dp))
            Text(profile.careTip,style=type.labelLarge,modifier=Modifier.weight(1f))
        }
    val coins=home.coins
    if(coins!=null && options.any { !home.affords(it) }) Paper(color=p.butter) {
        Row(Modifier.padding(horizontal=12.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            Doodle("jar",Modifier.size(37.dp))
            Text(if(coins==0) "The jar is empty. Everything free still works!" else "${coins(coins)} left. Everything free still works!",style=type.labelLarge,modifier=Modifier.weight(1f))
            Pill("Play games to earn coins",true,Modifier.weight(1f),compact=true,enabled=!home.busy) { home.playForCoins() }
        }
    }
    if(section=="sleep_routines") {
        Field("Story theme (optional)",theme,"Choose one or make one up…") { if(it.length<=2000) theme=it }
        Wrap {
            for(choice in listOf("Space picnic","Tiny dragon","Rainy day")) Pill(choice,choice==theme,compact=true) {
                theme=if(choice==theme) "" else choice
            }
        }
    } else if(section!="minigames") {
        val teach=section=="art_and_learning"
        Field(if(teach) "Word, question or idea" else "A note for ${kid.name} (optional)",
            note,if(teach) "Bumblebee" else "Made with love…") { if(it.length<=2000) note=it }
    }
    for ((index,option) in options.withIndex()) {
        val game=option.game
        val shape=RoundedCornerShape(22.dp)
        val affordable=home.affords(option)
        val loved=option.suits(kid)
        Row(Modifier.fillMaxWidth().clip(shape).background(if(affordable) p.card else p.paper)
            .border(p.borderWidth,if(loved && affordable) p.primary else p.edge,shape)
            .semantics { if(!affordable) stateDescription="${option.cost-(coins ?: 0)} more coins to go" }
            .clickable(enabled=!home.busy && affordable,role=Role.Button) {
                if(game!=null) {
                    home.panel=null
                    home.game=game
                } else {
                    val message=when {
                        option.action==Action.story -> theme
                        section=="sleep_routines" || section=="minigames" -> null
                        else -> note
                    }
                    home.care(option.interaction(message))
                }
            }.padding(11.dp), verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)) {
            val dim=if(affordable) 1f else .5f
            Box(Modifier.size(51.dp).alpha(dim).background(p.tints[(index+4)%6],CircleShape),contentAlignment=Alignment.Center) {
                Doodle(option.icon,Modifier.size(38.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(option.label,style=type.titleMedium,color=if(affordable) p.ink else p.quiet)
                Text(option.description,style=type.bodyMedium,color=p.quiet)
                FlowRow(Modifier.padding(top=4.dp),horizontalArrangement=Arrangement.spacedBy(5.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    if(loved) Tag("Loves this!",p.rose,"heart")
                    if(option.annoys(kid)) Tag("Not a favorite",p.paper)
                    if(coins!=null) when {
                        game!=null -> Tag("Earns coins",p.butter,"coin")
                        option.cost==0 -> Tag("Free",p.sage)
                        affordable -> Tag(coins(option.cost),p.butter,"coin")
                        else -> Tag("${coins(option.cost)} · ${option.cost-coins} to go",p.butter,"coin")
                    }
                    if(game!=null) Tag(when(game) {
                        Game.peek_a_boo -> "6 peeks"
                        Game.star_catch -> "15 seconds"
                        else -> "Up to 9 blocks"
                    },p.card)
                }
            }
            if(affordable) Text("›",style=type.headlineMedium,color=p.primary)
        }
    }
}

@Composable
private fun Wardrobe(home: Family,kid: KidSummary) {
    var coat by remember { mutableStateOf(kid.coat) }
    var name by remember { mutableStateOf(kid.name) }
    var gear by remember { mutableStateOf(kid.equippedAccessory) }
    val choices=kid.unlockedAccessories+Accessory.none
    val p=palette
    // In front of the mirror: pleased with whatever is new, and then showing off in it.
    var pleased by remember { mutableStateOf(false) }
    LaunchedEffect(coat,gear) {
        if (pleased || coat!=kid.coat || gear!=kid.equippedAccessory) {
            pleased=true
            delay(1900)
            pleased=false
        }
    }
    Box(Modifier.fillMaxWidth().background(p.sky,RoundedCornerShape(24.dp)),contentAlignment=Alignment.Center) {
        Kinling(kid.portrait().copy(coat=coat,accessory=gear),Modifier.size(158.dp),act=if(pleased) Act.CHEER else Act.SHOW)
    }
    Field("Name",name,"A little name") { if(it.length<=20) name=it }
    Text("Coat",style=type.titleMedium)
    Wrap {
        for(c in Coat.entries) Pill(c.label(),c==coat,compact=true,ground=p.wash(Color(Pigment.coat[c.ordinal]))) { coat=c }
    }
    Text("Dress up",style=type.titleMedium)
    Wrap {
        for (a in choices.distinct()) Pill(a.label(),gear==a,compact=true) { gear=a }
    }
    Feedback(home.error)
    Continue("Save changes",!home.busy && name.isNotBlank()) {
        if(name.trim()==kid.name && coat==kid.coat && gear==kid.equippedAccessory) home.panel=null
        else home.patch(KidPatch(name.trim().takeUnless { it==kid.name },coat=coat.takeUnless { it==kid.coat },
            accessory=gear.takeUnless { it==kid.equippedAccessory }))
    }
    val locked=Accessory.entries.filterNot { it in choices }
    if (locked.isNotEmpty()) Text("Still growing into…",style=type.titleLarge)
    for(a in locked) Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
        Kinling(kid.portrait().copy(stage=Stage.toddler,pose=Pose.idle,accessory=a),Modifier.size(60.dp),frozen)
        Column {
            Text(a.label(),style=type.labelMedium)
            Text(home.catalog.hints[a.name].orEmpty(),style=type.bodyMedium,color=p.quiet)
        }
    }
}
