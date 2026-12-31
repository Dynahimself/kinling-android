package dev.dyna.kinling

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import dev.dyna.kinling.art.*
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ArtClockTest : TidyLooper() {
    @Test
    fun clockSleepsWithTheWindowAndMotionPreference() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        var visible by mutableStateOf(true)
        var motion by mutableStateOf(Motion.LIVELY)
        lateinit var clock: FloatState
        controller.get().setContent {
            CompositionLocalProvider(LocalMotion provides motion) {
                val value = artClock(visible)
                SideEffect { clock = value }
            }
        }
        fun advance() {
            Snapshot.sendApplyNotifications()
            repeat(24) {
                Snapshot.sendApplyNotifications()
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
            }
        }
        controller.windowFocusChanged(true)
        controller.get().window.decorView.dispatchWindowFocusChanged(true)
        advance()
        advance()
        val running = clock
        assertTrue("No animation while resumed", clock.floatValue > 0f)
        controller.pause()
        advance()
        val paused = clock.floatValue
        advance()
        assertEquals(paused, clock.floatValue, 0f)
        controller.resume()
        controller.windowFocusChanged(true)
        controller.get().window.decorView.dispatchWindowFocusChanged(true)
        advance()
        assertTrue(clock.floatValue > paused)
        controller.windowFocusChanged(false)
        controller.get().window.decorView.dispatchWindowFocusChanged(false)
        advance()
        assertSame(frozen, clock)
        val covered = running.floatValue
        advance()
        assertEquals(covered, running.floatValue, 0f)
        controller.windowFocusChanged(true)
        controller.get().window.decorView.dispatchWindowFocusChanged(true)
        advance()
        visible = false
        advance()
        assertSame(frozen, clock)
        visible = true
        for (pref in listOf(Motion.STILL, Motion.CALM)) {
            motion = pref
            advance()
            assertSame(frozen, clock)
        }
        controller.pause().stop().destroy()
    }
}
