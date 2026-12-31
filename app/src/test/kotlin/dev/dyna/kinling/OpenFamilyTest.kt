package dev.dyna.kinling

import dev.dyna.kinling.net.*
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Two parents and their kid's shared world, over a small 1.1 server. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OpenFamilyTest : ActivityHarness() {
    private val date="2026-12-30T16:00:00Z"
    private val lost="The tin-can phone went quiet."
    private val profile=session.json().getJSONObject("parent")
    private val calls=CopyOnWriteArrayList<Pair<String,JSONObject>>()
    private val memories=CopyOnWriteArrayList<JSONObject>()
    private val promises=CopyOnWriteArrayList<JSONObject>()
    private val keepsakes=CopyOnWriteArrayList<JSONObject>()
    @Volatile private var broken=""
    @Volatile private var modern=true
    @Volatile private var live:WebSocket?=null

    private fun summary()=Nursery(listOf(mochi),session.householdName).json().getJSONArray("kids").getJSONObject(0)
    private fun detail()=summary().apply {
        put("personality",JSONObject("""{"warmth":64,"curiosity":58,"playfulness":61,"bravery":47,"gentleness":72,"expressiveness":59}"""))
        for(key in listOf("favorites","unread_notes","recent_journal")) put(key,JSONArray())
        put("co_parents",JSONArray("""[{"parent_id":"p2","display_name":"Sam","kid_calls_me":"Mama","avatar_color":"rose","avatar_badge":"heart","last_interaction_at":"$date","last_action_summary":"Read a star story"}]"""))
    }
    private fun memory(id:String,who:String,name:String,fact:String)=
        JSONObject("""{"id":"$id","category":"habit","fact":"$fact","emotional_weight":3,"pinned":false,"source":"llm","created_at":"$date","updated_at":"$date"}""")
            .apply { if(modern) put("parent_id",who).put("parent_name",name) }
    private fun promise(id:String,kind:String,title:String,status:String="open")=
        JSONObject("""{"id":"$id","kind":"$kind","title":"$title","detail":"About $id","status":"$status","visibility":"shared","with_parent_name":"Sam","note":"","created_at":"$date","updated_at":"$date"}""")
    private fun keepsake(id:String,title:String)=
        JSONObject("""{"id":"$id","kind":"drawing","title":"$title","detail":"About $id","made_with":["Alex","Sam"],"created_at":"$date"}""")
    private val effects=listOf("keepsake_saved","promise_made","promise_updated","question_queued","kid_word_coined","parent_memory_added","bond_updated")
    private fun entry(id:String,reply:String) =
        """{"id":"$id","kid_id":"k1","parent_id":"p2","parent_name":"Sam","action_type":"chat","kid_reply":"$reply","mood":"happy","emote":"giggle","tool_effects":[${effects.joinToString { """{"type":"$it","summary":"Did $it"}""" }}],"created_at":"$date"}"""

    private fun memoryPage()=JSONObject().put("my_memories",JSONArray(memories.filter { it.optString("parent_id","p1")=="p1" }))
        .put("shared_milestones",JSONArray()).put("favorites",JSONArray())
        .put("my_bond",JSONObject("""{"parent_id":"p1","closeness":70,"trust":78,"interaction_count":7}""")).apply {
            if(modern) {
                put("family_memories",JSONArray(memories))
                shared(this)
            }
        }
    private fun shared(json:JSONObject)=json.put("keepsakes",JSONArray(keepsakes)).put("promises",JSONArray(promises.sortedBy { it.getString("status")!="open" }))
        .put("co_parent_highlights",JSONArray("""[{"parent_id":"p2","display_name":"Sam","kid_calls_me":"Mama","recent_actions":["Played Star Catch (score 11)","Read a star story"],"last_interaction_at":"$date"}]"""))
    private fun MutableList<JSONObject>.change(id:String,body:JSONObject)=single { it.getString("id")==id }
        .apply { for(key in body.keys()) put(key,body.get(key)) }

    private fun launch() {
        app.store.signIn(server.url("/").toString(),session)
        server.dispatcher=object:Dispatcher() {
            override fun dispatch(request:RecordedRequest):MockResponse {
                val response=MockResponse()
                val path=request.path!!.removePrefix("/api/v1").substringBefore('?')
                if(path=="/ws") return response.withWebSocketUpgrade(object:WebSocketListener() {
                    override fun onOpen(webSocket:WebSocket,response:Response) { live=webSocket }
                })
                val call="${request.method} $path"
                val body=if(request.body.size==0L) JSONObject() else JSONObject(request.body.readUtf8())
                if(request.method!="GET") calls+=call to body
                if(call==broken) return response.setResponseCode(500).setBody("""{"code":"oops","detail":"$lost"}""")
                fun missing(code:String)=response.setResponseCode(404).setBody("""{"code":"$code","detail":"That one is gone"}""")
                val id=path.substringAfterLast('/')
                val result:Any=when {
                    path=="/kids" -> Nursery(listOf(mochi),session.householdName).json()
                    path=="/kids/k1" -> detail()
                    path=="/kids/k1/interact" -> """{"kid":${detail()},"reply":{"text":"Mama and I sang!","emote":"hum","mood":"cozy","pose":"wave"},"tool_effects":[],"stage_up":null,"journal_entry":${entry("mine","Mama and I sang!")},"llm_used":true}"""
                    path=="/parents" -> """{"parents":[$profile],"me":$profile}"""
                    path=="/kids/k1/notes" -> """{"notes":[]}"""
                    path=="/kids/k1/journal" -> """{"entries":[${entry("j","We drew a frog")}],"has_more":false}"""
                    path=="/kids/k1/memories" -> if(request.method=="GET") memoryPage()
                        else memory("new","p1","Alex",body.getString("fact")).also { memories.add(0,it) }
                    path=="/kids/k1/world" -> if(!modern) return missing("not_found") else shared(JSONObject("""{"action_stats":{"total_interactions":42,"by_action":{"feed":12},"best_minigames":{"star_catch":14,"block_tower":9},"top_options":[{"option_id":"honey_pancakes","label":"Honey Pancakes","count":5}]}}"""))
                    "/memories/" in path -> memories.change(id,body)
                    "/promises/" in path -> if(promises.none { it.getString("id")==id }) return missing("promise_not_found") else promises.change(id,body)
                    "/keepsakes/" in path -> if(!keepsakes.removeIf { it.getString("id")==id }) return missing("keepsake_not_found") else """{"ok":true}"""
                    path=="/catalog" -> app.assets.open("catalog.json").bufferedReader().use { it.readText() }
                    else -> return response.setResponseCode(503)
                }
                return response.setBody(result.toString())
            }
        }
        launchApp()
        item("Mochi")
    }

    private fun family() {
        memories+=memory("m1","p1","Alex","Checks for dragons")
        memories+=memory("m2","p2","Sam","Hums the moon song")
    }
    private fun page(title:String) {
        click("Scrapbook")
        item("Our bond")
        if(title!="Memories") click(title)
    }

    @Test fun everyoneReadsEveryMemoryAndFiltersByParent() {
        family()
        launch()
        page("Memories")
        item("What Mochi remembers about us")
        item("Checks for dragons")
        item("Hums the moon song")
        // Once on the filter and once on the card itself.
        assertEquals(2,count("About Sam"))
        assertEquals(2,count("About Alex"))

        click("About Sam")
        item("What Mochi remembers about Sam")
        absent("Checks for dragons")
        absent("Our bond")
        assertEquals(1,count("About Sam"))

        click("About Alex")
        item("What Mochi remembers about you")
        item("Checks for dragons")
        absent("Hums the moon song")
        click("Everyone")
        item("Hums the moon song")
    }

    @Test fun coParentMemoriesCanBeCorrectedAndStayTheirs() {
        family()
        launch()
        page("Memories")
        click("About Sam")
        click("Edit")
        item("About Sam · the whole family can read it")
        type("Memory","Hums the rain song")
        click("Save memory")
        item("Hums the rain song")
        item("What Mochi remembers about Sam")
        assertEquals("PATCH /kids/k1/memories/m2",calls.last().first)

        // A new one is about us, so it can't vanish behind the open filter.
        click("+ Add memory")
        item("About you · the whole family can read it")
        type("Memory","Makes tiny hats")
        click("Save memory")
        item("Makes tiny hats")
        item("Hums the rain song")
        item("What Mochi remembers about us")
    }

    @Test fun oneParentNeedsNoFilter() {
        memories+=memory("m1","p1","Alex","Checks for dragons")
        launch()
        page("Memories")
        item("What Mochi remembers about you")
        absent("Everyone")
    }

    @Test fun promisesAreKeptDismissedAndBroughtBack() {
        promises+=promise("a","promise","Pillow fort")
        promises+=promise("b","question","Ask about fireflies")
        launch()
        page("Growing up")
        item("2 open")
        item("With Sam")
        item("For Sam")
        click("Mark kept")
        item("Kept: “Pillow fort”")
        item("1 open")
        absent("Mark kept")
        assertEquals("PATCH /kids/k1/promises/a",calls.last().first)
        assertEquals("""{"status":"kept"}""",calls.last().second.toString())

        click("Dismiss")
        item("Let go of “Ask about fireflies”")
        absent("Mark answered")
        assertEquals("passed",calls.last().second.getString("status"))
        click("Undo")
        item("Mark answered")
        absent("Undo")
        assertEquals("open",promises[1].getString("status"))
    }

    @Test fun promiseTroubleShowsOnItsCardAndClears() {
        promises+=promise("a","promise","Pillow fort")
        launch()
        page("Growing up")
        broken="PATCH /kids/k1/promises/a"
        click("Mark kept")
        item(lost)
        absent("Refresh scrapbook")
        item("Mark kept")
        broken=""
        click("Mark kept")
        item("Kept: “Pillow fort”")
        absent(lost)

        // Sam removed it while we were looking. It leaves quietly.
        promises.clear()
        click("Undo")
        item("Make a plan or a promise in the nursery and Mochi will keep it safe here.")
        absent("That one is gone")
        absent("Undo")
    }

    @Test fun longListsWaitBehindOneTap() {
        for(i in 1..6) promises+=promise("p$i","plan","Plan $i")
        for(i in 1..8) keepsakes+=keepsake("k$i","Frog $i")
        launch()
        page("Growing up")
        item("Plan 4")
        item("Frog 6")
        absent("Plan 5")
        absent("Frog 7")
        click("Show all 6 promises")
        item("Plan 6")
        click("Show all 8 keepsakes")
        item("Frog 8")
        click("Show fewer keepsakes")
        item("Show all 8 keepsakes")
        absent("Frog 7")
    }

    @Test fun keptPromisesShowOnceHoweverManyAreOpen() {
        for(i in 1..5) promises+=promise("p$i","plan","Plan $i")
        promises+=promise("done","promise","Pancake picnic","kept")
        launch()
        page("Growing up")
        item("Pancake picnic")
        assertEquals(1,count("Pancake picnic"))
        click("Show all 5 promises")
        item("Plan 5")
        assertEquals(1,count("Pancake picnic"))
        click("Show fewer promises")
        item("Show all 5 promises")
        assertEquals(1,count("Pancake picnic"))
    }

    @Test fun keepsakesHighlightsAndRecords() {
        keepsakes+=keepsake("k1","Bumpy Frog")
        keepsakes+=keepsake("k2","Moon Pebble")
        launch()
        page("Growing up")
        item("2 treasures")
        item("With Alex & Sam · Dec\u00a030")
        item("Sam & Mochi")
        item("Played Star Catch (score 11)")
        item("Star Catch")
        item("14")
        item("Block Tower")
        item("Honey Pancakes ×5")
        item("42 visits")

        broken="DELETE /kids/k1/keepsakes/k1"
        click("Remove Bumpy Frog")
        item("Take this out of the box?")
        click("Remove keepsake")
        item(lost)
        click("Keep it")
        item("Bumpy Frog")
        absent(lost)
        broken=""
        click("Remove Bumpy Frog")
        click("Remove keepsake")
        item("1 treasure")
        absent("Bumpy Frog")

        // Already gone from the other phone: same ending, no error.
        keepsakes.clear()
        click("Remove Moon Pebble")
        click("Remove keepsake")
        item("Paint, build or hunt for pebbles together. What Mochi wants to keep lands in here.")
        absent("That one is gone")
    }

    @Test fun liveVisitsBringTheirKeepsakesAlong() {
        launch()
        page("Growing up")
        item("Paint, build or hunt for pebbles together. What Mochi wants to keep lands in here.")
        // An old failure must not outlive the page's recovery.
        broken="GET /kids/k1/memories"
        send("kid_updated","""{"kid_id":"k1","kid":${summary()}}""")
        item(lost)
        item("Refresh scrapbook")
        broken=""
        keepsakes+=keepsake("k1","Bumpy Frog")
        promises+=promise("a","wish","A shooting star")
        send("interaction","""{"kid_id":"k1","journal_entry":${entry("live","We drew a frog")},"kid":${summary()}}""")
        item("Bumpy Frog")
        item("It came true")
        absent(lost)
        click("Nursery")
        item("We drew a frog")
        for(effect in effects) item("Did $effect")
    }

    @Test fun journalShowsTheWholeFamilysEffects() {
        launch()
        page("Journal")
        item("Sam · Chat")
        for(effect in effects) item("Did $effect")
    }

    @Test fun olderServerHidesWhatItCannotTell() {
        modern=false
        memories+=memory("m1","p1","Alex","Checks for dragons")
        launch()
        page("Memories")
        item("What Mochi remembers about you")
        item("About Alex")
        absent("Everyone")
        click("Growing up")
        item("Bravery")
        for(title in listOf("Promises & plans","Keepsake box","Play & highlights","That one is gone")) absent(title)
    }

    @Test fun promptsAskAboutTheFamily() {
        launch()
        item("Teach a word")
        for(prompt in listOf("What did you do with Sam?","Any promises waiting?","Show me what you made!","How was your day?","Tell me a story")) {
            val before=calls.size
            click(prompt)
            item("Mama and I sang!")
            assertEquals(before+1,calls.size)
            assertEquals("chat",calls.last().second.getString("action_type"))
            assertEquals(prompt,calls.last().second.getString("message"))
        }
    }

    private fun send(type:String,payload:String)=assertTrue(live!!.send("""{"type":"$type","payload":$payload}"""))
}
