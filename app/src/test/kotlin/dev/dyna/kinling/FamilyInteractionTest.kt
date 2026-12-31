package dev.dyna.kinling

import android.view.KeyEvent
import androidx.compose.ui.semantics.*
import dev.dyna.kinling.net.*
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.*
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FamilyInteractionTest : ActivityHarness() {
    private var kid=mochi
    private val actions=CopyOnWriteArrayList<JSONObject>()
    private val profile=session.json().getJSONObject("parent")
    private var noteRead=false
    private var memory:JSONObject?=null
    private var archived=false
    private val lost="The tin-can phone went quiet."
    /** Method and path that answers [lost] until cleared. */
    @Volatile private var broken=""
    private val diary=CopyOnWriteArrayList<String>()
    private val journalCalls=CopyOnWriteArrayList<String>()
    @Volatile private var live:WebSocket?=null
    private val date="2026-12-30T16:00:00Z"
    private fun summary()=Nursery(listOf(kid),session.householdName).json().getJSONArray("kids").getJSONObject(0)
    private fun detail()=summary().apply {
        put("personality",JSONObject("""{"warmth":64,"curiosity":58,"playfulness":61,"bravery":47,"gentleness":72,"expressiveness":59}"""))
        for(key in listOf("favorites","unread_notes","co_parents","recent_journal")) put(key,org.json.JSONArray())
    }
    private fun entry(id:String,reply:String) =
        """{"id":"$id","kid_id":"k1","parent_id":"p1","parent_name":"Alex","action_type":"feed","option_id":"honey_pancakes","kid_reply":"$reply","mood":"happy","emote":"nom","tool_effects":[],"created_at":"$date"}"""
    private fun interact(body:JSONObject,hatch:Boolean):String {
        actions+=body
        val action=if(hatch) "hatch" else body.getString("action_type")
        if(hatch) kid=kid.copy(stage=Stage.baby)
        kid=kid.copy(isSleeping=action=="sleep",room=when(action) {
            "feed" -> Room.kitchen
            "bath" -> Room.bath
            "sleep" -> Room.nursery
            else -> kid.room
        })
        val up=if(hatch) """{"previous_stage":"egg","new_stage":"baby","unlocked_accessories":["leaf_crown"],"celebration_note":"First little hello!"}""" else "null"
        val reply="Did $action together"
        return """{"kid":${detail()},"reply":{"text":"$reply","emote":"giggle","mood":"cozy","pose":"wave"},"tool_effects":[{"type":"parent_memory_added","summary":"A new memory of you"}],"stage_up":$up,"journal_entry":${entry("j${actions.size}",reply)},"llm_used":true}"""
    }
    private fun launch(k:KidSummary=mochi) {
        kid=k
        app.store.signIn(server.url("/").toString(),session)
        diary+=entry("recent","New story")
        server.dispatcher=object:Dispatcher() {
            override fun dispatch(request:RecordedRequest):MockResponse {
                val response=MockResponse()
                val path=request.path!!.removePrefix("/api/v1")
                if(path=="/ws") return response.withWebSocketUpgrade(object:WebSocketListener() {
                    override fun onOpen(webSocket:WebSocket,response:Response) { live=webSocket }
                })
                if("${request.method} ${path.substringBefore('?')}"==broken) {
                    return response.setResponseCode(500).setBody("""{"code":"oops","detail":"$lost"}""")
                }
                val body=if(request.body.size==0L) JSONObject() else JSONObject(request.body.readUtf8())
                val result=when(path.substringBefore('?')) {
                    "/kids" -> Nursery(if(archived) emptyList() else listOf(kid),session.householdName).json()
                    "/kids/k1" -> when(request.method) {
                        "DELETE" -> { archived=true; """{"ok":true}""" }
                        "PATCH" -> {
                            kid=kid.copy(room=Room.valueOf(body.optString("room",kid.room.name)),
                                name=body.optString("name",kid.name),
                                equippedAccessory=Accessory.valueOf(body.optString("equipped_accessory",kid.equippedAccessory.name)))
                            detail()
                        }
                        else -> detail()
                    }
                    "/kids/k1/interact","/kids/k1/hatch" -> interact(body,path.endsWith("/hatch"))
                    "/parents" -> """{"parents":[$profile],"me":$profile}"""
                    "/parents/me" -> profile.apply { for(key in body.keys()) put(key,body.get(key)) }
                    "/kids/k1/memories" -> if(request.method=="GET") {
                        """{"my_memories":[${memory ?: ""}],"shared_milestones":[],"favorites":[],"my_bond":{"parent_id":"p1","closeness":70,"trust":78,"interaction_count":7}}"""
                    } else body.put("id","m").put("source","manual").put("created_at",date).put("updated_at",date).also { memory=it }
                    "/kids/k1/memories/m" -> if(request.method=="DELETE") {
                        memory=null
                        """{"ok":true}"""
                    } else memory!!.apply { for(key in body.keys()) put(key,body.get(key)) }
                    "/kids/k1/notes" -> """{"notes":[{"id":"n","kid_id":"k1","from_parent_name":"Sam","target_parent_id":"p1","message":"Look at the moon!","is_read":$noteRead,"created_at":"$date"}]}"""
                    "/kids/k1/notes/n/read" -> {
                        noteRead=true
                        kid=kid.copy(unreadNotesCount=0)
                        """{"ok":true}"""
                    }
                    "/kids/k1/journal" -> {
                        journalCalls+=path
                        if(path.contains("before_id=recent")) """{"entries":[${entry("older","Old story")}],"has_more":false}"""
                        else """{"entries":$diary,"has_more":true}"""
                    }
                    "/catalog" -> app.assets.open("catalog.json").bufferedReader().use { it.readText() }
                    else -> return response.setResponseCode(503)
                }
                return response.setBody(result.toString())
            }
        }
        launchApp()
        item("Mochi")
    }

    @Test fun mealsBathBedtimeAndChat() {
        launch()
        click("Feed")
        type("A note for Mochi (optional)","With berries")
        click("Honey Pancakes")
        item("Did feed together")
        item("A new memory of you")
        assertEquals(Room.kitchen,app.store.nursery!!.kids.single().room)
        assertEquals("With berries",actions.last().getString("message"))
        assertEquals("honey_pancakes",actions.last().getString("option_id"))
        click("Open Bath activities")
        click("Rubber Duck Splash")
        item("Did bath together")
        click("Bedtime")
        click("Tiny dragon")
        click("Read Bedtime Story")
        item("Did story together")
        assertEquals("Tiny dragon",actions.last().getString("message"))
        click("Bedtime")
        click("Tuck In with Quilt")
        item("Did sleep together")
        click("Gentle Wake-Up")
        item("Did wake together")
        type("Talk to Mochi…","How are you?")
        click("Send")
        item("Did chat together")
        click("Teach a word")
        type("Teach a new word","firefly")
        click("Teach")
        item("Did teach together")
        assertEquals("firefly",actions.last().getString("message"))
        assertEquals(7,actions.size)
    }

    @Test fun playEveryBoardAndShareActualScores() {
        launch()
        focus()
        for ((game,label) in listOf("peek_a_boo" to "Peek-a-Boo", "block_tower" to "Block Tower", "star_catch" to "Star Catch")) {
            click("Play")
            click(label)
            click("Start playing")
            advance(80)
            when(game) {
                "peek_a_boo" -> {
                    item("Peek now!")
                    click("Play. Tap when Mochi peeks out. Six little surprises!")
                    item("Found me!")
                    advance(19000)
                }
                "block_tower" -> {
                    val board="Play. Tap to drop a block. Keep the next one over the stack."
                    click(board)
                    // Until the swing is all the way on the other side.
                    advance(2550)
                    click(board)
                    advance(2300)
                }
                else -> {
                    val board=item("Play. Tap the drifting stars. How many can we gather in 15 seconds?")
                    assertTrue(board.config[SemanticsActions.CustomActions].first().action())
                    advance(15200)
                }
            }
            click("Tell Mochi!")
            item("Did minigame together")
            val result=actions.last().getJSONObject("minigame_result")
            assertEquals(game,result.getString("game"))
            assertEquals(game,1,result.getInt("score"))
        }
    }

    private val tower="Play. Tap to drop a block. Keep the next one over the stack."
    private val paused="Paused · come back when you’re ready."
    private fun play(label:String) {
        click("Play")
        click(label)
        click("Start playing")
    }
    /** A second or two in, the block swings back over the cushion. */
    private fun dropFirst() {
        advance(1250)
        touch(tower)
        advance(500)
        item("1 / 9 blocks")
    }

    @Test fun touchWorksOnceTheWindowGainsFocus() {
        launch()
        focus(false)
        play("Block Tower")
        item(paused)
        // Starts the gesture detector while unfocused. This tap must not reach the paused game.
        touch(tower)
        focus()
        item("Playing with Mochi")
        advance(500)
        item("0 / 9 blocks")
        dropFirst()
    }

    @Test fun touchStopsWhenTheWindowLosesFocus() {
        launch()
        focus()
        play("Block Tower")
        item("Playing with Mochi")
        dropFirst()
        focus(false)
        item(paused)
        touch(tower)
        focus()
        item("Playing with Mochi")
        advance(600)
        item("1 / 9 blocks")
        item("One more?")
    }

    @Test fun spaceDropsABlockAndArrowsReachForStars() {
        launch()
        focus()
        play("Block Tower")
        advance(1250)
        press(KeyEvent.KEYCODE_SPACE)
        advance(500)
        item("1 / 9 blocks")
        click("Close")
        play("Star Catch")
        advance(300)
        val ways=listOf(KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_DPAD_DOWN)
        item("0")
        var presses=0
        while(count("0")>0) {
            check(presses<48) { "No star in reach" }
            press(ways[presses++%ways.size])
            press(KeyEvent.KEYCODE_ENTER)
        }
        shot("game_keyboard_portrait")
    }

    @Test fun frameHitchDoesNotSkipTheGame() {
        launch()
        focus()
        play("Star Catch")
        advance(80)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(9))
        advance(80)
        item("15s left")
    }

    @Test fun scrapbookErrorsStayInTheirSheet() {
        launch()
        click("Scrapbook")
        broken="POST /kids/k1/memories"
        click("+ Add memory")
        type("Memory","Tiny dragons")
        click("Save memory")
        item(lost)
        click("Close")
        item("Our bond")
        absent(lost)
        click("+ Add memory")
        item("Save memory")
        absent(lost)
        broken=""
        type("Memory","Tiny dragons")
        click("Save memory")
        item("Tiny dragons")

        // A page error must not follow into a sheet either.
        broken="PATCH /kids/k1/memories/m"
        click("Pin")
        item(lost)
        click("Edit")
        item("Save memory")
        absent(lost)
        click("Close")

        broken="DELETE /kids/k1/memories/m"
        click("Delete")
        click("Delete memory")
        item(lost)
        click("Keep it")
        item("Tiny dragons")
        absent(lost)
        click("Delete")
        item("Forget this memory?")
        absent(lost)
    }

    @Test fun settingsErrorsStayInTheirSheet() {
        launch()
        click("Settings")
        broken="PATCH /parents/me"
        click("Edit profile")
        click("Save profile")
        item(lost)
        click("Close")
        item("Make it yours")
        absent(lost)
        click("Edit profile")
        item("Save profile")
        absent(lost)
        click("Close")

        broken="DELETE /kids/k1"
        click("Archive")
        click("Review removal")
        click("Archive Mochi for everyone")
        item(lost)
        click("Keep Mochi")
        item("Make it yours")
        absent(lost)
        click("Archive")
        item("Review removal")
        absent(lost)
        assertFalse(archived)
    }

    @Test fun finishedJournalStaysFinishedAfterLiveVisit() {
        launch()
        click("Scrapbook")
        click("Journal")
        item("New story")
        click("Older visits")
        item("Old story")
        absent("Older visits")

        val visit=entry("fresh","Fresh story")
        diary.add(0,visit)
        assertTrue(live!!.send("""{"type":"interaction","payload":{"kid_id":"k1","journal_entry":$visit,"kid":${summary()}}}"""))
        item("Fresh story")
        item("Old story")
        absent("Older visits")
        assertEquals("Only the tap may load an older page",1,journalCalls.count { "before_id" in it })
    }

    @Test fun failedNotesStopLoadingAndCanRetry() {
        launch()
        broken="GET /kids/k1/notes"
        click("Fridge notes, 1 unread")
        item(lost)
        absent("Checking the fridge…")
        broken=""
        click("Check the fridge")
        item("Look at the moon!")
        absent(lost)
    }

    @Test fun hatchAndCelebrate() {
        launch(mochi.copy(stage=Stage.egg))
        click("Warm Egg")
        item("Did warm_egg together")
        click("Help Hatch Now")
        item("First little hello!")
        item("Unlocked · Leaf crown")
        click("A big squeeze")
        item("Feed")
        assertEquals(Stage.baby,app.store.widget!!.stage)
    }

    @Test fun memoriesDiaryAndNotes() {
        launch()
        click("Fridge notes, 1 unread")
        click("Look at the moon!")
        item("Read")
        click("Close")
        assertTrue(noteRead)
        click("Scrapbook")
        item("Our bond")
        click("+ Add memory")
        type("Memory","Tiny dragons")
        click("Promise")
        click("4 hearts")
        click("Save memory")
        item("Tiny dragons")
        click("Pin")
        item("Unpin")
        assertEquals(4,memory!!.getInt("emotional_weight"))
        assertTrue(memory!!.getBoolean("pinned"))
        click("Edit")
        type("Memory","Flying dragons")
        click("Save memory")
        item("Flying dragons")
        click("Delete")
        item("Forget this memory?")
        click("Delete memory")
        item("Tell Mochi about a favorite ritual, a silly name or a promise you made.")
        assertNull(memory)
        click("Growing up")
        item("Bravery")
        item("47")
        click("Fridge notes")
        item("Read")
        click("Journal")
        item("New story")
        click("Older visits")
        item("Old story")
    }

    @Test fun dressUpProfileAndArchive() {
        launch()
        click("Wardrobe")
        type("Name","Maple")
        click("Leaf crown")
        click("Save changes")
        item("Maple")
        assertEquals(Accessory.leaf_crown,app.store.widget!!.equippedAccessory)
        click("Settings")
        click("Edit profile")
        type("Your name","Robin")
        type("What should I call you?","Pops")
        click("Rose")
        click("Moon")
        click("Save profile")
        item("Called “Pops”")
        assertEquals("Robin",app.store.session!!.parent.displayName)
        assertEquals(Badge.moon,app.store.session!!.parent.badge)
        click("Archive")
        click("Review removal")
        item("One last check")
        assertFalse(archived)
        click("Archive Maple for everyone")
        item("Adopt a Kinling")
        assertTrue(archived)
    }

    @Test fun nurseryErrorClearsOnOverlaysAndNotesRecoverOnLiveUpdate() {
        launch()
        // Trigger a Nursery error via failed room switch
        broken="PATCH /kids/k1"
        click("Kitchen")
        item(lost)
        broken=""
        // Opening Notes, Wardrobe, and + Adopt must all clear the stale Nursery error
        click("Fridge notes, 1 unread")
        item("Look at the moon!")
        absent(lost)
        click("Close")
        broken="PATCH /kids/k1"
        click("Kitchen")
        item(lost)
        broken=""
        click("Wardrobe")
        item("Save changes")
        absent(lost)
        click("Close")
        broken="PATCH /kids/k1"
        click("Kitchen")
        item(lost)
        broken=""
        click("+ Adopt")
        item("Bring them home")
        absent(lost)
        click("Back")
        // Initial Notes fetch fails, then a live WS update bumps revision -> error clears on recovery
        broken="GET /kids/k1/notes"
        click("Fridge notes, 1 unread")
        item(lost)
        broken=""
        live!!.send("""{"type":"kid_updated","payload":{"kid_id":"k1","kid":${summary()}}}""")
        item("Look at the moon!")
        absent(lost)
        absent("Check the fridge")
    }
}
