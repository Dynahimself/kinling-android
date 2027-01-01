package dev.dyna.kinling

import dev.dyna.kinling.audio.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.scrapbook.labelled
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.*
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*

class ProtocolTest {
    private val mock = MockWebServer()
    private val nursery = Nursery(listOf(mochi), "Our Nursery")
    private val profile = session.json().getJSONObject("parent")
    private val summary = nursery.json().getJSONArray("kids").getJSONObject(0)
    private val detail =
        JSONObject(summary.toString()).apply {
            put(
                "personality",
                JSONObject(
                    """{"warmth":64,"curiosity":58,"playfulness":61,"bravery":47,"gentleness":72,"expressiveness":59}"""
                ),
            )
            for (field in listOf("favorites", "co_parents", "recent_journal", "unread_notes")) put(
                field,
                org.json.JSONArray(),
            )
        }
    private val reply =
        JSONObject(
            """{"text":"Hello!","emote":"wiggle","mood":"cozy","pose":"cuddle","doodle_tag":"egg"}"""
        )
    private val entry =
        JSONObject(
            """{"id":"j","kid_id":"k1","parent_id":"p1","parent_name":"Alex","action_type":"feed","kid_reply":"Hi","mood":"happy","emote":"nom","tool_effects":[],"created_at":"now"}"""
        )
    private val memory =
        """{"id":"m","category":"habit","fact":"pancakes","emotional_weight":3,"pinned":true,"source":"manual","created_at":"now","updated_at":"now"}"""
    private val note =
        """{"id":"n","kid_id":"k1","from_parent_name":"Sam","target_parent_id":"p1","message":"hi","is_read":false,"created_at":"now"}"""
    private val ok = """{"ok":true}"""

    private fun enqueue(body: Any, code: Int = 200) {
        mock.enqueue(MockResponse().setResponseCode(code).setBody(body.toString()))
    }

    private fun sent(path: String, method: String = "GET", auth: Boolean = true): JSONObject {
        val call = mock.takeRequest(3, TimeUnit.SECONDS)!!
        assertEquals("/api/v1$path", call.path)
        assertEquals(method, call.method)
        assertEquals(if (auth) "Bearer test_only" else null, call.getHeader("Authorization"))
        return if (call.body.size == 0L) JSONObject() else JSONObject(call.body.readUtf8())
    }

    @Before fun start() = mock.start(InetAddress.getByName("127.0.0.1"), 0)

    @After fun stop() = mock.shutdown()

    @Test
    fun addressesAndCache() {
        assertEquals("http://100.64.0.1:8420", normalizeUrl(" 100.64.0.1:8420/ "))
        assertEquals("https://example.com/sub", normalizeUrl("https://example.com/sub/api/v1/"))
        for (address in listOf("", "ftp://test", "http://user:pass@test", "abc?a=b", "a b")) {
            assertThrows(ApiError::class.java) { normalizeUrl(address) }
        }
        assertEquals(nursery, Wire.nursery(nursery.json()))
        assertEquals(session, Wire.session(session.json()))
        val snapshot = mochi.snapshot("now")
        assertEquals(snapshot, Wire.widget(snapshot.json()))
        val grown = mochi.copy(nextStageXp = null, stage = Stage.big_kid)
        assertEquals(grown, Wire.nursery(nursery.copy(kids = listOf(grown)).json()).kids.single())
        assertFalse(nursery.json().toString().contains("my_bond"))
    }

    @Test
    fun speciesCoinsAndAlertsSurviveTheTrip() {
        val kid = mochi.copy(
            species = Species.chinchilla,
            speciesProfile = SpeciesProfile(SleepSchedule.crepuscular, BathStyle.dust, "Dust, never water.", listOf("timothy_hay_biscuits")),
            careAlerts = listOf(dustBath, bedtime),
        )
        val family = Nursery(listOf(kid), "Our Nursery", 120)
        assertEquals(family, Wire.nursery(family.json()))
        val snapshot = kid.snapshot("now", 120)
        assertEquals(snapshot, Wire.widget(snapshot.json()))
        assertEquals(CareNeed.Bath, kid.careAlerts[0].need)
        assertTrue(kid.careAlerts[0].rank < kid.careAlerts[1].rank)
        for (species in Species.entries) {
            val json = family.copy(kids = listOf(kid.copy(species = species))).json()
            assertEquals(species, Wire.nursery(json).kids.single().species)
        }
    }

