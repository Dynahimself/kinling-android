package dev.dyna.kinling.ui.nursery

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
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

@Composable
internal fun NurseryOverlay(home: Family, kid: KidSummary,wide: Boolean) {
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
                Kinling(kid.portrait().copy(mood=Mood.proud,pose=Pose.wave),Modifier.size(208.dp))
                Doodle("star",Modifier.align(Alignment.TopEnd).padding(14.dp).size(39.dp))
                Doodle("heart",Modifier.align(Alignment.BottomStart).padding(21.dp).size(37.dp))
            }
            Text("${kid.name} · ${up.newStage.label()}",style=type.headlineMedium)
            Text(up.celebrationNote,style=type.bodyLarge)
            for(a in up.unlockedAccessories.filter { it!=Accessory.none }) Tag("Unlocked · ${a.label()}",p.butter,"crown")
            Continue("A big squeeze") { close() }
        }
        game!=null -> BoxWithConstraints(Modifier.fillMaxSize()) {
            val availableHeight=maxHeight
            Sheet(home.catalog.option(game.name)?.label ?: game.label(),if(game==Game.star_catch) "star" else "blocks",wide,::close,game=true) {
            MiniGame(game,kid,home.sound,availableHeight) { home.care(it.interaction()) }
            }
        }
        panel==Panel.Notes -> Sheet("Fridge notes","note",wide,::close) { Notes(home,kid) }
        panel==Panel.Clothes -> Sheet("Wardrobe","crown",wide,::close) { Wardrobe(home,kid) }
        panel!=null -> {
            val (title,icon)=when(panel) {
                Panel.Food -> "In the kitchen" to "feed"
                Panel.Bath -> "Splish, splash!" to "bath"
                Panel.Bedtime -> "Under the quilt" to "moon"
                Panel.Play -> "Let’s play" to "play"
                else -> "A cozy little nest" to "egg"
            }
            Sheet(title,icon,wide,::close) { Activities(home,kid,panel) }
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
        Panel.Play -> listOf("minigames","play","art_and_learning","adventures","comfort_actions")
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
    val options=cat[section].filter {
        (kid.stage!=Stage.egg || it.action in listOf(Action.warm_egg,Action.story,Action.comfort,Action.chat)) &&
            (it.action!=Action.wake || kid.isSleeping)
    }.sortedBy { if(it.action==Action.wake) 0 else if(it.id=="music_jam") 2 else 1 }
    for ((index,option) in options.withIndex()) {
        val game=option.game
        val shape=RoundedCornerShape(22.dp)
        Row(Modifier.fillMaxWidth().clip(shape).background(p.card).border(p.borderWidth,p.edge,shape)
            .clickable(enabled=!home.busy,role=Role.Button) {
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
            Box(Modifier.size(51.dp).background(p.tints[(index+4)%6],CircleShape),contentAlignment=Alignment.Center) {
                Doodle(option.motif,Modifier.size(38.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(option.label,style=type.titleMedium)
                Text(option.description,style=type.bodyMedium,color=p.quiet)
                if(game!=null) Text(when(game) {
                    Game.peek_a_boo -> "6 peeks"
                    Game.star_catch -> "15 seconds"
                    else -> "Up to 9 blocks"
                },style=type.labelSmall,color=p.primary)
            }
            Text("›",style=type.headlineMedium,color=p.primary)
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
    Box(Modifier.fillMaxWidth().background(p.sky,RoundedCornerShape(24.dp)),contentAlignment=Alignment.Center) {
        Kinling(kid.portrait().copy(coat=coat,accessory=gear),Modifier.size(158.dp))
    }
    Field("Name",name,"A little name") { if(it.length<=20) name=it }
    Text("Coat",style=type.titleMedium)
    Wrap {
        for(c in Coat.entries) Pill(c.label(),c==coat,compact=true,ground=Color(Pigment.coat[c.ordinal])) { coat=c }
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
        Kinling(kid.portrait().copy(stage=Stage.toddler,accessory=a),Modifier.size(60.dp),frozen)
        Column {
            Text(a.label(),style=type.labelMedium)
            Text(home.catalog.hints[a.name].orEmpty(),style=type.bodyMedium,color=p.quiet)
        }
    }
}
