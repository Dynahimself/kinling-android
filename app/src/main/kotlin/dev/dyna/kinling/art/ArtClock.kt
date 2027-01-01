package dev.dyna.kinling.art

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

enum class Motion {
    LIVELY,
    CALM,
    STILL,
}

internal val frozen: FloatState = mutableFloatStateOf(0f)
val LocalMotion = staticCompositionLocalOf { Motion.LIVELY }

@Composable
fun artClock(visible: Boolean = true): FloatState {
    val motion = LocalMotion.current
    if (!visible || motion != Motion.LIVELY || !LocalWindowInfo.current.isWindowFocused)
        return frozen
    val life = LocalLifecycleOwner.current.lifecycle
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(life) { life.repeatOnLifecycle(Lifecycle.State.RESUMED) { time.tick() } }
    return time
}

/**
 * One time for a whole room, so the kid, the curtains and the clouds move together. Behind a sheet it stands still
 * and goes on from there, instead of starting over. A calm room only moves for as long as it takes to answer a tap.
 */
@Composable
internal fun roomClock(visible: Boolean, impulse: RoomImpulse?, hangout: Hangout? = null): FloatState {
    val motion = LocalMotion.current
    val time = remember { mutableFloatStateOf(0f) }
    if (!visible || motion == Motion.STILL || !LocalWindowInfo.current.isWindowFocused) return time
    val life = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(life, motion, impulse, hangout) {
        life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // Hours of counting would leave too few digits for a smooth wing beat.
            if (time.floatValue > 3600f) time.floatValue %= 3600f
            if (motion == Motion.LIVELY) time.tick(impulse, hangout)
            else if (impulse != null) snapshotFlow { impulse.taps }.collectLatest { time.tick(impulse, hangout) { impulse.busy } }
        }
    }
    return time
}

/** Thirty steady frames a second, which is every second one of most screens, and all of them while an [impulse] plays out. */
private suspend fun MutableFloatState.tick(impulse: RoomImpulse? = null, hangout: Hangout? = null, going: () -> Boolean = { true }) {
    // Keep the frame delay on the UI looper even when the Compose dispatcher uses a
    // fallback timer.
    withContext(Dispatchers.Main.immediate) {
        var previous = 0L
        while (going()) {
            withFrameMillis { now ->
                if (previous != 0L) floatValue += (now - previous).coerceAtMost(100) / 1000f
                previous = now
                impulse?.settle(floatValue)
                // Before anybody composes or draws, so new words come with the picture they belong to.
                hangout?.settle(floatValue, impulse)
            }
            if (impulse == null || !impulse.busy) delay(24)
        }
    }
}
