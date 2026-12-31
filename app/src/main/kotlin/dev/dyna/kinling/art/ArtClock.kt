package dev.dyna.kinling.art

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    LaunchedEffect(life) {
        life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // Keep the frame delay on the UI looper even when the Compose dispatcher uses a
            // fallback timer.
            withContext(Dispatchers.Main.immediate) {
                var previous = 0L
                while (true) {
                    withFrameMillis { now ->
                        if (previous != 0L)
                            time.floatValue += (now - previous).coerceAtMost(100) / 1000f
                        previous = now
                    }
                    delay(32)
                }
            }
        }
    }
    return time
}
