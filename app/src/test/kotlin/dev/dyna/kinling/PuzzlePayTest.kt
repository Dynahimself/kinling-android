package dev.dyna.kinling

import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.widget.Widgets
import dev.dyna.nullblock.AppGraph
import dev.dyna.nullblock.ArcadeRun
import dev.dyna.nullblock.crystal.CrystalMode
import dev.dyna.nullblock.crystal.CrystalRunInfo
import dev.dyna.nullblock.engine.GameEngine
import dev.dyna.nullblock.engine.GameMode
import dev.dyna.nullblock.engine.RunInfo
import dev.dyna.nullblock.ui.*
import dev.dyna.nullblock.words.WordCategory
import dev.dyna.nullblock.words.WordMode
import dev.dyna.nullblock.words.WordRunInfo
import java.net.ConnectException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import okhttp3.ConnectionPool
import okhttp3.mockwebserver.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Block, Crystal and Words fill the same jar as the mini-games, by the same rules: once, and never twice. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PuzzlePayTest : JarHarness() {
    /** A few moves by the bots, and the run is given up. Says what it scored. */
    private fun playOut(game: ActiveGame): Long {
        when (game) {
            ActiveGame.BLOCK -> {
                val s = graph.session
                repeat(12) {
                    val (slot, cell) = Bot(it, .9).choose(s.engine!!)!!
                    advance(1500)
                    s.grab(slot)
                    assertTrue(s.drop(slot, cell / 8, cell % 8, 0))
                }
                advance(1200)
                s.forfeit()
                return s.report!!.score
            }
            ActiveGame.CRYSTAL -> {
                val s = graph.crystalSession
                repeat(6) {
                    val (from, to) = CrystalBot(it, .9).choose(s.engine!!.board)
                    s.picked()
                    advance(1500)
                    s.swap(from, to, s.timing(0))
                }
                advance(3000)
                s.forfeit()
                return s.report!!.score
            }
            ActiveGame.WORDS -> {
                val s = graph.wordSession
                repeat(3) {
                    val open = s.engine!!.puzzle.words.indices.first { !s.engine!!.isFound(it) }
                    advance(1500)
                    s.swipe(s.engine!!.puzzle.words[open].path, 400)
                }
                advance(1200)
                s.forfeit()
                return s.report!!.score
            }
        }
    }

    @Test
    fun everyPuzzlePaysTheWholeFamily() {
        launch()
        var jarNow = 120
        for ((n, game) in ActiveGame.entries.withIndex()) {
            sitDown(game)
            val score = playOut(game)
            assertTrue("$game scored $score", score > 0)
            waitFor("$game never paid") { banked.size == n + 1 }
            val run = Wire.earn(banked[n])
            val worth = Coins.worth(run)
            assertEquals(game.name.lowercase(), run.source)
            assertEquals(if (game == ActiveGame.BLOCK) "pure" else "classic", run.mode)
            assertEquals(score, run.score.toLong())
            assertTrue("${run.durationSeconds} s", run.durationSeconds in 4..60)
            assertEquals("k1", run.kidId)
            item("+$worth coins for Our Nursery!")
            jarNow += worth
            waitFor("The jar never heard") { app.store.nursery!!.householdCoins == jarNow }
            click("DISMISS")
            item("$jarNow coins in the jar")
            click(HUB)
            item("$jarNow coins in our jar")
        }
        linger()
        assertEquals("each run once", 3, banked.size)
        assertTrue("nobody tells the kid about parents' puzzles", told.isEmpty())
        assertTrue(KinlingStore(app).owed.isEmpty())
    }

    /** The same sums as the server's, so the card never promises what the jar doesn't get. */
    @Test
    fun theCardAndTheServerCountAlike() {
        for (source in PARS.keys) for (mode in PACES.keys) {
            for (score in listOf(1, 40, 999, 1000, 4200, 31_000, 2_000_000)) for (seconds in listOf(0, 6, 90, 144, 4000)) {
                val run = EarnRequest(source, mode, score, seconds, null)
                assertEquals("$source $mode $score in $seconds s", minOf(RUN_CAP, worth(run)), Coins.worth(run))
            }
        }
        val modes = GameMode.entries.map { it.name } + CrystalMode.entries.map { it.name } + WordMode.entries.map { it.name }
        assertEquals("only names the protocol knows", PACES.keys, modes.map(ArcadeRun::mode).toSet())
    }

    @Test
    fun aRunWithoutAScoreAndAnOlderServerPayNothing() {
        launch()
        sitDown(ActiveGame.BLOCK)
        graph.session.forfeit()
        item("PLAY AGAIN")
        assertEquals(0, count("Our jar is brim-full for now"))
        linger()
        assertNull(graph.session.prize)
        assertTrue(banked.isEmpty())
        assertTrue(KinlingStore(app).owed.isEmpty())
    }

    @Test
    fun anOlderServerHasPuzzlesButNoCoins() {
        launch(null)
        sitDown(ActiveGame.WORDS)
        assertTrue(playOut(ActiveGame.WORDS) > 0)
        item("PLAY AGAIN")
        linger()
        assertNull(graph.wordSession.prize)
        assertTrue(banked.isEmpty())
        assertTrue(KinlingStore(app).owed.isEmpty())
    }

    @Test
    fun aFullJarSaysSoAndStopsPromising() {
        capped = true
        launch()
        sitDown(ActiveGame.CRYSTAL)
        playOut(ActiveGame.CRYSTAL)
        waitFor("Never sent") { banked.size == 1 }
        item("Our jar is brim-full for now")
        click("DISMISS")
        item("120 coins in the jar")
    }

    /** One run can bring home 60 coins at most, and the server calls that capped too. It says nothing about the jar. */
    @Test
    fun aRunTooGoodToPayInFullLeavesRoomInTheJar() {
        val past = AppGraph(app)
        val game = GameEngine(RunInfo(GameMode.PURE, seedOf(8)))
        Bot(8, .9).play(past, game, 12)
        runBlocking { past.telemetry.flush() }
        rewriteSession(past, game) { it.copy(totals = it.totals.copy(score = 90_000, activePlayMs = 600_000)) }
        runBlocking { past.close() }
        launch()
        sitDown(ActiveGame.BLOCK)
        graph.session.forfeit()
        waitFor("Never paid") { app.store.nursery!!.householdCoins == 120 + RUN_CAP }
        val run = Wire.earn(banked.single())
        assertEquals(RUN_CAP, Coins.worth(run))
        assertTrue("the server cut it short", worth(run) > RUN_CAP)
        linger()
        item("+60 coins for Our Nursery!")
        assertEquals(0, count("Our jar is brim-full for now"))
        click("DISMISS")
        click(HUB)
        // And the kid's own games still promise what they pay.
        playStars()
        item("+${Coins.worth(Game.star_catch.name, 3)} coins for Our Nursery!")
        assertEquals(0, count("Our jar is brim-full for now. More fits soon!"))
    }

    @Test
    fun onlyTheHalfHourFillsTheJar() {
        signInHere()
        val home = restart()
        home.refresh()
        val great = ArcadeRun(ActiveGame.BLOCK, "pure", 2_000_000, 4_000_000, "great")
        val small = ArcadeRun(ActiveGame.WORDS, "zen", 40, 9_000, "small")
        var paid = 0
        fun bank(run: ArcadeRun, left: Int, coins: Int, full: Boolean) {
            val before = jar!!
            room = left
            home.earnArcade(run.copy(runId = "${++paid}"))
            waitFor("Never paid") { banked.size == paid && home.coins == before + coins && home.jarFull == full }
            linger()
            assertEquals("${run.source} with room for $left", full, home.jarFull)
            assertEquals(before + coins, jar)
        }
        bank(great, 300, 60, false)
        bank(great, 60, 60, false)
        bank(great, 59, 59, true)
        // Half an hour later there is room again.
        bank(great, 240, 60, false)
        bank(great, 20, 20, true)
        bank(small, 300, 4, false)
        bank(small, 3, 3, true)
        bank(small, 300, 4, false)
        bank(great, 0, 0, true)
        bank(small, 0, 0, true)
    }

    /** A run given up for a new seed was played all the same. It has no results card, so a word at the foot says it. */
    @Test
    fun aRunGivenUpForANewSeedIsPaidToo() {
        launch()
        sitDown(ActiveGame.BLOCK)
        val s = graph.session
        repeat(8) {
            val (slot, cell) = Bot(it, .9).choose(s.engine!!)!!
            advance(900)
            s.grab(slot)
            s.drop(slot, cell / 8, cell % 8, 0)
        }
        val score = s.hud.score
        s.startRun(RunInfo(GameMode.PURE, 77))
        waitFor("Never paid") { banked.size == 1 }
        assertEquals(score, banked.single().getLong("score"))
        item("Your last run still earned ${Coins.worth(Wire.earn(banked.single()))} coins")
        assertNull("nothing of it on the new board", s.prize)
    }

    /** A board saved in the instant before its last move was written may be finished a second time after a crash. */
    @Test
    fun theSameRunIsNeverPaidTwiceNotEvenAfterARestart() {
        signInHere()
        val ended = ArcadeRun(ActiveGame.BLOCK, "pure", 2_000, 61_000, "run-1")
        var home = restart()
        home.refresh()
        assertNotNull(home.earnArcade(ended))
        assertNull("again at once", home.earnArcade(ended))
        waitFor("Never paid") { banked.size == 1 }
        home = restart()
        home.refresh()
        assertNull("again after a restart", home.earnArcade(ended.copy(score = 2_400)))
        assertNotNull("another run is another run", home.earnArcade(ended.copy(runId = "run-2")))
        waitFor("Never paid") { banked.size == 2 }
        linger()
        assertEquals(2, banked.size)
        // The list of what was paid stays short, however long the family plays.
        repeat(200) { home.earnArcade(ended.copy(runId = "more-$it", score = 0)) }
        assertNull(home.earnArcade(ended))
    }

    @Test
    fun puzzlesPlayedOfflineArePaidOnceBackHome() {
        signInHere()
        val tries = AtomicInteger()
        val away = offline({ ConnectException("Connection refused") }, tries)
        var home = restart(away)
        val runs = listOf(
            ArcadeRun(ActiveGame.BLOCK, "flux", 5_400, 240_000, "a"),
            ArcadeRun(ActiveGame.CRYSTAL, "zen", 9_000, 300_000, "b"),
            ArcadeRun(ActiveGame.WORDS, "daily", 2_100, 95_000, "c"),
        )
        val worth = runs.sumOf { home.earnArcade(it)!! }
        waitFor("Never tried") { tries.get() >= 1 }
        linger()
        assertEquals(listOf("block", "crystal", "words"), KinlingStore(app).owed.map { it.source })
        assertEquals("The jar only shows what the server has", 120, home.coins)
        // Swiped away in the tunnel, and opened again at home.
        home = restart(away)
        home.refresh()
        linger()
        assertEquals(3, KinlingStore(app).owed.size)
        assertTrue(banked.isEmpty())
        home = restart()
        home.event(Event.Connected("p1", listOf("p1")))
        waitFor("Never paid") { banked.size == 3 }
        waitFor("Never showed the coins") { home.coins == 120 + worth }
        home.event(Event.Connected("p1", listOf("p1")))
        linger()
        assertEquals(3, banked.size)
        assertEquals(listOf(240, 300, 95), banked.map { it.getInt("duration_seconds") })
        assertTrue(KinlingStore(app).owed.isEmpty())
    }

    /** The server hangs up after every look, as it does when a phone dozes off. No payout may go down with that connection. */
    @Test
    fun aConnectionTheServerGaveUpCostsNoCoins() {
        val run = ArcadeRun(ActiveGame.BLOCK, "pure", 2_000, 61_000, "")
        for (end in listOf(SocketPolicy.DISCONNECT_AT_END, SocketPolicy.SHUTDOWN_OUTPUT_AT_END)) {
            signInHere()
            banked.clear()
            val payouts = CopyOnWriteArrayList<RecordedRequest>()
            val family = household()
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest) = family.dispatch(request).also {
                    if (request.method == "GET") it.setSocketPolicy(end) else payouts += request
                }
            }
            // Nothing tidies this pool up, so the dead connection is certain to be lying there.
            val pool = ConnectionPool(5, 5, TimeUnit.MINUTES)
            val http = transport.newBuilder().connectionPool(pool).build()
            var home = restart(http)
            var expected = 120
            fun paid(what: String, runs: Int) {
                waitFor("$end: $what was never paid") { banked.size == runs }
                waitFor("$end: $what never showed the coins") { home.coins == expected }
                assertEquals(expected, jar)
                assertTrue(KinlingStore(app).owed.isEmpty())
            }
            val looks = mapOf<String, suspend () -> Any>("/kids" to { home.api.kids() }, "/wallet" to { home.api.wallet() })
            for ((path, look) in looks) {
                runBlocking { look() }
                assertEquals("a dead connection after $path", 1, pool.idleConnectionCount())
                expected += home.earnArcade(run.copy(runId = "$end$path"))!!
                paid("a puzzle after $path", banked.size + 1)
                assertEquals("nobody touched it", 1, pool.idleConnectionCount())
            }

            // A mini-game left behind goes the same way.
            runBlocking { home.api.kids() }
            val stars = EarnRequest(Game.star_catch.name, "timed", 9, 15, "k1")
            home.finish(stars)
            home.settle()
            expected += Coins.worth(stars)
            paid("a mini-game", 3)

            // And so do runs from a tunnel, which are paid right after the first look at the family.
            val tries = AtomicInteger()
            home = restart(offline({ ConnectException("Connection refused") }, tries))
            repeat(2) { expected += home.earnArcade(run.copy(runId = "$end-tunnel-$it"))!! }
            waitFor("Never tried") { tries.get() >= 1 }
            linger()
            assertEquals(2, KinlingStore(app).owed.size)
            home = restart(http)
            home.refresh()
            paid("the tunnel", 5)
            linger()
            assertEquals("$end: each run once", 5, banked.size)
            for (payout in payouts) {
                assertEquals("/api/v1/wallet/earn", payout.path)
                assertEquals("on a connection of its own", 0, payout.sequenceNumber)
                assertEquals("close", payout.getHeader("Connection"))
            }
        }
    }

    /** The reply to a payout may be older news than what a co-parent has just spent. */
    @Test
    fun aSlowPuzzlePayoutNeverHidesNewerLiveCoins() {
        launch()
        val hold = CountDownLatch(1)
        holdPayout = hold
        sitDown(ActiveGame.BLOCK)
        playOut(ActiveGame.BLOCK)
        waitFor("Never banked") { banked.size == 1 }
        jar = 31
        pay(31)
        waitFor("No live news") { app.store.nursery!!.householdCoins == 31 }
        hold.countDown()
        waitFor("Nobody asked again") { recounts.get() > 0 }
        linger()
        assertEquals(31, app.store.nursery!!.householdCoins)
        click("DISMISS")
        item("31 coins in the jar")
    }

    /** The widget's half-hourly look must not lose the jar of a family that is still waiting for its first Kinling. */
    @Test
    fun aHouseholdWithoutAKidIsPaidRunAfterRun() {
        childless = true
        launch()
        fun look() {
            val seen = runBlocking { Widgets.refresh(app, app.store) }
            assertFalse("there is nobody to put on a widget", seen)
            assertEquals("still known", jar, app.store.nursery!!.householdCoins)
            assertEquals("and after a restart", jar, KinlingStore(app).nursery!!.householdCoins)
        }
        look()
        click("Games")
        item("120 coins in our jar")
        for ((n, game) in listOf(ActiveGame.BLOCK, ActiveGame.WORDS, ActiveGame.BLOCK, ActiveGame.CRYSTAL).withIndex()) {
            sitDown(game)
            item("$jar coins in the jar")
            // The board of the first run is still there, played to its end.
            if (count("PLAY AGAIN") > 0) {
                click("PLAY AGAIN")
                ready()
            }
            look()
            val before = jar!!
            assertTrue(playOut(game) > 0)
            waitFor("Run ${n + 1} was never paid") { banked.size == n + 1 && app.store.nursery!!.householdCoins == jar }
            val run = Wire.earn(banked[n])
            assertNull("nobody to thank for it", run.kidId)
            assertEquals(before + Coins.worth(run), jar)
            item("+${Coins.worth(run)} coins for Our Nursery!")
            item("VISIT THE NURSERY")
            // The number on the board moves by itself, and another look changes nothing about it.
            look()
            click("DISMISS")
            item("$jar coins in the jar")
        }
        click(HUB)
        item("$jar coins in our jar")
        linger()
        assertEquals(4, banked.size)
    }

    /** A co-parent adopts while a run is being paid. The family the widget hears about comes with an older jar. */
    @Test
    fun aSlowLookAtTheFamilyNeverHidesAPaidRun() {
        signInHere()
        childless = true
        KinlingStore(app).cache(Nursery(emptyList(), session.householdName, 120))
        val home = restart()
        childless = false
        val hold = CountDownLatch(1)
        holdKids = hold
        val scope = CoroutineScope(Dispatchers.Main).also(scopes::add)
        val look = scope.async { Widgets.refresh(app, home.store) }
        waitFor("Never looked") { looks.get() == 1 }
        val worth = home.earnArcade(ArcadeRun(ActiveGame.BLOCK, "pure", 2_000, 61_000, "meanwhile"))!!
        waitFor("Never paid") { home.coins == 120 + worth }
        hold.countDown()
        waitFor("Never came back") { look.isCompleted }
        assertEquals(listOf("k1"), home.kids.map { it.id })
        assertEquals(120 + worth, home.coins)
    }

    /** The other way round: the widget hears that a co-parent went shopping, and only then does an older payout's reply arrive. */
    @Test
    fun aSlowPayoutNeverHidesWhatTheWidgetHeardSince() {
        signInHere()
        childless = true
        KinlingStore(app).cache(Nursery(emptyList(), session.householdName, 120))
        val home = restart()
        childless = false
        val hold = CountDownLatch(1)
        holdPayout = hold
        home.earnArcade(ArcadeRun(ActiveGame.BLOCK, "pure", 2_000, 61_000, "slow"))!!
        waitFor("Never banked") { banked.size == 1 }
        jar = 31
        val scope = CoroutineScope(Dispatchers.Main).also(scopes::add)
        val look = scope.async { Widgets.refresh(app, home.store) }
        waitFor("Never came back") { look.isCompleted }
        assertEquals(31, home.coins)
        hold.countDown()
        waitFor("Nobody asked again") { recounts.get() > 0 }
        linger()
        assertEquals(31, home.coins)
    }

    /** Another app comes to the front in the middle of a run. Its clock stops, and the board is there afterwards. */
    @Test
    fun leavingTheAppStopsTheRunAndSignedOutParentsLeaveNothingBehind() {
        launch()
        sitDown(ActiveGame.BLOCK)
        graph.session.visit(GameMode.BLITZ)
        ready()
        advance(700)
        assertTrue(graph.session.ticking)
        leave()
        val left = graph.session.timeLeftMs
        advance(5000)
        assertFalse(graph.session.active)
        assertEquals(left, graph.session.timeLeftMs)
        comeBack()
        advance(300)
        assertTrue(graph.session.active)
        assertTrue(graph.session.timeLeftMs in left - 500..left)
        click(HUB)
        item("Puzzle arcade")
        app.store.signOut()
        advance(200)
        assertNull("nobody is signed in to be paid", app.arcade.bridge)
        assertFalse(graph.session.active)
    }
}
