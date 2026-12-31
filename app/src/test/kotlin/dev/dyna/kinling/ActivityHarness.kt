package dev.dyna.kinling

import android.content.Intent
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.findViewTreeCompositionContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.work.testing.WorkManagerTestInitHelper
import dev.dyna.kinling.art.Motion
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Theme
import java.time.Duration
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.*
import org.json.*
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*

/**
 * Every Robolectric suite extends this. Compose's dispatcher is static, and any write to a Compose state asks
 * it for a turn, screen or no screen. A test that ends before that turn leaves the dispatcher waiting for a
 * message Robolectric has thrown away, and every later screen in the same JVM hangs. So nobody leaves early.
 */
abstract class TidyLooper {
    @After
    fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
}

/** Closes a screen and sees all of its coroutines end, so nothing reports back to a later test. */
internal fun RootForTest.end(close: () -> Unit) {
    val recomposer = (this as ViewRootForTest).view.findViewTreeCompositionContext() as Recomposer
    close()
    val until = System.nanoTime() + 6_000_000_000L
    while (recomposer.currentState.value != Recomposer.State.ShutDown) {
        check(System.nanoTime() < until) { "Something outlived its screen" }
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(1)
    }
}

abstract class ActivityHarness : TidyLooper() {
    protected val server = MockWebServer()
    protected val app get() = RuntimeEnvironment.getApplication() as KinlingApp
    private val controller by lazy { Robolectric.buildActivity(MainActivity::class.java) }
    private lateinit var view: View
    private lateinit var root: RootForTest
    @Before
    fun start() {
        // The real one keeps its database open across tests.
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        server.start()
    }

    @After
    fun stop() {
        if (::view.isInitialized) {
            controller.pause().stop()
            root.end { controller.destroy() }
        }
        runBlocking { app.arcade.close() }
        server.shutdown()
    }

    protected fun launchApp() {
        app.store.audio(false)
        app.store.animate(Motion.STILL)
        controller.setup()
        view = controller.get().window.decorView
        fun find(v: View): RootForTest? =
            v as? RootForTest
                ?: (v as? ViewGroup)?.let { g ->
                    (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) }
                }
        root = find(view)!!
    }

    /** Another app comes to the front. Only the activity's own effects keep running. */
    protected fun leave() = controller.pause().stop()

    protected fun comeBack(intent: Intent? = null) {
        controller.restart().start()
        if (intent != null) controller.newIntent(intent)
        controller.resume()
    }

    protected val window: android.view.Window get() = controller.get().window

    /** The phone is turned, or its window resized. The activity handles that itself and is never made anew. */
    protected fun turn(across: Boolean) {
        val before = controller.get()
        RuntimeEnvironment.setQualifiers(if (across) "+w844dp-h390dp-land" else "+w390dp-h844dp-port")
        controller.configurationChange()
        assertSame("The activity was made anew", before, controller.get())
        advance(200)
    }

    protected fun focus(value: Boolean = true) {
        controller.windowFocusChanged(value)
        view.dispatchWindowFocusChanged(value)
    }

    /** A finger on the middle of [label], through the window's own touch dispatch. */
    protected fun touch(label: String) {
        val node = item(label)
        val origin = IntArray(2).also((root as ViewRootForTest).view::getLocationInWindow)
        val x = origin[0] + node.positionInRoot.x + node.size.width / 2f
        val y = origin[1] + node.positionInRoot.y + node.size.height / 2f
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
            assertTrue(view.dispatchTouchEvent(event))
            event.recycle()
            advance(20)
        }
    }

    /** A real key, through the window like any keyboard's. */
    protected fun press(code: Int) {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            assertTrue(view.dispatchKeyEvent(KeyEvent(action, code)))
            advance(20)
        }
    }

    protected fun advance(ms: Long) {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun nodes(): List<SemanticsNode> {
        advance(40)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(780, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1688, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, 780, 1688)
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private fun SemanticsNode.shows(label: String) =
        config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true ||
            config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true

    /** What the window really shows right now, saved next to the other renders. */
    protected fun shot(name: String) {
        nodes()
        val image = android.graphics.Bitmap.createBitmap(780, 1688, android.graphics.Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(image))
        image.save(name)
    }

    protected fun enabled(label: String) = SemanticsProperties.Disabled !in item(label).config

    protected fun state(label: String) = item(label).config.getOrNull(SemanticsProperties.StateDescription)

    protected fun count(label: String) = nodes().count { it.shows(label) }

    /** Wait for the state that should have replaced [label] before calling this. */
    protected fun absent(label: String) =
        assertTrue("Still showing $label", nodes().none { it.shows(label) })

    protected fun item(label: String, edit: Boolean = false): SemanticsNode {
        val until = System.nanoTime() + 6_000_000_000L
        while (true) {
            val nodes = nodes()
            val target =
                nodes.find { it.shows(label) && (!edit || SemanticsActions.SetText in it.config) }
            if (target != null) return target
            check(System.nanoTime() < until) {
                "Missing $label. ${nodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }}"
            }
            Thread.sleep(5)
        }
    }

    protected fun click(label: String) {
        assertTrue(label, item(label).config[SemanticsActions.OnClick].action!!.invoke())
    }

    protected fun type(label: String, text: String) {
        assertTrue(
            item(label, true)
                .config[SemanticsActions.SetText]
                .action!!
                .invoke(AnnotatedString(text))
        )
    }

}
