package dev.dyna.kinling

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OnboardingTest {
    private val server = MockWebServer()
    private val app get() = RuntimeEnvironment.getApplication() as KinlingApp
    private val controller by lazy { Robolectric.buildActivity(MainActivity::class.java) }
    private lateinit var view: View
    private lateinit var root: RootForTest
    private val health =
        """{"ok":true,"app":"kinling-server","version":"1","household_name":"Our Nursery","llm_configured":false,"parent_count":0,"kid_count":0}"""
    private val emptyFamily = """{"ok":true,"household_name":"Our Nursery","parents":[]}"""

    @Before fun start() = server.start()

    @After
    fun stop() {
        if (::view.isInitialized) {
            controller.pause().stop().destroy()
            shadowOf(Looper.getMainLooper()).idle()
        }
        server.shutdown()
    }

    private fun launchApp() {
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

    private fun item(label: String, edit: Boolean = false): SemanticsNode {
        val until = System.nanoTime() + 6_000_000_000L
        while (true) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40))
            view.measure(
                View.MeasureSpec.makeMeasureSpec(780, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1688, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 780, 1688)
            root.measureAndLayoutForTest()
            val nodes = root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
            val target =
                nodes.find { node ->
                    val matches =
                        node.config.getOrNull(SemanticsProperties.Text)?.any {
                            it.text == label
                        } == true ||
                            node.config
                                .getOrNull(SemanticsProperties.ContentDescription)
                                ?.contains(label) == true
                    matches && (!edit || SemanticsActions.SetText in node.config)
                }
            if (target != null) return target
            check(System.nanoTime() < until) {
                "Missing $label. ${nodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }}"
            }
            Thread.sleep(5)
        }
    }

    private fun click(label: String) {
        assertTrue(label, item(label).config[SemanticsActions.OnClick].action!!.invoke())
    }

    private fun type(label: String, text: String) {
        assertTrue(
            item(label, true)
                .config[SemanticsActions.SetText]
                .action!!
                .invoke(AnnotatedString(text))
        )
    }

    @Test
    fun signedOutParentCanConnectDirectlyAndBackOutOfFirstJoin() {
        server.enqueue(MockResponse().setBody(health))
        server.enqueue(MockResponse().setBody(emptyFamily))
        app.store.signIn(server.url("/").toString(), session)
        app.store.signOut()
        launchApp()
        type("Household password", "test")
        assertFalse(SemanticsProperties.Disabled in item("Meet your family").config)
        click("Meet your family")
        item("Meet the new parent")
        assertEquals(2, server.requestCount)
        assertEquals("/api/v1/health", server.takeRequest().path)
        assertEquals("/api/v1/auth/verify", server.takeRequest().path)
        click("Go back")
        item("Find your household")
        val password = item("Household password", true).config[SemanticsProperties.EditableText]
        assertEquals("", password.text)
        assertTrue(SemanticsProperties.Disabled in item("Meet your family").config)
    }

    @Test
    fun backingOutOfJoinKeepsExistingParents() {
        val profile = session.json().getJSONObject("parent")
        server.enqueue(MockResponse().setBody(health))
        server.enqueue(
            MockResponse().setBody(
                """{"ok":true,"household_name":"Our Nursery","parents":[$profile]}"""
            )
        )
        launchApp()
        type("Server address", server.url("/").toString())
        type("Household password", "test")
        click("Meet your family")
        click("+  Join as a new parent")
        item("Meet the new parent")
        click("Go back")
        item("Who’s parenting?")
        item(parent.displayName)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun wrongServerNeverReceivesThePassword() {
        server.enqueue(MockResponse().setBody(health.replace("kinling-server", "other")))
        launchApp()
        type("Server address", server.url("/").toString())
        type("Household password", "test")
        click("Meet your family")
        item("This address isn’t a Kinling household.")
        assertEquals(1, server.requestCount)
        assertEquals("/api/v1/health", server.takeRequest().path)
    }

    @Test
    fun newParentAdoptsAndChangesTheme() {
        var adopted: JSONObject? = null
        var created: JSONObject? = null
        val adoptedKid =
            mochi.copy(
                species = Species.red_panda,
                coat = Coat.berry,
                spark = Spark.bold,
                stage = Stage.egg,
            )
        val detail =
            Nursery(listOf(adoptedKid), session.householdName)
                .json()
                .getJSONArray("kids")
                .getJSONObject(0)
        detail.put(
            "personality",
            JSONObject(
                """{"warmth":64,"curiosity":58,"playfulness":61,"bravery":47,"gentleness":72,"expressiveness":59}"""
            ),
        )
        for (key in listOf("favorites", "co_parents", "recent_journal", "unread_notes")) detail.put(
            key,
            JSONArray(),
        )
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val response = MockResponse()
                    val result =
                        when (request.path) {
                            "/api/v1/health" -> health
                            "/api/v1/auth/verify" -> emptyFamily
                            "/api/v1/auth/session" -> {
                                created =
                                    JSONObject(request.body.readUtf8())
                                        .getJSONObject("create_parent")
                                session.json().toString()
                            }
                            "/api/v1/kids" ->
                                if (request.method == "POST") {
                                    adopted = JSONObject(request.body.readUtf8())
                                    response.setResponseCode(201)
                                    """{"kid":$detail,"arrival_reply":{"text":"A happy wiggle!","emote":"wiggle","mood":"cozy","pose":"cuddle"}}"""
                                } else
                                    Nursery(
                                            if (adopted == null) emptyList()
                                            else listOf(adoptedKid),
                                            session.householdName,
                                        )
                                        .json()
                                        .toString()
                            else -> return response.setResponseCode(503)
                        }
                    return response.setBody(result)
                }
            }
        launchApp()
        type("Server address", server.url("/").toString())
        click("Check server")
        item("Our Nursery")
        type("Household password", "test")
        click("Meet your family")
        type("Your name", "Dyna")
        type("What should I call you?", "Dada")
        click("Star")
        click("Join the family")
        click("Adopt a Kinling")
        type("Name", "Mochi")
        click("Red panda")
        click("Berry")
        click("Bold")
        click("Start as an egg")
        click("Bring them home")
        item("A happy wiggle!")
        click("Cottage")
        item("Mochi")
        assertEquals(Theme.COTTAGE, app.store.theme)
        assertEquals("star", created!!.getString("avatar_badge"))
        assertEquals("red_panda", adopted!!.getString("species"))
        assertEquals("berry", adopted!!.getString("coat"))
        assertEquals("bold", adopted!!.getString("spark"))
        assertTrue(adopted!!.getBoolean("start_as_egg"))
        assertEquals(adoptedKid, app.store.nursery!!.kids.single())
    }
}
