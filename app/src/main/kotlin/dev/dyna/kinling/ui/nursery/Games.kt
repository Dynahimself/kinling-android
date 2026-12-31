package dev.dyna.kinling.ui.nursery

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.dyna.kinling.R
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.*
import kotlinx.coroutines.*

/** A tick for a catch, a thump for a tumble. The phone's own touch setting still has the last word. */
internal fun View.feel(cue: Cue) {
    val kind =
        when (cue) {
            Cue.Tumble, Cue.Comet, Cue.Perfect -> HapticFeedbackConstants.LONG_PRESS
            Cue.Rustle, Cue.Fanfare, Cue.Coins, Cue.Chime -> return
            Cue.Clack -> HapticFeedbackConstants.VIRTUAL_KEY
            else -> HapticFeedbackConstants.KEYBOARD_TAP
        }
    // Desktop windows have nothing to shake, and some of them complain about being asked.
    runCatching { performHapticFeedback(kind) }
}

/** An egg can cheer along, but only a hatched kid can hear about the round afterwards. */
@Composable
internal fun MiniGame(home: Family, game: Game, kid: KidSummary, height: Dp) {
    val motion = LocalMotion.current
    var turn by remember(game) { mutableIntStateOf(0) }
    val round = remember(game, turn, motion) { Round(game, motion, turn * 31 + kid.name.hashCode()) }
    val p = palette
    val view = LocalView.current
    val context = LocalContext.current
    val life = LocalLifecycleOwner.current.lifecycle
    val board = remember(kid.portrait(), p) {
        GameArt(kid, p, runCatching { context.resources.getFont(R.font.nunito_800) }.getOrNull())
    }
    val focused = LocalWindowInfo.current.isWindowFocused
    // The gesture detector outlives recomposition, so it must not capture one frame's focus.
    val liveFocused by rememberUpdatedState(focused)
    val feel by rememberUpdatedState(home.store.haptics)
    val keys = remember { FocusRequester() }
    fun react(cue: Cue?) {
        if (cue == null) return
        home.sound(cue)
        if (feel) view.feel(cue)
    }
    // Reported once, when it ends. Leaving, replaying or telling decides who pays for it.
    var record by remember(round) { mutableStateOf(false) }
    if (round.finished) LaunchedEffect(round) {
        val before = home.store.best(game)
        record = round.score > before
        home.store.keepBest(game, round.score)
        home.finish(EarnRequest(game.name, "minigame", round.score, round.elapsed, kid.id))
    }
    if ((round.playing || round.finished) && focused) LaunchedEffect(round, life) {
        life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            withContext(Dispatchers.Main.immediate) {
                var last = 0L
                while (round.playing || round.juice.busy) {
                    withFrameMillis { now ->
                        if (last != 0L) react(round.tick((now - last).coerceAtMost(100) / 1000f))
                        last = now
                    }
                    // Yield between frames so taps and focus changes are delivered promptly.
                    delay(1)
                }
            }
        }
    }
    LaunchedEffect(round.playing) { if (round.playing) runCatching { keys.requestFocus() } }

    val description =
        when (game) {
            Game.peek_a_boo -> "Tap when ${kid.name} peeks out. Six little surprises!"
            Game.block_tower -> "Tap to drop a block. Keep the next one over the stack."
            else -> "Tap the drifting stars. How many can we gather in 15 seconds?"
        }
    val status: @Composable () -> Unit = {
        if (round.finished) Celebration(home, game, round, record)
        else {
            Text(description, style = type.bodyLarge)
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Tag(
                    when (game) {
                        Game.peek_a_boo -> "Peek ${round.count} / 6"
                        Game.block_tower -> "${round.caught} / 9 blocks"
                        else -> "${round.seconds}s left"
                    },
                    p.butter,
                    if (game == Game.block_tower) "blocks" else "star",
                )
                Tag("${round.score}", p.rose, "heart")
                if (round.streak >= 2) Tag("×${round.streak}", p.lavender, "sparkle")
                Text(round.cue, style = type.labelLarge, color = p.primary, modifier = Modifier.padding(vertical = 3.dp))
            }
        }
    }
    fun play(cue: () -> Cue?) {
        if (liveFocused) react(cue())
    }
    val playfield: @Composable () -> Unit = {
        Canvas(
            Modifier.fillMaxWidth()
                .aspectRatio(340f / 320f)
                .clip(RoundedCornerShape(24.dp))
                .border(p.borderWidth, p.edge, RoundedCornerShape(24.dp))
                .semantics {
                    contentDescription = "Play. $description"
                    if (game == Game.star_catch)
                        customActions = List(6) { i ->
                            CustomAccessibilityAction("Catch star ${i + 1}") {
                                play { round.tap(round.starX(i), round.starY(i)) }
                                true
                            }
                        }
                    else onClick {
                        play(round::act)
                        true
                    }
                }
                .onKeyEvent { event ->
                    val way =
                        when (event.key) {
                            Key.DirectionLeft -> Offsets.left
                            Key.DirectionRight -> Offsets.right
                            Key.DirectionUp -> Offsets.up
                            Key.DirectionDown -> Offsets.down
                            else -> null
                        }
                    when {
                        !round.playing -> false
                        way != null && game == Game.star_catch -> {
                            if (event.type == KeyEventType.KeyDown && liveFocused) round.steer(way.x, way.y)
                            true
                        }
                        event.key == Key.Spacebar || event.key == Key.Enter || event.key == Key.NumPadEnter -> {
                            // Holding the key down is one press.
                            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) play(round::act)
                            true
                        }
                        else -> false
                    }
                }
                .focusRequester(keys)
                .focusable()
                .pointerInput(round) {
                    // On the way down, for every finger. Waiting for the lift would make each catch feel late.
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            for (finger in event.changes) if (finger.changedToDown()) {
                                val x = finger.position.x * 340 / size.width
                                val y = finger.position.y * 320 / size.height
                                play { round.tap(x, y) }
                            }
                        }
                    }
                }
        ) {
            board.draw(drawContext.canvas.nativeCanvas, size.width / 340, round)
        }
    }
    val controls: @Composable () -> Unit = {
        when {
            round.finished -> {
                if (kid.stage != Stage.egg) Continue("Tell ${kid.name}!", !home.busy) { home.care(round.result().interaction()) }
                val again = {
                    home.settle()
                    turn++
                }
                if (kid.stage == Stage.egg) Continue("Play again") { again() }
                else Pill("Play again", false, Modifier.fillMaxWidth(), ground = p.butter) { again() }
            }
            !round.playing -> Continue("Start playing") { round.begin() }
            !focused -> Text("Paused · come back when you’re ready.", style = type.labelMedium)
            else -> Text("Playing with ${kid.name}", style = type.labelMedium, color = p.primary)
        }
    }
    // Keep the entire board visible even in short Waydroid windows.
    val boardLimit = (height - 116.dp).coerceIn(200.dp, 414.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 480.dp) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(17.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(minOf(boardLimit, this@BoxWithConstraints.maxWidth * .56f))) { playfield() }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    status()
                    controls()
                }
            }
        } else
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                status()
                Box(
                    Modifier.widthIn(max = (height - 260.dp).coerceIn(240.dp, 460.dp))
                        .align(Alignment.CenterHorizontally)
                ) {
                    playfield()
                }
                controls()
            }
    }
}

