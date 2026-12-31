package dev.dyna.kinling.ui.nursery

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*
import kotlinx.coroutines.*

/** Input and drawing share a 340 × 320 board. Only taps, rounds and whole seconds change the HUD. */
internal class Round(val game: Game) {
    var playing by mutableStateOf(false)
    var finished by mutableStateOf(false)
    var score by mutableIntStateOf(0)
    var count by mutableIntStateOf(1)
    var seconds by mutableIntStateOf(15)
    var cue by mutableStateOf("Ready?")
    var time by mutableFloatStateOf(0f)
    private var start=0f
    private var peeked=false
    val blocks=FloatArray(9)
    private var dropAt=-1f
    private var dropX=0f
    var toppled=false
    val sparks=FloatArray(6) { -1f }
    val peekDelay get()=.7f+(count*7%5)*.2f
    val age get()=time-start
    val open get()=age>=peekDelay
    val reveal get()=if(!playing && !finished) .82f else ((age-peekDelay+.14f)/.25f).coerceIn(0f,1f)
    val fall get()=if(dropAt<0f) 0f else ((time-dropAt)/.36f).coerceIn(0f,1f)
    val blockX get()=if(dropAt>=0f) dropX else 170f + 107f*sin(time*(1.5f+score*.12f))
    val wobble get()=sin(time*2.5f)*(2+score*.5f)
    fun starX(i: Int) = 58f+(i%3)*111f+23f*sin(time*.95f+i*3.3f)
    fun starY(i: Int) = 58f+(i/3)*98f+20f*cos(time*1.15f+i*1.8f)
    fun begin() {
        playing=true
        cue=when(game) {
            Game.peek_a_boo -> "Shhh…"
            Game.block_tower -> "Aim for the cushion"
            else -> "Gather the lights"
        }
    }
    private fun end() {
        playing=false
        finished=true
        if(game!=Game.block_tower) cue=if(score>0) "We did it!" else "Big hugs!"
    }
    fun tick(delta: Float): Cue? {
        if(!playing) return null
        time+=delta
        when(game) {
            Game.peek_a_boo -> {
                if (age >= peekDelay+1.65f) {
                    if(count==6) end()
                    else {
                        count++
                        start=time
                        peeked=false
                        cue="Shhh…"
                    }
                } else if(open && !peeked) cue="Peek now!"
            }
            Game.block_tower -> {
                if(toppled && age>=.86f) end()
                else if (!toppled && fall>=1f) {
                    val target=if(score==0) 170f else blocks[score-1]+wobble
                    if (abs(target-dropX)>if(score==0) 87f else 53f) {
                        toppled=true
                        start=time
                        cue="Tiiiimber!"
                        return Cue.Giggle
                    }
                    blocks[score++]=dropX
                    dropAt=-1f
                    cue=if(score==9) "All the way up!" else "One more?"
                    if(score==9) end()
                    return Cue.Drop
                }
            }
            Game.star_catch -> {
                seconds=ceil(15f-time).toInt().coerceAtLeast(0)
                if(time>=15f) end()
            }
            else -> Unit
        }
        return null
    }

    fun tap(x: Float=170f,y: Float=160f): Cue? {
        if (!playing) return null
        when(game) {
            Game.peek_a_boo -> if(!peeked) {
                if (!open) {
                    cue="Wait for the ears…"
                    return null
                }
                peeked=true
                score++
                cue="Found me!"
                start=time-peekDelay-1f
                return Cue.Giggle
            }
            Game.block_tower -> if(dropAt<0f && !toppled) {
                dropX=blockX
                dropAt=time
            }
            Game.star_catch -> for (i in sparks.indices) {
                val dx=x-starX(i)
                val dy=y-starY(i)
                if(time-sparks[i]>.85f && dx*dx+dy*dy<=37f*37f) {
                    sparks[i]=time
                    score++
                    return Cue.Chime
                }
            }
            else -> Unit
        }
        return null
    }
    fun result(): GameResult {
        check(finished)
        val detail=when(game) {
            Game.peek_a_boo -> "Found you $score times in six rounds of peek-a-boo!"
            Game.block_tower -> "Stacked $score blocks " + if(toppled) "before a giggly topple!" else "all the way to the top!"
            else -> "Caught $score glowing stars together in 15 seconds."
        }
        return GameResult(game,score,detail)
    }
}

