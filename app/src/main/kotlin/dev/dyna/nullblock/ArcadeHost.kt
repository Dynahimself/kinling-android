package dev.dyna.nullblock

import android.content.Context

/**
 * The puzzle arcade's one home in the app: settings, database, writers, sessions and sound, all in [graph]. Nothing of
 * it exists until somebody first walks in, so a family that never plays never pays for it. From then on the activity
 * passes its lifecycle through here. Main thread only.
 *
 * Whatever shows a part of the arcade [enter]s while it is on screen and [leave]s after. With no guests left, no board
 * is visible, no clock runs and the mixer sleeps, wherever else in the house the family is.
 */
class ArcadeHost(context: Context) {
    private val app = context.applicationContext
    private val opened = lazy(LazyThreadSafetyMode.NONE) {
        AppGraph(app, onRun = { bridge?.onRunCompleted?.invoke(it) }).also {
            // Which board is on screen is for the screen to say, and there is none yet.
            it.show(null)
            it.setResumed(resumed)
            it.start()
        }
    }
    val graph by opened
    /** The arcade if anybody has been in it yet. Asking does not open it. */
    val visited get() = if (opened.isInitialized()) graph else null
    /** Set while a family is signed in. A run that ends without one earns nothing. */
    var bridge: ArcadeBridge? = null

    private var guests = 0
    private var started = false
    private var resumed = false
    private val awake get() = started && guests > 0

    fun enter() {
        guests++
        graph
        listen()
    }

    fun leave() {
        check(guests > 0) { "Nobody is here" }
        guests--
        if (guests > 0) return
        graph.show(null)
        hush()
    }

    private fun listen() {
        if (!awake || !opened.isInitialized()) return
        graph.haptics.start()
        graph.sound.start()
    }

    private fun hush() {
        if (!opened.isInitialized()) return
        graph.sound.pause()
        graph.haptics.pause()
    }

    // The activity's lifecycle

    fun onStart() {
        started = true
        listen()
    }

    fun onResume() {
        resumed = true
        if (opened.isInitialized()) graph.setResumed(true)
    }

    /** Banks foreground time and saves the board. */
    fun onPause() {
        resumed = false
        if (opened.isInitialized()) graph.setResumed(false)
    }

    fun onStop() {
        started = false
        hush()
    }

    /** Frees every voice. The boards stay, and come back with the next activity. */
    fun onDestroy() {
        if (opened.isInitialized()) graph.sound.release()
    }

    /** Takes the whole arcade down, for tests. */
    internal suspend fun close() {
        if (opened.isInitialized()) graph.close()
    }
}
