package dev.dyna.kinling

import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.nullblock.ui.ActiveGame
import java.io.IOException
import java.math.*
import java.net.*
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicInteger
import javax.net.SocketFactory
import kotlin.math.log2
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

/** A small household with its own coins and a real activity, for everything that fills or empties the shared jar. */
abstract class JarHarness : ActivityHarness() {
    protected lateinit var kid: KidSummary
    /** The first Kinling is still to be adopted. */
    @Volatile protected var childless = false
    /** Keeps a look at the family from being answered until it opens. What it says was true when it was asked. */
    @Volatile protected var holdKids: CountDownLatch? = null
    /** Null is a server from before there were coins. */
    @Volatile protected var jar: Int? = 120
    /** Whether hearing about a game fills the jar, as the real server does. */
    @Volatile protected var paysWhenTold = true
    @Volatile protected var refuse = false
    /** How many more coins the server pays this half hour. */
    @Volatile protected var room = Int.MAX_VALUE
    /** It pays nothing more at all for now. */
    protected var capped
        get() = room == 0
        set(value) { room = if (value) 0 else Int.MAX_VALUE }
    /** Holds back the first payout's reply, the way a phone network might. */
    @Volatile protected var slow = false
    /** Keeps a finished payout or visit from being answered until it opens. */
    @Volatile protected var holdPayout: CountDownLatch? = null
    @Volatile protected var holdVisit: CountDownLatch? = null
    /** What happens to a payout after the server wrote it down. */
    @Volatile protected var mishap: ((MockResponse) -> MockResponse)? = null
    /** Whether the socket says hello, which makes the app look around again. */
    @Volatile protected var greets = false
    protected val recounts = AtomicInteger()
    protected val looks = AtomicInteger()
    @Volatile protected var live: WebSocket? = null
    protected val told = CopyOnWriteArrayList<JSONObject>()
    protected val banked = CopyOnWriteArrayList<JSONObject>()

    protected fun wallet() = """{"coins":$jar,"recent":[
        {"id":"w2","parent_name":"Sam","delta":24,"source":"star_catch","detail":"Star Catch (score 21)","created_at":"2026-12-30T16:00:00Z"},
        {"id":"w1","parent_name":"Alex","delta":-10,"source":"feed","detail":"Honey Pancakes for Mochi","created_at":"2026-12-30T15:00:00Z"}]}"""

    protected fun detail() = Nursery(listOf(kid), session.householdName).json().getJSONArray("kids").getJSONObject(0).apply {
        put("personality", JSONObject("""{"warmth":64,"curiosity":58,"playfulness":61,"bravery":47,"gentleness":72,"expressiveness":59}"""))
        for (key in listOf("favorites", "unread_notes", "co_parents", "recent_journal")) put(key, JSONArray())
    }

    /** The server's own sums, before either cap. */
    internal fun worth(run: EarnRequest): Int {
        val par = PARS[run.source] ?: return Coins.worth(run)
        val earned = 4 + minOf(12.0, run.durationSeconds / 12.0) + 8 * log2(1 + run.score / par.toDouble())
        return maxOf(4, BigDecimal(earned * (PACES[run.mode] ?: 1.0)).setScale(0, RoundingMode.HALF_EVEN).toInt())
    }