    @Test
    fun olderServersHaveNoCoinsProfilesOrAlerts() {
        val old = JSONObject(nursery.json().toString()).apply {
            remove("household_coins")
            getJSONArray("kids").getJSONObject(0).apply {
                remove("species_profile")
                remove("care_alerts")
            }
        }
        val family = Wire.nursery(old)
        assertNull("Unknown isn't the same as broke", family.householdCoins)
        assertNull(family.kids.single().speciesProfile)
        assertTrue(family.kids.single().careAlerts.isEmpty())
        // And a newer one may know rhythms we don't.
        val odd = JSONObject(family.json().toString()).apply {
            getJSONArray("kids").getJSONObject(0).put("species_profile",
                JSONObject("""{"sleep_schedule":"lunar","bath_style":"sand","care_tip":"Hm.","loved_foods":[]}"""))
        }
        assertEquals(1, Wire.nursery(odd).kids.size)
    }

    private val here get() = "http://127.0.0.1:${mock.port}"
    private val purse = """{"coins":96,"recent":[]}"""

    /** One good answer, after which the server hangs up without a word, like any server after a few quiet seconds. */
    private suspend fun leaveAStaleConnection(api: KinlingApiClient) {
        mock.enqueue(MockResponse().setBody(purse).setSocketPolicy(SocketPolicy.DISCONNECT_AT_END))
        assertEquals(96, api.wallet().coins)
        sent("/wallet")
    }

    @Test
    fun looksSurviveAConnectionTheServerGaveUp() = runBlocking {
        val api = KinlingApiClient(here, session.token)
        leaveAStaleConnection(api)
        enqueue(purse.replace("96", "31"))
        assertEquals(31, api.wallet().coins)
        assertEquals("on a new connection", 0, mock.takeRequest(3, TimeUnit.SECONDS)!!.sequenceNumber)
        leaveAStaleConnection(api)
        enqueue(nursery.json())
        assertEquals(nursery, api.kids())
        sent("/kids")

        // Everything else that only looks. What it would have seen doesn't matter here, only that the server was asked.
        val looks = mapOf<String, suspend () -> Any>(
            "/health" to { api.health() },
            "/parents" to { api.parents() },
            "/catalog" to { api.catalog() },
            "/widget" to { api.widget() },
            "/kids/k1" to { api.kid("k1") },
            "/kids/k1/memories" to { api.memories("k1") },
            "/kids/k1/world" to { api.world("k1") },
            "/kids/k1/notes" to { api.notes("k1") },
            "/kids/k1/journal?limit=40" to { api.journal("k1") },
        )
        for ((path, look) in looks) {
            leaveAStaleConnection(api)
            enqueue("""{"code":"heard","detail":"Yes?"}""", 418)
            assertEquals(path, "heard", (runCatching { look() }.exceptionOrNull() as ApiError).code)
            sent(path, auth = path != "/health")
        }
    }

    /** Looks come in bursts, and only the first of them should have to wait for a connection. */
    @Test
    fun looksShareAConnectionAndChangesNeverBorrowIt() = runBlocking {
        val api = KinlingApiClient(here, session.token, transport.newBuilder().connectionPool(ConnectionPool()).build())
        for (turn in 0..1) {
            enqueue(purse)
            assertEquals(96, api.wallet().coins)
            val look = mock.takeRequest(3, TimeUnit.SECONDS)!!
            assertEquals("look $turn", turn, look.sequenceNumber)
            assertNotEquals("close", look.getHeader("Connection"))
        }
        enqueue(ok)
        assertTrue(api.readNote("k1", "n"))
        assertEquals("a change, next to a healthy connection", 0, mock.takeRequest(3, TimeUnit.SECONDS)!!.sequenceNumber)
        enqueue(purse)
        assertEquals(96, api.wallet().coins)
        assertEquals("which is still there", 2, mock.takeRequest(3, TimeUnit.SECONDS)!!.sequenceNumber)
    }

