package dev.dyna.kinling.ui.nursery

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.nullblock.ui.components.shrunk
import kotlin.math.min

/** What can be done up, one at a time, so the room never has to leave the page to make space for the choices. */
internal enum class Shelf(val icon:String) {
    FLOOR("rug"),
    LIGHTS("lantern"),
    CORNER("blocks"),
}

private fun Shelf.title(room:Room)=when(this) {
    Shelf.FLOOR -> when(room) {
        Room.nursery -> "Rug"
        Room.kitchen -> "Runner"
        Room.bath -> "Mat"
        Room.backyard -> "Blanket"
    }
    Shelf.LIGHTS -> "Lights"
    Shelf.CORNER -> "Corner"
}

/** The room as it is, and what else it could be. Every tap is already done: here, in the nursery and on the home screen. */
@Composable
internal fun Decorate(home:Family,kid:KidSummary,time:Daylight) {
    val p=palette
    val store=home.store
    val room=home.pendingRoom ?: kid.room
    val decor=store.decor(room)
    val still=LocalMotion.current==Motion.STILL
    val impulse=remember(room) { RoomImpulse() }
    var shelf by rememberSaveable { mutableStateOf(Shelf.FLOOR) }
    fun put(value:RoomDecor,cue:Cue,prop:RoomProp?) {
        store.decorate(room,value)
        // Whatever is new says hello.
        if(prop!=null && !still) impulse.tap(prop)
        home.sound(cue)
    }
    // No hangout: it stands still for the picture. A bat's rope reaches the ceiling of this room as it does in any other.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // No higher than that, or a wide window would have to scroll for the second row of choices.
        Playroom(room,time,kid.portrait(),Modifier.fillMaxWidth().height(minOf(maxWidth/2.1f,176.dp)).clip(RoundedCornerShape(24.dp))
            .border(p.borderWidth,p.edge,RoundedCornerShape(24.dp)),weather=store.weather,impulse=impulse,decor=decor)
        Tag(room.label(),p.card,modifier=Modifier.padding(10.dp))
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val style=shrunk(Shelf.entries.map { it.title(room) },type.labelMedium,(maxWidth-12.dp)/3-48.dp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            for(one in Shelf.entries) {
                val open=one==shelf
                Row(Modifier.weight(1f).heightIn(min=46.dp).clip(CircleShape).background(if(open) p.chosen else p.card)
                    .border(if(open) 2.dp else p.borderWidth,if(open) p.primary else p.edge,CircleShape)
                    .semantics { selected=open }
                    .clickable(role=Role.Tab) { shelf=one; home.sound(Cue.Drop) },
                    Arrangement.spacedBy(5.dp,Alignment.CenterHorizontally),Alignment.CenterVertically) {
                    Doodle(one.icon,Modifier.size(26.dp))
                    Text(one.title(room),style=style,color=p.legible(p.ink,if(open) p.chosen else p.card),maxLines=1)
                }
            }
        }
    }
    // Nobody should have to wait until tonight to find out why nothing happened.
    val lit=p.isDark || time==Daylight.Evening || time==Daylight.Night
    Row(Modifier.fillMaxWidth().heightIn(min=46.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
        Text(when(shelf) {
            Shelf.FLOOR -> decor.rug.line
            Shelf.LIGHTS -> if(lit) decor.lamp.line else if(room!=Room.kitchen && decor.lamp==RoomDecor.classic(room).lamp) "They come out after dark" else "They light up after dark"
            Shelf.CORNER -> decor.toy.line
        },style=type.labelMedium,color=p.legible(p.quiet,p.paper),modifier=Modifier.weight(1f))
        if(decor!=RoomDecor.classic(room)) Pill("Reset room",false,compact=true) { put(RoomDecor.classic(room),Cue.Rustle,null) }
    }
    when(shelf) {
        Shelf.FLOOR -> {
            // Floorboards, or the grass a picnic is on.
            val floor=(if(room==Room.backyard) tint(p.sage.toArgb(),Pigment.grass,.47f) else Pigment.toast).let { Color(if(p.isDark) tint(it,p.deep.toArgb(),.5f) else it) }
            Cells(RugStyle.entries,108.dp) { rug,cell ->
                Choice(rug.label,rug==decor.rug,floor,{ showRug() },300f,362f,470f,146f,room,decor.copy(rug=rug),cell) {
                    put(decor.copy(rug=rug),Cue.Drop,null)
                }
            }
        }
        Shelf.LIGHTS -> {
            Cells(LampStyle.entries,108.dp) { lamp,cell ->
                Choice(lamp.label,lamp==decor.lamp,Color(Pigment.twilight),{ showLamps() },0f,-2f,166f,66f,room,decor.copy(lamp=lamp),cell) {
                    put(decor.copy(lamp=lamp),Cue.Star,if(room==Room.backyard) RoomProp.TREE else RoomProp.WINDOW)
                }
            }
        }
        Shelf.CORNER -> {
            Cells(RoomToy.entries,84.dp) { toy,cell ->
                Choice(toy.label,toy==decor.toy,p.tints[toy.ordinal],{ showToy() },CORNER_X,CORNER_Y-41f,138f,108f,room,decor.copy(toy=toy),cell) {
                    put(decor.copy(toy=toy),toy.prop?.cue ?: Cue.Drop,toy.prop)
                }
            }
        }
    }
}

/** One thing to put into the room, painted by the same hand that paints the room: [b] by [h] of its units around a place. */
@Composable
private fun Choice(name:String,chosen:Boolean,ground:Color,paint:RoomLife.()->Unit,x:Float,y:Float,b:Float,h:Float,room:Room,decor:RoomDecor,modifier:Modifier,choose:()->Unit) {
    val p=palette
    val shape=RoundedCornerShape(16.dp)
    val art=remember(p,room,decor) { RoomLife(room,Daylight.Night,p,SpaceWeather.BREEZY,decor) }
    Column(modifier.clip(shape).background(if(chosen) p.chosen else p.card)
        .border(if(chosen) 3.dp else p.borderWidth,if(chosen) p.primary else p.edge,shape)
        .semantics { selected=chosen }
        .clickable(role=Role.RadioButton,onClick=choose).padding(6.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        // Painted once, like the themes in Settings.
        Canvas(Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(11.dp)).background(ground).graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen }) {
            val s=min(size.width/b,size.height/h)
            art.c=drawContext.canvas.nativeCanvas
            art.at(size.width/2-x*s,size.height/2-y*s,s) { art.paint() }
        }
        Box(Modifier.weight(1f).heightIn(min=23.dp),contentAlignment=Alignment.Center) {
            Text(name,style=type.labelSmall,textAlign=TextAlign.Center,color=p.legible(p.ink,if(chosen) p.chosen else p.card))
        }
    }
}