@Composable
internal fun MiniGame(game: Game,kid: KidSummary,sound: (Cue)->Unit,height: Dp,share: (GameResult)->Unit) {
    var round by remember(game) { mutableStateOf(Round(game)) }
    val p=palette
    val life=LocalLifecycleOwner.current.lifecycle
    val lively=LocalMotion.current==Motion.LIVELY
    val board=remember(kid,p) { GameArt(kid,p) }
    val focused=LocalWindowInfo.current.isWindowFocused
    // The gesture detector outlives recomposition, so it must not capture one frame's focus.
    val liveFocused by rememberUpdatedState(focused)
    if(round.playing && focused) LaunchedEffect(round,life) {
        life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            withContext(Dispatchers.Main.immediate) {
                var last=0L
                while(round.playing) {
                    withFrameMillis { now ->
                        if(last!=0L) round.tick((now-last).coerceAtMost(100)/1000f)?.let(sound)
                        last=now
                    }
                    // Yield between frames so taps and focus changes are delivered promptly.
                    delay(16)
                }
            }
        }
    }
    val description=when(game) {
        Game.peek_a_boo -> "Tap when ${kid.name} peeks out. Six little surprises!"
        Game.block_tower -> "Tap to drop a block. Keep the next one over the stack."
        else -> "Tap the drifting stars. How many can we gather in 15 seconds?"
    }
    val status: @Composable ()->Unit = {
    Text(description,style=type.bodyLarge)
    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Tag(when(game) {
            Game.peek_a_boo -> "Peek ${round.count} / 6"
            Game.block_tower -> "${round.score} / 9 blocks"
            else -> "${round.seconds}s left"
        },p.butter,"star")
        Text(round.cue,style=type.labelLarge,color=p.primary,modifier=Modifier.padding(vertical=3.dp))
        if(game!=Game.block_tower) Tag("${round.score}",p.rose,"heart")
    }
    }
    fun tap(x:Float,y:Float) { if(liveFocused) round.tap(x,y)?.let(sound) }
    val playfield: @Composable ()->Unit = {
    Canvas(Modifier.fillMaxWidth().aspectRatio(340f/320f).clip(RoundedCornerShape(24.dp))
        .semantics {
            contentDescription="Play. $description"
            if(game==Game.star_catch) customActions=List(6) { i ->
                CustomAccessibilityAction("Catch star ${i+1}") { tap(round.starX(i),round.starY(i)); true }
            } else onClick { tap(170f,160f); true }
        }
        .pointerInput(round) { detectTapGestures { tap(it.x*340/size.width,it.y*320/size.height) } }) {
        board.draw(drawContext.canvas.nativeCanvas, size.width/340, round, lively)
    }
    }
    val controls: @Composable ()->Unit = {
    when {
        round.finished -> {
            Text(round.result().detail,style=type.titleMedium,textAlign=TextAlign.Center)
            Continue("Tell ${kid.name} about it") { share(round.result()) }
            BackLink("Play again") { round=Round(game) }
        }
        !round.playing -> Continue("Start playing") { round.begin() }
        !focused -> Text("Paused · come back when you’re ready.",style=type.labelMedium)
        else -> Text("Playing with ${kid.name}",style=type.labelMedium,color=p.primary)
    }
    }
    // Keep the entire board visible even in short Waydroid windows.
    val boardLimit=(height-116.dp).coerceIn(200.dp,414.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if(maxWidth>=480.dp) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(17.dp),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.width(minOf(boardLimit,this@BoxWithConstraints.maxWidth*.56f))) { playfield() }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    status()
                    controls()
                }
            }
        } else Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            status()
            Box(Modifier.widthIn(max=(height-260.dp).coerceIn(240.dp,460.dp)).align(Alignment.CenterHorizontally)) { playfield() }
            controls()
        }
    }
}