    /** A name can have an address where nobody listens, like an IPv6 one. Looks try the next, and changes follow them. */
    @Test
    fun changesGoWhereLooksWereAnswered() = runBlocking {
        val http = transport.newBuilder().connectionPool(ConnectionPool()).dns(object : Dns {
            override fun lookup(hostname: String) = listOf("127.0.0.2", "127.0.0.1").map(InetAddress::getByName)
        }).build()
        val api = KinlingApiClient("http://two-doors.test:${mock.port}", session.token, http)
        enqueue(purse)
        assertEquals(96, api.wallet().coins)
        sent("/wallet")
        enqueue(ok)
        assertTrue(api.readNote("k1", "n"))
        sent("/kids/k1/notes/n/read", "POST")
        enqueue("""{"coins":108,"earned":12,"capped":false,"note":"Nice!"}""")
        // Somebody else's client, say after signing in again, knows it too.
        val next = KinlingApiClient("http://two-doors.test:${mock.port}", session.token, http)
        assertEquals(108, next.earn(EarnRequest("block", "pure", 2000, 61, "k1")).coins)
        sent("/wallet/earn", "POST")
        Unit
    }

    /** A stale connection can't swallow it, and nothing repeats it once the server may have heard, whatever client we were given. */
    @Test
    fun whatChangesSomethingIsNeverSentTwice() = runBlocking {
        val eager = transport.newBuilder().retryOnConnectionFailure(true).connectionPool(ConnectionPool()).build()
        for (http in listOf(transport, eager)) {
            val api = KinlingApiClient(here, session.token, http)
            val visit = """{"kid":$detail,"reply":$reply,"tool_effects":[],"stage_up":null,"journal_entry":$entry,"llm_used":false}"""
            val writes = mapOf<String, Pair<Any, suspend () -> Any>>(
                "POST /wallet/earn" to ("""{"coins":108,"earned":12,"capped":false,"note":"Nice!"}""" to
                    { api.earn(EarnRequest("block", "pure", 2000, 61, "k1")) }),
                "POST /kids/k1/interact" to (visit to { api.interact("k1", Interaction(Action.feed, "honey_pancakes")) }),
                "POST /kids/k1/hatch" to (visit to { api.hatch("k1") }),
                "POST /kids/k1/notes/n/read" to (ok to { api.readNote("k1", "n") }),
                "PATCH /kids/k1" to (detail to { api.updateKid("k1", KidPatch(room = Room.kitchen)) }),
                "DELETE /kids/k1" to (ok to { api.archive("k1") }),
            )
            for ((name, case) in writes) {
                val (answer, write) = case
                val (method, path) = name.split(' ')
                leaveAStaleConnection(api)
                var before = mock.requestCount
                enqueue(answer)
                write()
                val heard = mock.takeRequest(3, TimeUnit.SECONDS)!!
                assertEquals(name, "$method /api/v1$path", "${heard.method} ${heard.path}")
                assertEquals("$name on a connection of its own", 0, heard.sequenceNumber)
                assertEquals("$name leaves none behind", "close", heard.getHeader("Connection"))
                assertEquals("$name went out again", before + 1, mock.requestCount)

                before = mock.requestCount
                mock.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
                // Left for anybody who tries again.
                enqueue(purse)
                val error = runCatching { write() }.exceptionOrNull() as ApiError
                assertEquals("$name without a reply", "unreachable", error.code)
                assertTrue("$name may have been heard", error.sent)
                assertEquals("$name was heard twice", before + 1, mock.requestCount)
                sent(path, method)
                assertEquals(96, api.wallet().coins)
                sent("/wallet")
            }
        }
    }

