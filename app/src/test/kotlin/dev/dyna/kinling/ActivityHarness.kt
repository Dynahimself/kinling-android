package dev.dyna.kinling

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import dev.dyna.kinling.art.Motion
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Theme
import java.time.Duration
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

abstract class ActivityHarness {
    protected val server = MockWebServer()
    protected val app get() = RuntimeEnvironment.getApplication() as KinlingApp
    private val controller by lazy { Robolectric.buildActivity(MainActivity::class.java) }
    private lateinit var view: View
    private lateinit var root: RootForTest
    @Before fun start() = server.start()

    @After
    fun stop() {
        if (::view.isInitialized) {
            controller.pause().stop().destroy()
            shadowOf(Looper.getMainLooper()).idle()
        }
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
