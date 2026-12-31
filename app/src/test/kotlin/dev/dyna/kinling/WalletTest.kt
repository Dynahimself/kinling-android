package dev.dyna.kinling

import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import java.io.IOException
import java.net.*
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicInteger
import javax.net.SocketFactory
import kotlinx.coroutines.*
import okhttp3.Dns
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** The shared jar, through the real activity and a small household server with its own coins. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WalletTest : ActivityHarness() {
    private lateinit var kid: KidSummary
    /** Null is a server from before there were coins. */
    @Volatile private var jar: Int? = 120
    /** Whether hearing about a game fills the jar, as the real server does. */
    @Volatile private var paysWhenTold = true
    @Volatile private var refuse = false
    @Volatile private var capped = false
    /** Holds back the first payout's reply, the way a phone network might. */
    @Volatile private var slow = false
    /** Keeps a finished payout or visit from being answered until it opens. */
    @Volatile private var holdPayout: CountDownLatch? = null
    @Volatile private var holdVisit: CountDownLatch? = null
    /** What happens to a payout after the server wrote it down. */
    @Volatile private var mishap: ((MockResponse) -> MockResponse)? = null
    /** Whether the socket says hello, which makes the app look around again. */
    @Volatile private var greets = false
    private val recounts = AtomicInteger()
    private val looks = AtomicInteger()
    @Volatile private var live: WebSocket? = null
    private val told = CopyOnWriteArrayList<JSONObject>()
    private val banked = CopyOnWriteArrayList<JSONObject>()

    private fun wallet() = """{"coins":$jar,"recent":[
        {"id":"w2","parent_name":"Sam","delta":24,"source":"star_catch","detail":"Star Catch (score 21)","created_at":"2026-12-30T16:00:00Z"},
        {"id":"w1","parent_name":"Alex","delta":-10,"source":"feed","detail":"Honey Pancakes for Mochi","created_at":"2026-12-30T15:00:00Z"}]}"""

    private fun detail() = Nursery(listOf(kid), session.householdName).json().getJSONArray("kids").getJSONObject(0).apply {
        put("personality", JSONObject("""{"warmth":64,"curiosity":58,"playfulness":61,"bravery":47,"gentleness":72,"expressiveness":59}"""))
        for (key in listOf("favorites", "unread_notes", "co_parents", "recent_journal")) put(key, JSONArray())
    }

    private fun interact(body: JSONObject): MockResponse {
        told += body
        val cost = Catalog.bundled(app).option(body.optString("option_id"))?.cost ?: 0
        val before = jar
        if (refuse) return MockResponse().setResponseCode(409).setBody("""{"code":"asleep","detail":"Shhh, sleeping."}""")
        if (before != null && cost > before)
            return MockResponse().setResponseCode(409).setBody("""{"code":"insufficient_coins","detail":"You need $cost coins (you have $before)","required":$cost,"balance":$before}""")
        val game = body.optJSONObject("minigame_result")
        val delta = if (before == null) 0 else if (game != null && paysWhenTold && !capped) Coins.worth(game.getString("game"), game.getInt("score")) else -cost
        if (before != null) jar = before + delta
        val effects = if (game != null && paysWhenTold) """[{"type":"coins_earned","summary":"Earned $delta coins!"}]""" else "[]"
        val now = jar
        holdVisit?.await(5, TimeUnit.SECONDS)
        val coins = if (before == null) "" else ""","household_coins":$now,"coins_delta":$delta"""
        return MockResponse().setBody("""{"kid":${detail()},"reply":{"text":"Again, again!","emote":"giggle","mood":"happy","pose":"wave"},"tool_effects":$effects,"stage_up":null,"journal_entry":{"id":"j${told.size}","kid_id":"k1","parent_id":"p1","parent_name":"Alex","action_type":"feed","option_id":null,"kid_reply":"Again, again!","mood":"happy","emote":"giggle","tool_effects":[],"created_at":"2026-12-30T16:00:00Z"},"llm_used":true$coins}""")
    }

    private fun household() = object : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse {
            val path = request.path!!.removePrefix("/api/v1").substringBefore('?')
            val body = if (request.body.size == 0L) JSONObject() else JSONObject(request.body.readUtf8())
            return when (path) {
                "/ws" -> MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        live = webSocket
                        if (greets) webSocket.send(CONNECTED)
                    }
                })
                "/kids" -> MockResponse().setBody(Nursery(listOf(kid), session.householdName, jar).json().toString()).also { looks.incrementAndGet() }
                "/kids/k1" -> MockResponse().setBody(detail().toString())
                "/kids/k1/interact" -> interact(body)
                "/wallet" -> MockResponse().setBody(wallet()).also { recounts.incrementAndGet() }
                "/wallet/earn" -> {
                    val earned = if (capped) 0 else Coins.worth(body.getString("source"), body.getInt("score"))
                    jar = jar!! + earned
                    val reply = MockResponse().setBodyDelay(if (slow && banked.isEmpty()) 400 else 0, TimeUnit.MILLISECONDS)
                        .setBody("""{"coins":$jar,"earned":$earned,"capped":$capped,"note":"Earned $earned coins!"}""")
                    banked += body
                    holdPayout?.await(5, TimeUnit.SECONDS)
                    mishap?.invoke(reply) ?: reply
                }
                "/catalog" -> MockResponse().setBody(app.assets.open("catalog.json").bufferedReader().use { it.readText() })
                else -> MockResponse().setResponseCode(503)
            }
        }
    }

    private fun launch(coins: Int? = 120, k: KidSummary = mochi, before: () -> Unit = {}) {
        jar = coins
        kid = k
        app.store.signIn(server.url("/").toString(), session)
        server.dispatcher = household()
        before()
        launchApp()
        focus()
        item("Fridge notes, ${kid.unreadNotesCount} unread")
    }

    private fun playStars() {
        click("Star Catch")
        click("Start playing")
        advance(200)
        val board = item("Play. Tap the drifting stars. How many can we gather in 15 seconds?")
        for (star in board.config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].take(3)) star.action()
        advance(15200)
        item("Score 3")
    }

    private fun waitFor(what: String, ready: () -> Boolean) {
        val until = System.nanoTime() + 6_000_000_000L
        while (!ready()) {
            check(System.nanoTime() < until) { what }
            advance(20)
            Thread.sleep(5)
        }
    }

    @Test
    fun aToldRoundIsPaidByItsVisitOnly() {
        launch()
        item("120 coins in our jar")
        click("Play")
        playStars()
        val worth = Coins.worth("star_catch", 3)
        assertEquals(9, worth)
        item("+9 coins for Our Nursery!")
        item("New best!")
        shot("minigame_celebration_portrait")
        assertTrue("Nothing is banked while the kid might still hear about it", banked.isEmpty())
        click("Tell Mochi!")
        item("Again, again!")
        item("129 coins in our jar")
        advance(400)
        assertTrue(banked.isEmpty())
        assertEquals(3, told.single().getJSONObject("minigame_result").getInt("score"))
        assertEquals(3, KinlingStore(app).best(Game.star_catch))
    }

    @Test
    fun roundsLeftBehindAreBankedOnce() {
        launch()
        click("Play")
        playStars()
        click("Play again")
        waitFor("The first round wasn't banked") { banked.size == 1 }
        item("Start playing")
        click("Start playing")
        advance(15400)
        item("Big hugs!")
        item("Best 3")
        click("Close")
        waitFor("The second round wasn't banked") { banked.size == 2 }
        item("135 coins in our jar")
        advance(500)
        assertEquals(2, banked.size)
        assertTrue(told.isEmpty())
        val run = banked.first()
        assertEquals("star_catch", run.getString("source"))
        assertEquals("minigame", run.getString("mode"))
        assertEquals("k1", run.getString("kid_id"))
        assertEquals(3, run.getInt("score"))
        assertEquals(15, run.getInt("duration_seconds"))
    }

    @Test
    fun overlappingPayoutsKeepTheNewestBalance() {
        slow = true
        launch()
        click("Play")
        playStars()
        click("Play again")
        click("Start playing")
        advance(15400)
        item("Big hugs!")
        click("Close")
        waitFor("The second round wasn't banked") { banked.size == 2 }
        item("135 coins in our jar")
        Thread.sleep(500)
        item("135 coins in our jar")
    }

    @Test
    fun aRoundLeftBySwipingTheAppAwayIsBankedNextTime() {
        val run = EarnRequest("star_catch", "minigame", 7, 15, "k1")
        launch { app.store.owe(run) }
        waitFor("The round was forgotten") { banked.size == 1 }
        item("132 coins in our jar")
        assertEquals(run, Wire.earn(banked.single()))
        assertNull(KinlingStore(app).untold)
        click("Play")
        playStars()
        assertEquals("Safe on disk while the kid waits to hear", 3, KinlingStore(app).untold!!.score)
        click("Tell Mochi!")
        item("Again, again!")
        assertNull(KinlingStore(app).untold)
        assertEquals(1, banked.size)
        app.store.owe(run)
        app.store.signOut()
        assertNull("Somebody else's nursery owes nothing", KinlingStore(app).untold)
    }

    /** A server that only knows `/wallet/earn` still pays for a round the kid heard about. */
    @Test
    fun aVisitThatPaysNothingBanksTheRound() {
        paysWhenTold = false
        launch()
        click("Play")
        playStars()
        click("Tell Mochi!")
        waitFor("Never banked") { banked.size == 1 }
        item("129 coins in our jar")
    }

    @Test
    fun aRefusedVisitKeepsItsCoinsAndAFullJarSaysSo() {
        refuse = true
        launch()
        click("Play")
        playStars()
        click("Tell Mochi!")
        item("Shhh, sleeping.")
        waitFor("Never banked") { banked.size == 1 }
        item("129 coins in our jar")
        capped = true
        click("Play")
        playStars()
        click("Close")
        waitFor("Never banked") { banked.size == 2 }
        advance(200)
        click("Play")
        playStars()
        item("Our jar is brim-full for now. More fits soon!")
    }

    @Test
    fun treatsCostCoinsAndEssentialsNeverDo() {
        launch(12, mochi.copy(speciesProfile = Catalog.bundled(app).nature(Species.panda)))
        item("Day kid, Bubble bath")
        click("Feed")
        item("Loves bamboo snacks and cozy night sleep")
        item("Play games to earn coins")
        assertFalse(enabled("Bamboo Dumplings"))
        assertEquals("2 more coins to go", state("Bamboo Dumplings"))
        assertTrue(enabled("Warm Toast & Water"))
        assertTrue(count("Loves this!") > 0)
        click("Honey Pancakes")
        item("Again, again!")
        item("2 coins in our jar")
        click("Feed")
        assertFalse(enabled("Honey Pancakes"))
        click("Warm Toast & Water")
        waitFor("Toast is free") { told.size == 2 }
        item("2 coins in our jar")
        click("Feed")
        click("Play games to earn coins")
        item("Star Catch")
        item("Block Tower")
    }

    /** Sam can spend the last coins while our drawer is open. */
    @Test
    fun aRaceForTheLastCoinsEndsKindly() {
        launch(12)
        click("Feed")
        jar = 3
        click("Honey Pancakes")
        item("The jar needs a few more")
        item("That treat is 10 coins, and we have 3. One quick game helps.")
        item("3 coins in our jar")
        shot("nursery_shortage_live")
        click("Play a game to earn coins!")
        absent("The jar needs a few more")
        playStars()
    }

    @Test
    fun theJarFollowsTheWholeFamilyLive() {
        launch()
        waitFor("No socket") { live != null }
        click("120 coins in our jar")
        item("Star Catch (score 21)")
        item("+24")
        item("Honey Pancakes for Mochi")
        item("−10")
        jar = 154
        live!!.send("""{"type":"wallet_updated","payload":{"coins":154,"delta":34,"parent_name":"Sam","source":"block","detail":"Block (score 1420)"}}""")
        item("154 coins")
        shot("coin_jar_portrait")
        click("Close")
        item("154 coins in our jar")
        assertEquals(154, KinlingStore(app).nursery!!.householdCoins)
        assertEquals(154, KinlingStore(app).widget!!.householdCoins)
    }

    @Test
    fun anOlderServerHasNoPricesAndNoJar() {
        launch(null)
        absent("120 coins in our jar")
        click("Feed")
        assertTrue(enabled("Bamboo Dumplings"))
        absent("Free")
        absent("Play games to earn coins")
        click("Bamboo Dumplings")
        item("Again, again!")
        click("Play")
        playStars()
        assertEquals(0, count("+9 coins for Our Nursery!"))
        click("Play again")
        advance(300)
        assertTrue(banked.isEmpty())
    }

    @Test
    fun oneTapFromAnAlertToItsDrawer() {
        val dusty = mochi.copy(name = "Pebble", species = Species.chinchilla, unreadNotesCount = 0,
            speciesProfile = Catalog.bundled(app).nature(Species.chinchilla),
            careAlerts = listOf(
                CareAlert("comfort", "gentle", "Pebble could use a cuddle", "A very good moment for a hug."),
                CareAlert("bath", "soon", "Pebble needs a velvet dust bath!", "Where did the poof go?")))
        launch(120, dusty)
        item("Nocturnal, Dust bath")
        absent("Pebble could use a cuddle")
        click("Pebble needs a velvet dust bath!")
        item("Splish, splash!")
        item("Dust baths, never water. Up and bouncing all night")
        item("Velvet Dust Bath")
        kid = dusty.copy(careAlerts = emptyList())
        click("Velvet Dust Bath")
        item("108 coins in our jar")
        absent("Pebble needs a velvet dust bath!")
    }

    @Test
    fun anEggCheersFromItsNest() {
        launch(120, mochi.copy(stage = Stage.egg, unreadNotesCount = 0))
        click("120 coins in our jar")
        click("Play a game to earn coins!")
        playStars()
        absent("Tell Mochi!")
        click("Play again")
        waitFor("Never banked") { banked.size == 1 }
    }

    // -- Slow replies and newer news ----------------------------------------------------------

    private fun pay(coins: Int) =
        live!!.send("""{"type":"wallet_updated","payload":{"coins":$coins,"delta":0,"parent_name":"Sam","source":"feed","detail":"Honey Pancakes for Mochi"}}""")

    /** Long enough for anything already on its way to arrive. */
    private fun linger() = repeat(30) {
        advance(20)
        Thread.sleep(10)
    }

    @Test
    fun aSlowPayoutNeverHidesNewerLiveCoins() {
        launch()
        val hold = CountDownLatch(1)
        holdPayout = hold
        click("Play")
        playStars()
        click("Close")
        waitFor("Never banked") { banked.size == 1 }
        assertEquals("The payout's reply will say so", 129, jar)
        jar = 99
        pay(99)
        item("99 coins in our jar")
        hold.countDown()
        waitFor("Nobody asked again") { recounts.get() > 0 }
        linger()
        item("99 coins in our jar")
        assertEquals(99, KinlingStore(app).nursery!!.householdCoins)
    }

    /** The other way around: the live news is from just before the payout, and the reply is the newer one. */
    @Test
    fun liveCoinsFromBeforeThePayoutDontStick() {
        launch()
        val hold = CountDownLatch(1)
        holdPayout = hold
        click("Play")
        playStars()
        jar = 110
        click("Close")
        waitFor("Never banked") { banked.size == 1 }
        pay(110)
        item("110 coins in our jar")
        hold.countDown()
        item("119 coins in our jar")
        assertEquals(1, banked.size)
    }

    @Test
    fun aSlowPayoutNeverUndoesATreat() {
        launch()
        val hold = CountDownLatch(1)
        holdPayout = hold
        click("Play")
        playStars()
        click("Close")
        waitFor("Never banked") { banked.size == 1 }
        click("Feed")
        click("Honey Pancakes")
        item("119 coins in our jar")
        hold.countDown()
        waitFor("Nobody asked again") { recounts.get() > 0 }
        linger()
        item("119 coins in our jar")
    }

    /** A visit can take more than a minute, which is plenty of time for a co-parent to go shopping. */
    @Test
    fun aSlowVisitNeverHidesNewerLiveCoins() {
        launch()
        val hold = CountDownLatch(1)
        holdVisit = hold
        click("Feed")
        click("Honey Pancakes")
        waitFor("Never fed") { told.size == 1 && jar == 110 }
        jar = 64
        pay(64)
        item("64 coins in our jar")
        hold.countDown()
        item("Again, again!")
        waitFor("Nobody asked again") { recounts.get() > 0 }
        linger()
        item("64 coins in our jar")
    }

    // -- Out of reach -------------------------------------------------------------------------

    private val run = EarnRequest("star_catch", "minigame", 7, 15, "k1")
    private val scopes = mutableListOf<CoroutineScope>()

    @After
    fun closeHomes() = scopes.forEach { it.cancel() }

    /** What a freshly started app would know, and nothing else. The one before it is gone. */
    private fun restart(http: okhttp3.OkHttpClient = transport): Family {
        closeHomes()
        val store = KinlingStore(app)
        val scope = CoroutineScope(Dispatchers.Main).also(scopes::add)
        return Family(store, session, scope, Catalog.bundled(app), KinlingApiClient(store.server, session.token, http)) {}
    }

    /** One address only. After a timeout OkHttp tries a name's next one, where this server isn't listening. */
    private val here get() = "http://127.0.0.1:${server.port}"

    private fun signInHere() {
        jar = 120
        kid = mochi
        server.dispatcher = household()
        val store = KinlingStore(app)
        store.signIn(here, session)
        store.cache(Nursery(listOf(mochi), session.householdName, 120))
    }

    /** Every connection fails with [failure] before a single byte is sent. */
    private fun offline(failure: () -> IOException, tries: AtomicInteger) = transport.newBuilder()
        .connectionPool(okhttp3.ConnectionPool())
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                failure().let {
                    if (it is UnknownHostException) {
                        tries.incrementAndGet()
                        throw it
                    }
                }
                return Dns.SYSTEM.lookup(hostname)
            }
        })
        .socketFactory(object : SocketFactory() {
            override fun createSocket() = object : Socket() {
                override fun connect(endpoint: SocketAddress?, timeout: Int) {
                    tries.incrementAndGet()
                    throw failure()
                }
            }
            override fun createSocket(host: String?, port: Int) = throw UnsupportedOperationException()
            override fun createSocket(host: String?, port: Int, near: InetAddress?, nearPort: Int) = throw UnsupportedOperationException()
            override fun createSocket(host: InetAddress?, port: Int) = throw UnsupportedOperationException()
            override fun createSocket(host: InetAddress?, port: Int, near: InetAddress?, nearPort: Int) = throw UnsupportedOperationException()
        })
        .build()

    @Test
    fun offlineRoundsOutliveRestartsAndArePaidOnce() {
        val second = run.copy(score = 0)
        val failures = listOf<() -> IOException>(
            { ConnectException("Connection refused") },
            { UnknownHostException("nursery.example") },
            { NoRouteToHostException("No route to host") },
            { SocketException("Network is unreachable") },
            // A timeout too, but nobody was there to hear anything yet.
            { SocketTimeoutException("failed to connect") },
        )
        for (failure in failures) {
            val name = failure().toString()
            banked.clear()
            signInHere()
            val tries = AtomicInteger()
            val away = offline(failure, tries)
            var home = restart(away)
            home.game = Game.star_catch
            home.finish(run)
            home.game = null
            waitFor("$name never tried") { tries.get() >= 1 }
            linger()
            assertEquals(name, listOf(run), KinlingStore(app).owed)
            assertNull(KinlingStore(app).untold)
            // A second round doesn't push the first one out.
            home.finish(second)
            home.game = null
            waitFor("$name never tried again") { tries.get() >= 2 }
            linger()
            assertEquals(name, listOf(run, second), KinlingStore(app).owed)

            // Swiped away, and opened again somewhere without signal.
            val before = tries.get()
            home = restart(away)
            home.refresh()
            home.settle()
            waitFor("$name never tried after a restart") { tries.get() >= before + 2 }
            linger()
            assertEquals(name, listOf(run, second), KinlingStore(app).owed)
            assertTrue(name, banked.isEmpty())

            // Home again. Nothing but the connection coming back sets this off.
            home = restart()
            home.event(Event.Connected("p1", listOf("p1")))
            waitFor("$name was never paid") { banked.size == 2 }
            waitFor("$name never showed the coins") { home.coins == 138 }
            assertEquals(listOf(run, second), banked.map(Wire::earn))
            assertTrue(KinlingStore(app).owed.isEmpty())
            home = restart()
            home.refresh()
            linger()
            assertEquals("$name was paid twice", 2, banked.size)
        }
    }

    @Test
    fun aRoundTheServerMayHaveHeardIsNeverRepeated() {
        val hasty = transport.newBuilder().readTimeout(150, TimeUnit.MILLISECONDS).build()
        val mishaps = mapOf<String, (MockResponse) -> MockResponse>(
            "timeout" to { MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE) },
            "hang up" to { MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST) },
            "half a reply" to { it.setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY) },
            "broken proxy" to { MockResponse().setResponseCode(502) },
        )
        for ((name, trouble) in mishaps) {
            banked.clear()
            signInHere()
            mishap = trouble
            val client = KinlingApiClient(here, session.token, hasty)
            val error = runBlocking { runCatching { client.earn(run) }.exceptionOrNull() as ApiError }
            assertTrue("$name counts as sent", error.sent)
            if (name == "timeout") assertTrue("${error.cause}", error.cause is SocketTimeoutException)
            // A hasty client can give up before the server has even written it down.
            waitFor("$name never reached the server") { banked.size == 1 }
            banked.clear()
            val home = restart(hasty)
            home.finish(run)
            home.settle()
            waitFor("$name never arrived") { banked.isNotEmpty() }
            assertTrue("$name was off the list before it was sent", KinlingStore(app).owed.isEmpty())
            linger()
            mishap = null
            home.event(Event.Connected("p1", listOf("p1")))
            linger()
            val next = restart()
            next.refresh()
            next.settle()
            linger()
            assertEquals("$name was paid twice", 1, banked.size)
        }
    }

    /** Telling the kid without a signal keeps the round. Telling it through a bad line may have paid already. */
    @Test
    fun anUnheardVisitKeepsItsRound() {
        signInHere()
        val tries = AtomicInteger()
        var home = restart(offline({ ConnectException("Connection refused") }, tries))
        home.game = Game.star_catch
        home.finish(run)
        home.care(GameResult(Game.star_catch, 7, "Seven stars").interaction())
        assertEquals("Still on disk while it's connecting", run, KinlingStore(app).untold)
        waitFor("Never tried") { tries.get() >= 1 && !home.busy }
        linger()
        assertNotNull(home.error)
        assertNull(KinlingStore(app).untold)
        assertEquals(listOf(run), KinlingStore(app).owed)
        home = restart()
        home.refresh()
        waitFor("Never paid") { banked.size == 1 }
        linger()
        assertEquals(1, banked.size)
        assertTrue(told.isEmpty())
    }

    /** The real screens on a phone in a tunnel, then out of it. Two rounds, no restart, no taps to collect. */
    @Test
    fun theJarCatchesUpWhenTheConnectionReturns() {
        val port = ServerSocket(0).use { it.localPort }
        jar = 120
        kid = mochi
        app.store.signIn("http://127.0.0.1:$port", session)
        app.store.cache(Nursery(listOf(mochi), session.householdName, 120))
        launchApp()
        focus()
        click("Play")
        playStars()
        click("Play again")
        click("Start playing")
        advance(15400)
        item("Big hugs!")
        click("Close")
        linger()
        assertEquals(listOf(3, 0), KinlingStore(app).owed.map { it.score })
        item("120 coins in our jar")
        greets = true
        val back = MockWebServer()
        back.dispatcher = household()
        back.start(InetAddress.getByName("127.0.0.1"), port)
        try {
            advance(31_000)
            waitFor("Never paid") { banked.size == 2 }
            item("135 coins in our jar")
            linger()
            assertEquals(2, banked.size)
            assertTrue(KinlingStore(app).owed.isEmpty())
        } finally {
            leave()
            back.shutdown()
        }
    }

    /** Reconnecting pays for old rounds, but not for the one whose kid is about to hear about it. */
    @Test
    fun reconnectingLeavesTheRoundOnScreenAlone() {
        launch()
        click("Play")
        playStars()
        val before = looks.get()
        live!!.send(CONNECTED)
        waitFor("Never refreshed") { looks.get() > before }
        linger()
        assertTrue(banked.isEmpty())
        click("Tell Mochi!")
        item("Again, again!")
        item("129 coins in our jar")
        linger()
        assertTrue("Paid by the visit and the bank", banked.isEmpty())
        assertEquals(1, told.size)
    }

    private companion object {
        const val CONNECTED = """{"type":"connected","payload":{"parent_id":"p1","online_parent_ids":["p1"]}}"""
    }
}
