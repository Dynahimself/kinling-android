package dev.dyna.kinling

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.*
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.net.Stage
import dev.dyna.kinling.ui.Tab
import dev.dyna.kinling.ui.scrapbook.Closeness
import dev.dyna.kinling.ui.theme.Theme
import dev.dyna.kinling.widget.WidgetStyle
import dev.dyna.nullblock.ui.*
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.mockwebserver.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*

/** One parent thinking of another: who is here, a word on the fridge, and a badge on the home screen. */
class ClosenessTest : HouseHarness() {
    private val server = MockWebServer()
    private val said = CopyOnWriteArrayList<JSONObject>()
    private val asked = CopyOnWriteArrayList<String>()
    /** What the kid does about a note. */
    @Volatile private var effects = """[{"type":"fridge_note_left","summary":"Left a note for Sam"}]"""
    @Volatile private var fridge: List<FridgeNote> = emptyList()
    private val date = "2026-12-30T16:00:00Z"

    @Before fun open() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path!!.removePrefix("/api/v1")
                asked += "${request.method} $path"
                return when (path) {
                    "/kids/k1/notes" -> MockResponse().setBody(JSONObject().put("notes", JSONArray(fridge.map {
                        JSONObject().put("id", it.id).put("kid_id", "k1").put("from_parent_name", it.fromParentName).put("target_parent_id", it.targetParentId)
                            .put("message", it.message).put("doodle_motif", it.doodleMotif).put("is_read", it.isRead).put("created_at", date)
                    })).toString())
                    "/kids/k1/interact" -> {
                        said += JSONObject(request.body.readUtf8())
                        val kid = Nursery(listOf(mochi), "Our Nursery").json().getJSONArray("kids").getJSONObject(0)
                            .put("personality", JSONObject("""{"warmth":64,"curiosity":58,"playfulness":61,"bravery":47,"gentleness":72,"expressiveness":59}"""))
                        for (key in listOf("favorites", "unread_notes", "recent_journal")) kid.put(key, JSONArray())
                        kid.put("co_parents", JSONArray().put(JSONObject("""{"parent_id":"p2","display_name":"Sam","kid_calls_me":"Mama","avatar_color":"rose","avatar_badge":"heart","last_interaction_at":"$date","last_action_summary":"Read a star story"}""")))
                        MockResponse().setBody("""{"kid":$kid,"reply":{"text":"I used the good magnet!","emote":"giggle","mood":"cozy","pose":"wave"},"tool_effects":$effects,"stage_up":null,
                            "journal_entry":{"id":"j","kid_id":"k1","parent_id":"p1","parent_name":"Alex","action_type":"chat","option_id":null,"kid_reply":"I used the good magnet!","mood":"happy","emote":"nom","tool_effects":[],"created_at":"$date"},"llm_used":true}""")
                    }
                    else -> MockResponse().setResponseCode(503)
                }
            }
        }
        server.start()
    }

    @After fun shut() = server.shutdown()

    private fun coParent(id: String, name: String, called: String, color: AvatarColor, minutes: Long, did: String?) =
        CoParent(id, name, called, color, Badge.heart, Instant.now().minusSeconds(60 * minutes).toString(), did)
    private val sam = coParent("p2", "Sam", "Mama", AvatarColor.rose, 20, "Read a star story")

    private fun Phone.settle(kid: KidSummary = mochi, others: List<CoParent> = listOf(sam), here: List<String> = listOf("p2")) {
        home.detail = KidDetail(kid, Personality(72.0, 85.0, 68.0, 41.0, 76.0, 62.0), emptyList(), null, others, emptyList(), emptyList())
        home.parents = others.map { Parent(it.parentId, it.displayName, it.kidCallsMe, it.color, it.badge, it.lastInteractionAt) }
        home.online = here
        idle(200)
    }

    private fun Phone.nodes(): List<SemanticsNode> {
        fun find(v: View): RootForTest? = v as? RootForTest ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        return find(view)!!.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private fun Phone.chip() = nodes().single { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Open fridge notes" }

    private val news = listOf(FridgeNote("n1", "k1", "Sam", "p1", "Mama and I stacked SEVEN blocks! I saved the blue one so you can do the top.", "blocks", false, date),
        FridgeNote("n2", "k1", "Sam", "p1", "I saw a star that looked like your hat.", "star", true, date))

    private class Look(val width: Int, val height: Int, val text: Float, val theme: Theme, val time: Daylight = Daylight.Morning)

    private val looks = listOf(Look(320, 660, 1.3f, Theme.STORYBOOK), Look(390, 844, 1f, Theme.CATPPUCCIN_MOCHA, Daylight.Night), Look(390, 844, 1.3f, Theme.STICKERBOOK), Look(1050, 590, 1f, Theme.COTTAGE, Daylight.Evening))

    @Test fun whoIsHereIsOneTapFromTheFridge() {
        fridge = news
        for (s in looks) house(s.width, s.height, s.theme, s.text, time = s.time, server = server.url("/").toString()) {
            settle()
            assertTrue(shows("Online"))
            assertEquals("${s.width} at ${s.text}", emptyList<String>(), cut())
            val density = context.resources.displayMetrics.density
            val chip = chip()
            assertTrue("${chip.size}", chip.size.height >= 44 * density && chip.boundsInRoot.right <= s.width * density)
            // As tall as a finger wants it, and still not in anybody's way.
            val mine = chip.boundsInRoot
            assertEquals("${s.width} at ${s.text}: all of it shows", chip.size.height.toFloat(), mine.height, .5f)
            for (other in nodes()) if (other.id != chip.id && SemanticsActions.OnClick in other.config)
                assertFalse("${s.width} at ${s.text}: $mine and ${other.boundsInRoot}", mine.overlaps(other.boundsInRoot))
            if (s.width == 390 && s.text == 1f) {
                // Everything there is to press is there without scrolling, all of it.
                val last = nodes().single { it.config.getOrNull(SemanticsProperties.Text)?.any { line -> line.text == "Teach a word" } == true }
                assertEquals("The last row isn't cut off", last.size.height.toFloat(), last.boundsInRoot.height, .5f)
            }
            png("closeness_nursery_${s.width}_${s.text}".replace('.', '_'))
            chip.config[SemanticsActions.OnClick].action!!.invoke()
            await("Mama and I stacked SEVEN blocks! I saved the blue one so you can do the top.")
            idle(600)
            assertEquals(Panel.Notes, home.panel)
            assertEquals("${s.width} at ${s.text}", emptyList<String>(), cut())
            for (note in Closeness.entries) assertTrue(note.label, shows(note.label))
            png("closeness_notes_${s.width}_${s.text}".replace('.', '_'))
            asked.clear()
        }
    }

    @Test fun oneTapAndTheKidWritesIt() = house(server = server.url("/").toString()) {
        for (note in Closeness.entries) {
            settle()
            home.panel = Panel.Notes
            await(note.label)
            val before = said.size
            click(note.label)
            pumpUntil("the kid to answer") { said.size > before && !home.busy }
            idle(300)
            val request = said.last()
            assertEquals("chat", request.getString("action_type"))
            assertTrue("$request", request.getString("message").let { "Sam" in it && note.words in it })
            assertEquals("Back where the kid is", Tab.Nursery to null, home.tab to home.panel)
            assertTrue("${home.error} ${texts()}", shows("I used the good magnet!"))
            assertTrue(shows("Left a note for Sam"))
            assertFalse(shows("No note for Sam this time"))
        }
        assertEquals(Closeness.entries.size, said.size)
    }

    /** The kid may say no. Then a parent shouldn't wait for an answer to a note that isn't there. */
    @Test fun whenTheKidForgetsItSaysSo() = house(server = server.url("/").toString()) {
        effects = "[]"
        settle()
        home.panel = Panel.Notes
        await("Missing you")
        click("Missing you")
        pumpUntil("the kid to answer") { said.size == 1 && !home.busy }
        idle(300)
        assertTrue("${home.error} ${texts()}", shows("I used the good magnet!"))
        assertTrue(shows("No note for Sam this time"))
        // Any other talk is none of the fridge's business.
        home.care(Interaction(Action.chat, message = "Hello"))
        pumpUntil("the kid to answer") { said.size == 2 && !home.busy }
        idle(300)
        assertFalse(shows("No note for Sam this time"))
    }

    @Test fun thereIsSomebodyToWriteToAndSomebodyWhoCan() {
        house(server = server.url("/").toString()) {
            settle(others = emptyList(), here = emptyList())
            assertFalse("Nobody to be online", nodes().any { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Open fridge notes" })
            home.panel = Panel.Notes
            idle(500)
            for (note in Closeness.entries) assertFalse(note.label, shows(note.label))
        }
        house(kid = mochi.copy(stage = Stage.egg), server = server.url("/").toString()) {
            settle(mochi.copy(stage = Stage.egg))
            home.panel = Panel.Notes
            await("Mochi can write them as soon as it hatches.")
            for (note in Closeness.entries) assertFalse(note.label, shows(note.label))
        }
        // Three of them: whoever is picked gets it.
        house(320, 660, text = 1.3f, server = server.url("/").toString()) {
            settle(others = listOf(sam, coParent("p3", "Jo", "Auntie", AvatarColor.sky, 300, null)), here = emptyList())
            assertFalse("Nobody is here", chip().config.toString().contains("Online"))
            home.panel = Panel.Notes
            await("A quick note for Sam")
            click("Jo")
            idle(200)
            assertTrue(shows("A quick note for Jo"))
            assertEquals(emptyList<String>(), cut())
            click("Studying")
            pumpUntil("the kid to answer") { said.size == 1 && !home.busy }
            assertTrue(said.single().getString("message").let { "Jo" in it && Closeness.STUDYING.words in it })
        }
    }

    /** Whoever is here goes before whoever was here last, and a dropped line proves nothing about anybody. */
    @Test fun whoeverIsHereComesFirst() = house(server = server.url("/").toString()) {
        val jo = coParent("p3", "Jo", "Auntie", AvatarColor.sky, 3000, "Played Star Catch (score 14)")
        fun named() = chip().config[SemanticsProperties.Text].map { it.text }
        settle(others = listOf(sam, jo), here = emptyList())
        assertEquals("Sam", named().first())
        assertFalse("Online" in named())
        home.online = listOf("p3")
        idle(200)
        assertEquals(listOf("Jo", "Online"), named().take(2))
        home.connection = Connection.Paused
        idle(200)
        assertEquals("Sam", named().first())
        assertFalse("Online" in named())
    }

    @Test fun aBadgeAndAStyleForTheHomeScreen() {
        for ((width, height, text) in listOf(Triple(390, 3600, 1f), Triple(320, 4600, 1.3f), Triple(1050, 2400, 1f))) {
            KinlingStore(context).apply {
                frame(WidgetStyle.LIVING_ROOM)
                feel(ParentVibe.NONE)
                decorate(Room.nursery, RoomDecor(RugStyle.CHECKER, LampStyle.STAR_GARLAND, RoomToy.TOY_BASKET))
            }
            house(width, height, if (width == 1050) Theme.NORD_SLATE else Theme.STORYBOOK, text, time = if (width == 1050) Daylight.Night else Daylight.Morning) {
                click("Settings")
                idle(300)
                for (style in WidgetStyle.entries.reversed()) {
                    heard.clear()
                    click(style.label)
                    idle(200)
                    assertEquals(listOf(Cue.Chime), heard)
                    assertEquals(style, home.store.widgetStyle)
                    assertEquals("It's still there tomorrow", style, KinlingStore(context).widgetStyle)
                    assertEquals(listOf(style), WidgetStyle.entries.filter { selected(it.label) })
                    assertTrue(shows(style.line))
                    assertTrue("The preview follows", shows("Widget preview, ${style.label}"))
                }
                for (vibe in ParentVibe.entries.reversed()) {
                    click(vibe.label)
                    idle(100)
                    assertEquals(vibe, home.store.vibe)
                    assertEquals(vibe, KinlingStore(context).vibe)
                    assertEquals(listOf(vibe), ParentVibe.entries.filter { selected(it.label) })
                }
                click("Status Card")
                click("Free to hang")
                idle(200)
                assertEquals("$width x $height", emptyList<String>(), cut())
                assertTrue("No sliders", nodes().none { SemanticsActions.SetProgress in it.config })
                png("closeness_settings_$width")
                home.store.signOut()
                assertEquals("They belong to the phone", WidgetStyle.STATUS_CARD to ParentVibe.FREE_TO_HANG, KinlingStore(context).run { widgetStyle to vibe })
            }
        }
    }
}
