package dev.dyna.kinling.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import java.time.*
import java.time.format.DateTimeFormatter

internal fun String.words() = replace('_',' ').replaceFirstChar { it.titlecase() }
internal fun timestamp(value: String) = runCatching {
    Instant.parse(value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d · h:mm a"))
}.getOrDefault(value)
/** Never breaks between the month and the day. */
internal fun day(value: String) = runCatching {
    Instant.parse(value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM\u00a0d"))
}.getOrNull()
internal fun ago(value: String?, now: Instant = Instant.now()): String {
    val minutes = runCatching { Duration.between(Instant.parse(value), now).toMinutes() }.getOrNull() ?: return ""
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 1440 -> "${minutes/60}h ago"
        else -> "${minutes/1440}d ago"
    }
}

@Composable
internal fun Doodle(tag: String?, modifier: Modifier = Modifier.size(30.dp)) {
    val p = palette
    val brush = remember(p) { Sketch(p) }
    Canvas(modifier) {
        with(brush) {
            c = drawContext.canvas.nativeCanvas
            at(size.width/2, size.height/2, size.minDimension/52f, angle = -6f) { doodle(tag) }
        }
    }
}

/** Every small picture in the app, about 40 units across. An unknown tag gets a friendly face. */
internal fun Sketch.doodle(tag: String?) {
    when (tag) {
        "nom","pancake","feed","kitchen" -> {
            oval(0f,12f,23f,9f,sky,rim,2f)
            for (i in 0..2) {
                val y = 9f-7*i
                oval(0f,y,18f,8f,P.toast,rim,2.4f)
                oval(0f,y-2f,16f,6f,butter)
            }
            shape("M-13,-7 Q-2,-16 12,-8 Q19,-4 11,-2 V5 Q8,10 6,3 V-2 L-11,-3Z",P.marigold)
            box(-7f,-15f,13f,9f,3f,P.lemon,P.caramel,1.6f)
        }
        "bath","splash","puddle","duck" -> {
            oval(0f,8f,17f,12f,P.lemon,rim,2.5f)
            oval(7f,-4f,11f,11f,P.lemon,rim,2.5f)
            oval(10f,-6f,1.8f,2f,ink)
            oval(19f,-2f,5f,3f,P.apricot,rim,1.6f)
            stroke("M-12,4 Q-4,15 2,6",P.marigold,3f)
            bubble(-10f,-12f,.56f)
            bubble(-18f,0f,.38f)
        }
        "play","blocks","cheer" -> {
            box(-20f,0f,19f,19f,3f,sky,rim,2.6f)
            box(0f,0f,19f,19f,3f,rose,rim,2.6f)
            box(-8f,-20f,19f,19f,3f,butter,rim,2.6f)
            star(1f,-11f,.38f,P.marigold)
            heart(10f,10f,.45f,P.berry)
            dash(-10f,6f,-10f,13f,P.lake,4f)
        }
        "clothes","crown","accessory_unlocked" -> {
            shape("M-16,14 L-21,-11 L-8,-3 L0,-18 L9,-3 L21,-11 L16,14Z",butter,rim,3f)
            dash(-14f,9f,14f,9f,P.marigold,4f)
            heart(0f,0f,.49f,P.coral)
        }
        "bell" -> {
            oval(0f,15f,6f,6f,P.marigold,rim,2f)
            oval(0f,-15f,5f,6f,P.marigold,rim,2f)
            shape("M-17,12 Q-23,10 -15,5 C-12,2 -17,-15 0,-15 C17,-15 12,2 15,5 Q23,10 17,12Z", butter,rim,3f)
            heart(0f,0f,.54f,P.coral)
        }
        "berries" -> {
            dash(7f,0f,19f,-17f,rim,5f)
            dash(7f,0f,19f,-17f,card,2.5f)
            shape("M-21,-4 H21 Q18,18 0,18 Q-18,18 -21,-4Z",sky,rim,2.6f)
            oval(0f,-4f,21f,6f,card,rim,2.2f)
            oval(-8f,-9f,7f,6f,P.dusk,rim,2f)
            oval(3f,-7f,6f,5f,P.berry,rim,2f)
            leaf(-7f,-14f,.37f,71f,P.grass,rim)
            heart(0f,9f,.48f,P.coral)
        }
        "carrot" -> at(0f,1f,angle=25f) {
            for(i in -1..1) leaf(0f,-7f,.43f,i*37f,P.grass,rim)
            shape("M-10,-5 C-13,-14 12,-15 10,-5 Q4,22 0,22 Q-4,22 -10,-5Z",P.apricot,rim,2.6f)
            stroke("M-9,-3 L-3,-3 M7,2 L2,2 M-5,9 L-1,9",rim,1.8f)
        }
        "dumpling" -> {
            oval(0f,13f,22f,7f,sage,rim,2f)
            shape("M-20,7 Q-13,-7 -5,-8 Q-1,-15 5,-8 Q18,-4 20,7 Q19,16 0,16 Q-18,16 -20,7Z",P.milk,rim,2.4f)
            stroke("M-4,-7 L-10,2 M0,-9 L-2,1 M4,-8 L10,1",P.caramel,2.5f)
            stroke("M-10,-12 Q-15,-16 -10,-20 M8,-12 Q13,-17 8,-21",P.slate,2f)
            both { oval(7f,6f,1.6f,2f,rim) }
            stroke("M-3,8 Q0,12 3,8",rim,1.6f)
        }
        "milk" -> {
            shape("M-11,-17 H2 L12,-9 V19 H-17 V-9Z",card,rim,2.5f)
            shape("M-11,-17 H2 L12,-9 H-17Z",sky,rim,2f)
            box(-11f,-22f,14f,6f,2f,sky,rim,2f)
            heart(-3f,5f,.64f,P.coral)
            stroke("M6,-9 V18",P.denim,2f)
        }
        "peach" -> {
            shape("M-16,-1 C-26,-20 -6,-22 0,-17 C8,-22 24,-17 16,-1 V17 H-16Z",P.toast,rim,2.6f)
            box(-12f,-10f,24f,23f,4f,P.milk)
            shape("M-12,-3 Q-8,19 9,5 Q-6,4 -4,-8Z",P.apricot,P.crust,1.8f)
            leaf(2f,-1f,.42f,41f,P.grass,rim)
        }
        "pebble" -> {
            oval(0f,5f,16f,15f,P.denim,rim,2.5f)
            leaf(0f,-8f,.5f,55f,P.grass,rim)
            oval(-6f,1f,3f,4f,card)
        }
        "cocoa","teacup" -> {
            oval(13f,4f,9f,10f,card,rim,3f)
            box(-17f,-8f,30f,28f,8f,sky,rim,3f)
            heart(-2f,6f,.65f,P.coral)
            if(tag=="cocoa") {
                oval(-2f,-8f,14f,4.1f,P.crust,rim,1.4f)
                box(-10f,-13f,8f,7f,2f,card,rim,1.4f)
                box(0f,-12f,7f,6f,2f,card,rim,1.4f)
            }
            stroke("M-6,-13 Q-11,-16 -6,-21 M4,-13 Q9,-17 4,-21",P.slate,2.2f)
        }
        "egg","nest" -> {
            shape("M-16,6 C-16,-6 -8,-21 0,-21 C9,-21 16,-6 16,6 C16,26 -16,26 -16,6Z",card,rim,2.6f)
            heart(0f,4f,.66f,P.coral)
        }
        "moon","bedtime","sleep","yawn","nursery" -> {
            shape("M4,-19 Q-4,5 20,5 C6,33 -28,12 -16,-9 Q-8,-22 4,-19Z",P.lemon,rim,2.7f)
            star(13f,-10f,.52f,rose,12f,rim)
            oval(-8f,4f,2f,2f,ink)
        }
        "leaf","backyard","personality_shifted" -> {
            leaf(-10f,17f,1.1f,35f,P.grass,rim)
            daisy(-11f,-9f,.56f)
        }
        "note","fridge_note_left" -> {
            box(-18f,-15f,36f,31f,4f,card,rim,2.5f)
            stroke("M-16,-11 L0,3 L16,-11",rim,2.4f)
            heart(0f,5f,.7f,P.coral)
        }
        "heart","hug","blush","cozy","comfort","parent_memory_added","parent_memory_updated","bond_updated","plushie" -> heart(0f,1f,1.53f,P.coral,-5f,rim)
        "towel","quilt","fort" -> {
            box(-19f,-13f,38f,29f,6f,rose,rim,2.6f)
            for (i in 0..2) dash(-12f+i*12,-8f,-12f+i*12,10f,card,2.4f)
            heart(0f,0f,.72f,P.berry)
        }
        "toothbrush" -> at(0f,0f,angle=35f) {
            box(-6f,-21f,8f,44f,4f,sky,rim,2.6f)
            for(i in 0..3) dash(3f,-17f+i*4,11f,-17f+i*4,rim,4f)
            box(2f,-19f,11f,16f,3f,card,rim,1.6f)
            bubble(15f,3f,.47f)
        }
        "star","sparkle","favorite_learned","milestone_added" -> star(0f,0f,1.22f,P.lemon,8f,rim)
        "cloud","think","parent_memory_forgotten","widget_thought_set" -> {
            shape("M-15,10 Q-26,2 -15,-6 Q-9,-20 5,-9 Q18,-11 17,0 Q26,13 -15,10Z",card,rim,2.5f)
            heart(0f,2f,.52f,P.pink)
        }
        "decor" -> {
            // A paint roller, and the colour it has just been through.
            stroke("M17,-13 H21 V-1 H2 V6",rim,3.2f)
            box(-19f,-20f,36f,14f,5f,rose,rim,2.6f)
            stroke("M-13,-15 H7",P.icing,2.6f)
            box(-2.5f,5f,9f,17f,4f,P.caramel,rim,2.4f)
            shape("M-18,-3 H-6 V7 Q-9,11 -12,7 V10 Q-15,15 -18,10Z",P.coral,rim,1.8f)
        }
        "rug" -> {
            for(i in -3..3) for(side in -1..1 step 2) dash(side*19f,i*3.6f,side*23.5f,i*3.9f,rim,2.2f)
            box(-19f,-14f,38f,28f,5f,butter,rim,2.6f)
            box(-13.5f,-9f,27f,18f,3f,rose,fade(rim,150),1.5f)
            star(0f,0f,.5f,P.lemon)
        }
        "lantern" -> {
            dash(0f,-22f,0f,-15f,rim,2.6f)
            shape("M-12,-11 H12 Q21,1 12,13 H-12 Q-21,1 -12,-11Z",P.lemon,rim,2.6f)
            stroke("M-5,-10 Q-10,1 -5,12 M5,-10 Q10,1 5,12",P.marigold,2f)
            box(-9f,-16f,18f,6f,2f,P.coral,rim,2.2f)
            box(-8f,12f,16f,5f,2f,P.coral,rim,2.2f)
            dash(0f,17f,0f,23f,P.coral,3f)
        }
        "gamepad" -> {
            shape("M-11,-10 H11 C22,-10 24,13 16,14 C11,14 10,7 5,7 H-5 C-10,7 -11,14 -16,14 C-24,13 -22,-10 -11,-10Z",lilac,rim,2.6f)
            dash(-11f,-5f,-11f,4f,rim,3f)
            dash(-15.5f,-.5f,-6.5f,-.5f,rim,3f)
            oval(9f,-3.5f,2.7f,2.7f,P.coral,rim,1.2f)
            oval(14f,1.5f,2.7f,2.7f,P.lemon,rim,1.2f)
        }
        "blank" -> for(i in 0..7) arc(0f,0f,15f,15f,i*45f,24f,rim,2.8f)
        "breezy" -> {
            for(wide in 0..1) {
                val color=if(wide==0) rim else if(p.isDark) P.dew else sky
                val weight=if(wide==0) 8.4f else 3.8f
                stroke("M-20,-5 H6 C19,-5 17,-20 7,-18 C3,-17 2,-13 5,-11 M-15,4 H14 C25,4 23,18 13,16 C10,15 9,12 11,10 M-21,13 H0",color,weight)
            }
            leaf(-13f,-8f,.42f,62f,P.grass,rim)
        }
        "rainy" -> {
            for(i in 0..2) shape("M${-11+i*11},${9+i%2*3} q5,8 0,11 q-5,-3 0,-11Z",P.dew,rim,1.8f)
            shape("M-15,6 Q-26,-2 -15,-10 Q-9,-24 5,-13 Q18,-15 17,-4 Q26,9 -15,6Z",if(p.isDark) P.denim else card,rim,2.5f)
            stroke("M-11,-9 Q-7,-15 -2,-14",P.icing,2.4f)
        }
        "petals" -> {
            for(i in 0..4) at(0f,-1f,angle=i*72f) { shape("M0,-2 C-13,-9 -9,-22 -3,-20 L0,-16 L3,-20 C9,-22 13,-9 0,-2Z",P.pink,rim,2.1f) }
            oval(0f,-1f,5f,5f,P.lemon,rim,1.8f)
        }
        "snowy" -> {
            stroke("M0,-18 V18 M-15.6,-9 L15.6,9 M-15.6,9 L15.6,-9 M-5,-16 L0,-11 L5,-16 M-5,16 L0,11 L5,16 M-17,-3 L-10,-6 L-11,-13 M17,3 L10,6 L11,13 M-17,3 L-10,6 L-11,13 M17,-3 L10,-6 L11,-13",rim,6.6f)
            stroke("M0,-18 V18 M-15.6,-9 L15.6,9 M-15.6,9 L15.6,-9 M-5,-16 L0,-11 L5,-16 M-5,16 L0,11 L5,16 M-17,-3 L-10,-6 L-11,-13 M17,3 L10,6 L11,13 M-17,3 L-10,6 L-11,13 M17,-3 L10,-6 L11,-13",if(p.isDark) P.icing else P.dew,2.8f)
        }
        else -> if(!keepsake(tag) && !treat(tag)) {
            oval(0f,0f,18f,18f,butter,rim,2.5f)
            both {
                oval(7f,-3f,2f,3f,ink)
                oval(11f,4f,4f,2f,P.pink)
            }
            stroke("M-4,4 Q0,10 4,4",rim,2f)
        }
    }
}

@Composable
internal fun Tag(text: String, color: Color, icon: String? = null, modifier: Modifier = Modifier) {
    Row(modifier.background(color, CircleShape).padding(horizontal=9.dp,vertical=4.dp),
        verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        if (icon != null) Doodle(icon,Modifier.size(18.dp))
        Text(text, style=type.labelSmall, color=palette.legible(palette.ink,color))
    }
}

@Composable
internal fun Effects(effects: List<ToolEffect>) {
    val p = palette
    if (effects.isNotEmpty()) FlowRow(horizontalArrangement=Arrangement.spacedBy(5.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        for (effect in effects) {
            val color = when(effect.type) {
                "favorite_learned","milestone_added","kid_word_coined","coins_earned" -> p.butter
                "fridge_note_left","question_queued" -> p.sky
                "personality_shifted","promise_updated" -> p.sage
                "keepsake_saved" -> p.peach
                "promise_made" -> p.lavender
                else -> p.rose
            }
            Tag(effect.summary, color, effect.type)
        }
    }
}

@Composable
internal fun Wrap(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp),content=content)
}