    protected fun interact(body: JSONObject): MockResponse {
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

    protected fun household() = object : Dispatcher() {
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
                "/kids" -> MockResponse().setBody(Nursery(if (childless) emptyList() else listOf(kid), session.householdName, jar).json().toString()).also {
                    looks.incrementAndGet()
                    holdKids?.await(5, TimeUnit.SECONDS)
                }
                "/widget" -> if (childless) MockResponse().setResponseCode(404).setBody("""{"code":"no_kids","detail":"There are no kids in this nursery yet"}""")
                    else MockResponse().setBody(kid.snapshot("2026-12-30T16:00:00Z", jar).json().toString())
                "/kids/k1" -> MockResponse().setBody(detail().toString())
                "/kids/k1/interact" -> interact(body)
                "/wallet" -> MockResponse().setBody(wallet()).also { recounts.incrementAndGet() }
                "/wallet/earn" -> {
                    // Two caps, and one word for both: the most a single run can pay, and the most a half hour can.
                    val worth = worth(Wire.earn(body))
                    val earned = minOf(worth, RUN_CAP, room)
                    room -= if (room == Int.MAX_VALUE) 0 else earned
                    jar = jar!! + earned
                    val reply = MockResponse().setBodyDelay(if (slow && banked.isEmpty()) 400 else 0, TimeUnit.MILLISECONDS)
                        .setBody("""{"coins":$jar,"earned":$earned,"capped":${earned < worth},"note":"Earned $earned coins!"}""")
                    banked += body
                    holdPayout?.await(5, TimeUnit.SECONDS)
                    mishap?.invoke(reply) ?: reply
                }
                "/catalog" -> MockResponse().setBody(app.assets.open("catalog.json").bufferedReader().use { it.readText() })
                else -> MockResponse().setResponseCode(503)
            }
        }
    }

    protected fun launch(coins: Int? = 120, k: KidSummary = mochi, before: () -> Unit = {}) {
        jar = coins
        kid = k
        app.store.signIn(server.url("/").toString(), session)
        server.dispatcher = household()
        before()
        launchApp()
        focus()
        item(if (childless) "Adopt a Kinling" else "Fridge notes, ${kid.unreadNotesCount} unread")
    }

    protected val graph get() = app.arcade.graph

    protected fun ready() = waitFor("The boards never opened") {
        graph.session.engine != null && graph.crystalSession.engine != null && graph.wordSession.engine != null &&
            ActiveGame.entries.none { graph.live(it).busy }
    }

    /** From wherever we are to the board of [game], the way a parent gets there. */
    protected fun sitDown(game: ActiveGame) {
        if (count("Puzzle arcade") == 0) click("Games")
        // A board that was left comes up first. Games once more leads from there to all of them.
        if (count("Puzzle arcade") == 0) click("Games")
        item("Puzzle arcade")
        ready()
        click(game.title)
        waitFor("$game isn't on the table") { graph.live(game).active }
    }

    protected fun playStars() {
        click("Star Catch")
        click("Start playing")
        advance(200)
        val board = item("Play. Tap the drifting stars. How many can we gather in 15 seconds?")
        for (star in board.config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].take(3)) star.action()
        advance(15200)
        item("Score 3")
    }

    protected fun waitFor(what: String, ready: () -> Boolean) {
        val until = System.nanoTime() + 6_000_000_000L
        while (!ready()) {
            check(System.nanoTime() < until) { what }
            advance(20)
            Thread.sleep(5)
        }
    }

    protected fun pay(coins: Int) =
        live!!.send("""{"type":"wallet_updated","payload":{"coins":$coins,"delta":0,"parent_name":"Sam","source":"feed","detail":"Honey Pancakes for Mochi"}}""")

    /** Long enough for anything already on its way to arrive. */
    protected fun linger() = repeat(30) {
        advance(20)
        Thread.sleep(10)
    }

    protected val scopes = mutableListOf<CoroutineScope>()

    @After
    fun closeHomes() = scopes.forEach { it.cancel() }

    /** What a freshly started app would know, and nothing else. The one before it is gone. */
    internal fun restart(http: okhttp3.OkHttpClient = transport): Family {
        closeHomes()
        val store = KinlingStore(app)
        val scope = CoroutineScope(Dispatchers.Main).also(scopes::add)
        return Family(store, session, scope, Catalog.bundled(app), KinlingApiClient(store.server, session.token, http)) {}
    }

    /** One address only. After a timeout OkHttp tries a name's next one, where this server isn't listening. */
    protected val here get() = "http://127.0.0.1:${server.port}"

    protected fun signInHere() {
        jar = 120
        kid = mochi
        server.dispatcher = household()
        val store = KinlingStore(app)
        store.signIn(here, session)
        store.cache(Nursery(listOf(mochi), session.householdName, 120))
    }

    /** Every connection fails with [failure] before a single byte is sent. */
    protected fun offline(failure: () -> IOException, tries: AtomicInteger) = transport.newBuilder()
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

    protected companion object {
        /** Out of a board or the lab, in the arcade's own line over them. */
        const val HUB = "Back to all games"
        const val RUN_CAP = 60
        val PARS = mapOf("block" to 1000, "crystal" to 2500, "words" to 1500)
        val PACES = mapOf("pure" to 1.0, "classic" to 1.0, "daily" to 1.2, "zen" to .8, "blitz" to 1.2, "flux" to 1.1, "arcane" to 1.1, "cipher" to 1.1)
        const val CONNECTED = """{"type":"connected","payload":{"parent_id":"p1","online_parent_ids":["p1"]}}"""
    }
}