    @Test
    fun theSharedWallet() = runBlocking {
        val api = KinlingApiClient(mock.url("/").toString(), session.token)
        enqueue("""{"coins":96,"recent":[{"id":"w","parent_name":"Sam","delta":-24,"source":"feed","detail":"Mango Slices for Mochi","created_at":"now"}]}""")
        val wallet = api.wallet()
        assertEquals(96, wallet.coins)
        assertEquals(-24, wallet.recent.single().delta)
        sent("/wallet")

        enqueue("""{"coins":108,"earned":12,"capped":false,"note":"Nice catch!"}""")
        val earned = api.earn(EarnRequest("star_catch", "timed", 9, 15, "k1"))
        assertEquals(108, earned.coins)
        assertEquals(12, earned.earned)
        val body = sent("/wallet/earn", "POST")
        assertEquals("star_catch", body.getString("source"))
        assertEquals(9, body.getInt("score"))

        enqueue("""{"code":"insufficient_coins","detail":"That costs 24 coins.","required":24,"balance":7}""", 409)
        val short = runCatching { api.interact("k1", Interaction(Action.feed, "mango_slices")) }.exceptionOrNull() as ApiError
        assertEquals("insufficient_coins", short.code)
        assertEquals(24, short.required)
        assertEquals(7, short.balance)
        sent("/kids/k1/interact", "POST")

        val event = Wire.event(JSONObject("""{"type":"wallet_updated","payload":{"coins":131,"delta":11,"parent_name":"Sam","source":"star_catch","detail":"Star Catch"}}"""))
        assertEquals(Event.Wallet(131, 11, "Sam", "star_catch", "Star Catch"), event)
    }

    @Test
    fun loginAndParents() = runBlocking {
        val api = KinlingApiClient(mock.url("/").toString(), session.token)
        enqueue(
            """{"ok":true,"app":"kinling-server","version":"1","household_name":"Our Nursery","llm_configured":true,"parent_count":1,"kid_count":2}"""
        )
        assertEquals(2, api.health().kidCount)
        sent("/health", auth = false)
        enqueue("""{"detail":"Wrong household password","code":"invalid_password"}""", 401)
        val error = runCatching { api.verify("bad") }.exceptionOrNull() as ApiError
        assertEquals(401, error.status)
        assertEquals("invalid_password", error.code)
        assertEquals("Wrong household password", error.detail)
        sent("/auth/verify", "POST", false)
        enqueue("""{"ok":true,"household_name":"Our Nursery","parents":[$profile]}""")
        assertEquals(parent, api.verify("test").parents.single())
        assertEquals("test", sent("/auth/verify", "POST", false).getString("password"))
        enqueue(session.json())
        assertEquals(session, api.session("test", parent.id))
        assertEquals(parent.id, sent("/auth/session", "POST", false).getString("parent_id"))
        enqueue(session.json())
        api.session("test", create = ParentFields("Alex", "Papa", AvatarColor.sage, Badge.star))
        assertEquals(
            "star",
            sent("/auth/session", "POST", false)
                .getJSONObject("create_parent")
                .getString("avatar_badge"),
        )
        enqueue("""{"parents":[$profile],"me":$profile}""")
        assertEquals(parent, api.parents().me)
        sent("/parents")
        enqueue(profile)
        api.updateParent(ParentFields(kidCallsMe = "Papa"))
        assertEquals(1, sent("/parents/me", "PATCH").length())
        enqueue(ok)
        assertTrue(api.logout())
        sent("/auth/logout", "POST")
        Unit
    }

    @Test
    fun missingOrUnusableErrorFieldsHaveReadableDefaults() = runBlocking {
        val api = KinlingApiClient(mock.url("/").toString())
        val bodies = listOf(
            "{}",
            """{"error":"unavailable"}""",
            """{"code":null,"detail":null}""",
            """{"code":" ","detail":" "}""",
            """{"detail":[]}""",
            """{"detail":[{"msg":null}]}""",
            """{"detail":{"msg":"nested object"}}""",
        )
        for (body in bodies) {
            enqueue(body, 503)
            val error = runCatching { api.health() }.exceptionOrNull() as ApiError
            assertEquals(body, "http_error", error.code)
            assertEquals(body, "Server returned 503. Please try again.", error.detail)
        }
    }