@Composable
internal fun Sheet(title: String, icon: String, wide: Boolean, dismiss: () -> Unit,
    center: Boolean = false, game: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val p = palette
    BackHandler { dismiss() }
    Box(Modifier.fillMaxSize(), contentAlignment=when {
        center -> Alignment.Center
        wide -> Alignment.CenterEnd
        else -> Alignment.BottomCenter
    }) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { dismiss() } })
        // The shade covers the clock, the sheet itself stays below it.
        BoxWithConstraints(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(if(center) 18.dp else 0.dp).widthIn(max=if(game && wide) 790.dp else if(wide) 460.dp else 540.dp).fillMaxWidth()) {
            val shape = when {
                center -> RoundedCornerShape(30.dp)
                wide -> RoundedCornerShape(topStart=30.dp,bottomStart=30.dp)
                else -> RoundedCornerShape(topStart=30.dp,topEnd=30.dp)
            }
            Column(Modifier.heightIn(max=maxHeight * if (wide || center || game) 1f else .88f)
                .clip(shape).background(p.paper).border(p.borderWidth,p.edge,shape)
                .pointerInput(Unit) { detectTapGestures {} }.semantics { paneTitle = title }) {
                Row(Modifier.fillMaxWidth().background(p.card).padding(start=18.dp,end=8.dp,top=6.dp,bottom=6.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Doodle(icon)
                    Text(title,style=type.titleLarge,modifier=Modifier.weight(1f))
                    BackLink("Close",dismiss)
                }
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(15.dp),
                    verticalArrangement=Arrangement.spacedBy(11.dp),content=content)
            }
        }
    }
}