private class GameArt(kid: KidSummary,p: Palette): Sketch(p) {
    private val peek=KinlingArt(kid.portrait().copy(pose=Pose.peek,mood=Mood.curious),p)
    private val cheer=KinlingArt(kid.portrait().copy(pose=Pose.bounce,mood=Mood.excited),p)
    private val skyWash=wash(P.night,P.dusk,0f,300f)
    private val blocks=intArrayOf(rose,butter,sky,sage,lilac,peach)
    fun draw(canvas: android.graphics.Canvas,scale: Float,r: Round,lively: Boolean) {
        c=canvas
        val t=if(lively) r.time else 0f
        at(0f,0f,scale) {
            when(r.game) {
                Game.peek_a_boo -> {
                    box(0f,0f,340f,320f,0f,butter)
                    for(i in 0..14) star((i*83%340).toFloat(),(i*61%300).toFloat(),.67f,card)
                    val art=if(r.cue=="Found me!") cheer else peek
                    art.draw(c,340f,310f,t)
                    at(170f,0f) {
                        both {
                            at(r.reveal*122f,0f) {
                                box(-6f,-10f,200f,345f,13f,rose,rim,3f)
                                for(i in 0..3) {
                                    val x=16f+i*46
                                    dash(x,0f,x,320f,fade(P.berry,60),15f)
                                    for(j in 0..4) daisy(x,28f+j*62,.58f)
                                }
                                oval(8f,199f,12f,15f,card,rim,2f)
                            }
                        }
                    }
                }
                Game.block_tower -> {
                    box(0f,0f,340f,320f,0f,sky)
                    for(i in 0..9) shine(i*71%317f,i*137%291f,1.05f)
                    at(4f,200f) { (if(r.toppled || r.finished) cheer else peek).draw(c,115f,115f,t) }
                    box(0f,294f,340f,27f,0f,sage)
                    box(76f,280f,188f,24f,12f,rose,rim,3f)
                    val spill=if(r.toppled) (r.age/.85f).coerceAtMost(1f) else 0f
                    for(i in 0..r.score.coerceAtMost(8)) {
                        val next=i==r.score
                        val h=267f-i*26
                        val y=if(next) 24f+(h-24f)*r.fall*r.fall else h
                        val x=if(next) r.blockX else r.blocks[i]+r.wobble
                        at(x+spill*(if(i%2==0) 51 else -56),y+spill*spill*(274-y),
                            angle=spill*(i*31+22)+(if(next) 0f else r.wobble*.39f)) {
                            box(-44f,-13f,88f,26f,5f,blocks[i%6],rim,2.4f)
                            dash(-36f,-7f,34f,-7f,fade(card,173),3f)
                            if(i%2==0) star(0f,0f,.54f,P.marigold,6f,rim) else heart(0f,0f,.6f,P.coral)
                        }
                    }
                }
                else -> {
                    box(0f,0f,340f,320f,0f,P.night,shader=skyWash)
                    for(i in 0..76) shine((i*i*17+i*79)%339f,(i*i*31+i*47)%310f,.12f+(i%5)*.04f,fade(card,145))
                    oval(170f,347f,253f,92f,P.twilight)
                    for(i in 0..17) {
                        val x=(i*43%337).toFloat()
                        leaf(x,322f,.7f+i%4*.41f, -24f,P.moss)
                        if(i%2==1) daisy(x,286f+i%5*7,.5f,butter)
                    }
                    at(103f,185f) { cheer.draw(c,134f,134f,t) }
                    for(i in r.sparks.indices) {
                        val elapsed=r.time-r.sparks[i]
                        at(r.starX(i),r.starY(i),angle=12f*sin(t+i)) {
                            if(elapsed>.85f) {
                                for(j in 0..3) oval(0f,0f,36f-j*4,36f-j*4,fade(P.lemon,21+j*7))
                                star(0f,0f,1.28f,P.lemon,0f,P.marigold)
                                both { oval(6f,2f,1.6f,2.8f,rim) }
                                stroke("M-2,6 Q0,9 2,6",rim,1.4f)
                            } else for(j in 0..5) at(0f,0f,angle=j*60f) {
                                shine(0f,13f+elapsed*37f,.73f*(1-elapsed))
                            }
                        }
                    }
                }
            }
        }
    }
}