    @Test
    fun validationErrorShowsOnlyTheMessage() = runBlocking {
        val api = KinlingApiClient(mock.url("/").toString())
        enqueue(
            """{"detail":[{"type":"missing","loc":["body","password"],"msg":"Field required","input":{}}]}""",
            422,
        )
        val error = runCatching { api.verify("test") }.exceptionOrNull() as ApiError
        assertEquals(422, error.status)
        assertEquals("http_error", error.code)
        assertEquals("Field required", error.detail)
    }

    @Test
    fun adoptionAndInteractions() = runBlocking {
        val api = KinlingApiClient(mock.url("/").toString(), session.token)
        enqueue(nursery.json())
        assertEquals(nursery, api.kids())
        sent("/kids")
        enqueue("""{"kid":$detail,"arrival_reply":$reply}""", 201)
        val result = api.adopt(Adopt("Mochi", Species.panda, Coat.classic, Spark.gentle, true))
        assertEquals(mochi, result.kid.kid)
        assertTrue(sent("/kids", "POST").getBoolean("start_as_egg"))
        enqueue(detail)
        assertEquals(mochi, api.kid("k1").kid)
        sent("/kids/k1")
        enqueue(detail)
        api.updateKid("k1", KidPatch(accessory = Accessory.sleep_cap))
        assertEquals("sleep_cap", sent("/kids/k1", "PATCH").getString("equipped_accessory"))
        enqueue("""{"foods":[]}""")
        assertTrue(api.catalog().has("foods"))
        sent("/catalog")
        val response =
            """{"kid":$detail,"reply":$reply,"tool_effects":[],"stage_up":null,"journal_entry":$entry,"llm_used":false}"""
        enqueue(response)
        assertNull(
            api.interact(
                    "k1",
                    Interaction(Action.minigame, result = GameResult(Game.star_catch, 8, "stars")),
                )
                .stageUp
        )
        assertEquals(
            "star_catch",
            sent("/kids/k1/interact", "POST").getJSONObject("minigame_result").getString("game"),
        )
        enqueue(
            JSONObject(response)
                .put(
                    "stage_up",
                    JSONObject(
                        """{"previous_stage":"egg","new_stage":"baby","unlocked_accessories":["tiny_overalls"],"celebration_note":"Welcome"}"""
                    ),
                )
        )
        assertEquals(Stage.baby, api.hatch("k1").stageUp?.newStage)
        sent("/kids/k1/hatch", "POST")
        enqueue(ok)
        assertTrue(api.archive("k1"))
        sent("/kids/k1", "DELETE")
        Unit
    }

    @Test
    fun memoriesJournalAndNotes() = runBlocking {
        val api = KinlingApiClient(mock.url("/").toString(), session.token)
        enqueue("""{"my_memories":[$memory],"shared_milestones":[],"favorites":[]}""")
        assertEquals("pancakes", api.memories("k1").myMemories.single().fact)
        sent("/kids/k1/memories")
        enqueue(memory)
        api.addMemory("k1", MemoryFields(Category.habit, "pancakes", 3, true))
        assertEquals(3, sent("/kids/k1/memories", "POST").getInt("emotional_weight"))
        enqueue(memory)
        api.updateMemory("k1", "m", MemoryFields(pinned = true))
        assertTrue(sent("/kids/k1/memories/m", "PATCH").getBoolean("pinned"))
        enqueue(ok)
        api.deleteMemory("k1", "m")
        sent("/kids/k1/memories/m", "DELETE")
        enqueue("""{"notes":[$note]}""")
        assertEquals("hi", api.notes("k1").single().message)
        sent("/kids/k1/notes")
        enqueue(ok)
        api.readNote("k1", "n")
        sent("/kids/k1/notes/n/read", "POST")
        enqueue("""{"entries":[$entry],"has_more":false}""")
        assertEquals("j", api.journal("k1", beforeId = "a+b").entries.single().id)
        sent("/kids/k1/journal?limit=40&before_id=a%2Bb")
        enqueue(mochi.snapshot("now").json())
        assertEquals("Mochi", api.widget("k1").name)
        sent("/widget?kid_id=k1")
        Unit
    }

