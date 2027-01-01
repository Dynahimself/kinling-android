package dev.dyna.kinling

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.games.*
import dev.dyna.kinling.ui.settings.SettingsPage
import dev.dyna.kinling.ui.theme.*
import dev.dyna.nullblock.AppGraph
import dev.dyna.nullblock.ArcadeHost
import dev.dyna.nullblock.crystal.*
import dev.dyna.nullblock.data.*
import dev.dyna.nullblock.engine.*
import dev.dyna.nullblock.telemetry.MoveTiming
import dev.dyna.nullblock.ui.*
import dev.dyna.nullblock.ui.crystal.CrystalModeMemory
import dev.dyna.nullblock.ui.game.ModeMemory
import dev.dyna.nullblock.ui.settings.label
import dev.dyna.nullblock.ui.theme.LocalHouse
import dev.dyna.nullblock.ui.theme.palette
import dev.dyna.nullblock.ui.theme.skin
import dev.dyna.nullblock.ui.words.WordModeMemory
import dev.dyna.nullblock.words.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.*
import dev.dyna.nullblock.ui.Tab as ArcadePage

/** The whole house around a real arcade, in a window of any size: tabs, hub, boards, lab and settings. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi", application = Application::class)
abstract class HouseHarness : TidyLooper() {
    protected val context: Application get() = RuntimeEnvironment.getApplication()
    internal val arcade by lazy { ArcadeHost(context).apply { onStart(); onResume() } }
    internal val graph get() = arcade.graph
    internal lateinit var home: Family
    /** Every sound the family made, whether or not it was switched on. */
    internal val heard = mutableListOf<Cue>()

    @After
    fun closeArcade() = runBlocking { arcade.close() }

    /** A family at home with the arcade next door. Sizes are in dp, and [text] is the phone's own text size. */
    internal fun house(width: Int = 390, height: Int = 844, theme: Theme = Theme.STORYBOOK, text: Float = 1f, coins: Int? = 120,
        kid: KidSummary? = mochi, motion: Motion = Motion.STILL, time: Daylight = Daylight.Morning, server: String = "http://127.0.0.1:1",
        block: Phone.() -> Unit) {
        val wide = Host.wide(width.toFloat(), height.toFloat())
        val density = context.resources.displayMetrics.density
        onPhone({
            val scope = rememberCoroutineScope()
            val at = LocalContext.current
            val family = remember {
                val store = KinlingStore(at)
                store.signIn(server, session)
                store.cache(Nursery(listOfNotNull(kid), "Our Nursery", coins), kid?.id)
                store.appearance(theme)
                Family(store, session, scope, Catalog.bundled(at)) { heard += it }.also {
                    it.connection = Connection.Live
                    home = it
                }
            }
            CompositionLocalProvider(LocalDensity provides Density(density, text)) {
                KinlingTheme(family.store.theme) {
                    CompositionLocalProvider(LocalMotion provides motion, LocalArcade provides arcade, LocalHouse provides family.store.theme) {
                        Page(framed = false, inset = false) {
                            OpenDoor(family)
                            Household(family, time = time)
                        }
                    }
                }
            }
        }, if (wide) 0 else 28, if (wide) 0 else 16, (width * density).toInt(), (height * density).toInt()) { block() }
    }

    internal fun Phone.ready() {
        pumpUntil("the boards") {
            graph.session.engine != null && graph.crystalSession.engine != null && graph.wordSession.engine != null &&
                ActiveGame.entries.none { graph.live(it).busy }
        }
        idle(1200)
    }

    internal fun Phone.assertStill(what: String, ms: Long = 2500) {
        // Requests to a server that isn't there fail on their own threads, in their own time.
        repeat(20) {
            idle(16)
            Thread.sleep(8)
        }
        val before = frames.requested
        val composed = recompositions
        idle(ms)
        assertEquals("$what asks for frames", 0, frames.requested - before)
        assertEquals("$what composes", 0L, recompositions - composed)
    }

    /** A board worth looking at: well filled, three pieces in hand and nothing over yet. */
    internal fun busyBoard(past: AppGraph) {
        fun game(seed: Long) = GameEngine(RunInfo(GameMode.PURE, seedOf(seed)))
        val (seed, moves) = (1L..400L).firstNotNullOf { seed ->
            val game = game(seed)
            val bot = Bot(seed.toInt(), .8)
            var found = false
            while (!found && game.death == null && game.moves < 90) {
                val (slot, cell) = bot.choose(game) ?: break
                game.place(slot, cell / 8, cell % 8)
                found = game.death == null && game.moves > 24 && game.board.mask.bits.countOneBits() in 27..36 &&
                    (0..2).all { game.piece(it) != null }
            }
            (seed to game.moves).takeIf { found }
        }
        val game = game(seed)
        val bot = Bot(seed.toInt(), .8)
        past.telemetry.checkpoint(game)
        while (game.moves < moves) {
            val (slot, cell) = bot.choose(game)!!
            game.advanceActiveTime(2_600)
            game.place(slot, cell / 8, cell % 8)
            past.telemetry.recordMove(game, MoveTiming(1_900, 700, 0, System.currentTimeMillis()))
        }
    }

    /** What this family has played before today, written by the arcade's own recorder. */
    internal fun played(history: Boolean = false) {
        val past = AppGraph(context)
        ModeMemory(context).mode = GameMode.PURE
        CrystalModeMemory(context).mode = CrystalMode.CLASSIC
        WordModeMemory(context).apply {
            mode = WordMode.CLASSIC
            category = WordCategory.NATURE
        }
        if (history) {
            fillHistory(past)
            fillCrystalHistory(past)
            fillWordHistory(past)
        }
        busyBoard(past)
        CrystalBot(3, .8).play(past, CrystalEngine(CrystalRunInfo(CrystalMode.CLASSIC, seedOf(8))), 14)
        WordBot(5, .8).play(past, WordEngine(WordRunInfo(WordMode.CLASSIC, seedOf(4), WordCategory.NATURE)), 5)
        runBlocking { past.close() }
    }

    internal fun side(name: String, boards: List<Bitmap>) {
        val (w, h) = 660 to 660 * boards[0].height / boards[0].width
        val gap = 18
        val sheet = Bitmap.createBitmap(boards.size * (w + gap) - gap, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(boards[0].getPixel(boards[0].width / 2, boards[0].height - 4))
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
        for ((i, board) in boards.withIndex()) canvas.drawBitmap(board, null, Rect(i * (w + gap), 0, i * (w + gap) + w, h), smooth)
        sheet.save(name)
    }

    /** To the list of everything there is to play, from wherever the family is. A board that was left comes up first. */
    internal fun Phone.hub() {
        if (!shows("Puzzle arcade")) click("Games")
        if (!shows("Puzzle arcade")) click("Games")
        ready()
        assertTrue("the hub", shows("Puzzle arcade"))
    }

    /** Labels that got less room than they need. A seed code is one long word, and may break wherever it has to. */
    internal fun Phone.clipped() = cut().filterNot { it.startsWith("NB-") || it.startsWith("NW-") }

    protected companion object {
        /** The arcade's own line over its pages. */
        const val HUB = "Back to all games"
        const val TUNE = "Arcade settings"
        const val PLAY = "Play"
        const val LAB = "Lab"
        fun jar(coins: Int) = "${grouped(coins.toLong())} coins in the jar"
    }
}