private object Offsets {
    val left = androidx.compose.ui.geometry.Offset(-1f, 0f)
    val right = androidx.compose.ui.geometry.Offset(1f, 0f)
    val up = androidx.compose.ui.geometry.Offset(0f, -1f)
    val down = androidx.compose.ui.geometry.Offset(0f, 1f)
}

/** How it went, whether it's a record, and what it's worth to everyone at home. */
@Composable
private fun Celebration(home: Family, game: Game, round: Round, record: Boolean) {
    val p = palette
    val lively = LocalMotion.current == Motion.LIVELY
    val worth = if (home.coins == null) 0 else Coins.worth(game.name, round.score)
    val pop = remember { Animatable(if (lively) .82f else 1f) }
    var target by remember { mutableIntStateOf(if (lively) 0 else worth) }
    val counted by animateIntAsState(target, if (lively) tween(700, easing = LinearOutSlowInEasing) else snap(), label = "coins")
    LaunchedEffect(Unit) {
        if (lively) pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    LaunchedEffect(Unit) {
        if (worth == 0) return@LaunchedEffect
        // After the fanfare, so the clink is its own little moment.
        delay(520)
        target = worth
        if (!home.jarFull) home.sound(Cue.Coins)
    }
    Box(Modifier.graphicsLayer {
        scaleX = pop.value
        scaleY = pop.value
    }) {
        Paper(color = p.butter) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp).semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Doodle("star", Modifier.size(34.dp))
                    Text(
                        when {
                            round.score == 0 -> "Big hugs!"
                            record -> "New best!"
                            game == Game.block_tower && round.toppled -> "What a tumble!"
                            else -> "We did it!"
                        },
                        style = type.headlineMedium,
                        textAlign = TextAlign.Center,
                    )
                    Doodle(if (record) "crown" else "heart", Modifier.size(34.dp))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Tag("Score ${round.score}", p.card, "heart")
                    Tag("Best ${maxOf(round.score, home.store.best(game))}", if (record) p.rose else p.card, "crown")
                }
                if (worth > 0)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Doodle("coin", Modifier.size(28.dp))
                        Text(
                            if (home.jarFull) "Our jar is brim-full for now. More fits soon!"
                            else "+$counted coins for ${home.session.householdName}!",
                            style = type.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
            }
        }
    }
}