    private val keepsake =
        """{"id":"ks","kind":"drawing","title":"Bumpy Green Frog","detail":"One tooth","made_with":["Alex","Sam"],"created_at":"then"}"""
    private val promise =
        """{"id":"pr","kind":"question","title":"For Sam","detail":"Do fireflies nap?","status":"open","visibility":"shared","with_parent_name":null,"note":"","created_at":"then","updated_at":"now"}"""
    private val highlight =
        """{"parent_id":"p2","display_name":"Sam","kid_calls_me":"Mama","recent_actions":["Played Star Catch (score 11)"],"last_interaction_at":null}"""

    @Test
    fun openFamilyMemories() = runBlocking {
        val api = KinlingApiClient(mock.url("/").toString(), session.token)
        val mine = JSONObject(memory).put("parent_id", "p1").put("parent_name", "Alex")
        val theirs = JSONObject(memory).put("id", "m2").put("parent_id", "p2").put("parent_name", "Sam")
        enqueue(
            """{"my_memories":[$mine],"family_memories":[$mine,$theirs],"shared_milestones":[],"favorites":[],"keepsakes":[$keepsake],"promises":[$promise],"co_parent_highlights":[$highlight]}"""
        )
        val book = api.memories("k1")
        assertEquals(listOf("Alex"), book.myMemories.map { it.parentName })
        assertEquals(listOf("p1", "p2"), book.familyMemories.map { it.parentId })
        assertEquals(
            Keepsake("ks", "drawing", "Bumpy Green Frog", "One tooth", listOf("Alex", "Sam"), "then"),
            book.keepsakes.single(),
        )
        assertEquals(
            KidPromise("pr", "question", "For Sam", "Do fireflies nap?", "open", "shared", null, "", "then", "now"),
            book.promises.single(),
        )
        assertEquals(
            CoParentHighlight("p2", "Sam", "Mama", listOf("Played Star Catch (score 11)"), null),
            book.coParentHighlights.single(),
        )
        assertEquals(book, book.labelled(parent))
        sent("/kids/k1/memories")
        Unit
    }

    @Test
    fun olderServerLeavesTheNewPagesEmpty() {
        val body = """{"my_memories":[$memory],"shared_milestones":[],"favorites":[],"my_bond":null}"""
        for (json in listOf(JSONObject(body), JSONObject(body).put("promises", JSONObject.NULL))) {
            val book = Wire.memories(json)
            assertEquals("", book.myMemories.single().parentId)
            assertEquals("", book.myMemories.single().parentName)
            assertTrue(book.familyMemories.isEmpty())
            assertTrue(book.keepsakes.isEmpty())
            assertTrue(book.promises.isEmpty())
            assertTrue(book.coParentHighlights.isEmpty())
            // What it did send is ours.
            val labelled = book.labelled(parent).familyMemories.single()
            assertEquals("p1", labelled.parentId)
            assertEquals("Alex", labelled.parentName)
        }
    }

    @Test
    fun worldPromisesAndKeepsakes() = runBlocking {
        val api = KinlingApiClient(mock.url("/").toString(), session.token)
        // Kinds this version has never heard of still arrive.
        val pinecone = JSONObject(keepsake).put("kind", "pinecone").put("detail", JSONObject.NULL)
        enqueue(
            """{"keepsakes":[$pinecone],"promises":[$promise],"co_parent_highlights":[$highlight],"action_stats":{"total_interactions":42,"by_action":{"feed":12,"play":9},"best_minigames":{"block_tower":9,"star_catch":14},"top_options":[{"option_id":"honey_pancakes","label":"Honey Pancakes","count":5}]}}"""
        )
        val world = api.world("k1")
        sent("/kids/k1/world")
        assertEquals("pinecone", world.keepsakes.single().kind)
        assertEquals("", world.keepsakes.single().detail)
        assertEquals("open", world.promises.single().status)
        assertEquals("Mama", world.coParentHighlights.single().kidCallsMe)
        assertEquals(
            ActionStats(
                42,
                mapOf("feed" to 12, "play" to 9),
                mapOf("block_tower" to 9, "star_catch" to 14),
                listOf(TopOption("honey_pancakes", "Honey Pancakes", 5)),
            ),
            world.actionStats,
        )
        enqueue("""{"action_stats":{"total_interactions":0,"by_action":{},"best_minigames":{},"top_options":[]}}""")
        assertTrue(api.world("k1").run { promises.isEmpty() && actionStats.bestMinigames.isEmpty() })
        sent("/kids/k1/world")

        enqueue(JSONObject(promise).put("status", "kept"))
        assertEquals("kept", api.updatePromise("k1", "pr/1", PromiseStatus.kept).status)
        val patch = sent("/kids/k1/promises/pr%2F1", "PATCH")
        assertEquals(listOf("status"), patch.keys().asSequence().toList())
        assertEquals("kept", patch.getString("status"))
        enqueue(JSONObject(promise).put("note", "After the rain"))
        assertEquals("After the rain", api.updatePromise("k1", "pr", note = "After the rain").note)
        assertEquals(listOf("note"), sent("/kids/k1/promises/pr", "PATCH").keys().asSequence().toList())
        enqueue(ok)
        assertTrue(api.deletePromise("k1", "pr"))
        sent("/kids/k1/promises/pr", "DELETE")
        enqueue(ok)
        assertTrue(api.deleteKeepsake("k1", "ks"))
        sent("/kids/k1/keepsakes/ks", "DELETE")

        enqueue("""{"detail":"Not Found"}""", 404)
        assertEquals(404, (runCatching { api.world("k1") }.exceptionOrNull() as ApiError).status)
        Unit
    }

    @Test
    fun forbiddenHandshakeStopsWithoutRetrying() = runBlocking {
        enqueue("Forbidden", 403)
        val client = KinlingSocketClient(mock.url("/").toString(), session.token)
        withTimeout(4000) { client.run() }
        assertEquals(Connection.Unauthorized, client.state.value)
        assertEquals(1, mock.requestCount)
        sent("/ws")
        Unit
    }

    @Test
    fun socketReconnectAndPong() = runBlocking {
        val pong = CompletableDeferred<String>()
        mock.enqueue(
            MockResponse()
                .withWebSocketUpgrade(
                    object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            webSocket.send(
                                """{"type":"connected","payload":{"parent_id":"p1","online_parent_ids":["p1"]}}"""
                            )
                            webSocket.send("""{"type":"ping","payload":{"ts":"now"}}""")
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            pong.complete(text)
                            webSocket.close(1000, "restart")
                        }
                    }
                )
        )
        mock.enqueue(
            MockResponse()
                .withWebSocketUpgrade(
                    object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            webSocket.send(
                                """{"type":"kid_updated","payload":{"kid_id":"k1","kid":$summary}}"""
                            )
                        }
                    }
                )
        )
        val client = KinlingSocketClient(mock.url("/").toString(), session.token)
        val events = async(start = CoroutineStart.UNDISPATCHED) { client.events.take(3).toList() }
        val job = launch { client.run() }
        try {
            withTimeout(8000) {
                assertEquals("pong", JSONObject(pong.await()).getString("type"))
                assertEquals(mochi, (events.await().last() as Event.Updated).kid)
            }
            repeat(2) { sent("/ws") }
        } finally {
            job.cancelAndJoin()
        }
        assertEquals(Connection.Paused, client.state.value)
    }

    @Test
    fun synthHasNoClicksOrClipping() {
        for (cue in Cue.entries) {
            val pcm = CozySynth.render(cue)
            assertEquals(0, pcm.first().toInt())
            assertEquals(0, pcm.last().toInt())
            assertTrue(pcm.max() in 500..16000)
            assertTrue(pcm.min() in -16000..-500)
        }
    }
}
