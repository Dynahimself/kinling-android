package dev.dyna.kinling

import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.nursery.*
import dev.dyna.kinling.widget.Widgets
import kotlin.math.*
import kotlinx.coroutines.*
import okhttp3.mockwebserver.*
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class PlayTest : TidyLooper() {
    private val app get()=RuntimeEnvironment.getApplication() as KinlingApp

    private fun Round.play(seconds:Float,fps:Int=60):List<Cue> {
        val heard=mutableListOf<Cue>()
        repeat((seconds*fps).toInt()) { tick(1f/fps)?.let(heard::add) }
        return heard
    }
    private fun Round.spy()=tap(hideX(spot),180f)

    @Test fun quickPeeksClimbAndSlowOnesStillCount() {
        val round=Round(Game.peek_a_boo)
        round.begin()
        val heard=(1..6).map {
            assertNull(round.spy())
            round.tick(round.peekDelay+.1f)
            val sound=round.spy()
            assertNull("One catch per peek",round.spy())
            round.tick(.8f)
            sound
        }
        assertEquals(listOf(Cue.Giggle,Cue.Combo2,Cue.Combo3,Cue.Combo4,Cue.Combo5,Cue.Combo6),heard)
        assertEquals(6,round.caught)
        assertEquals("1 + 2 + 3 + 3 + 3 + 3",15,round.result().score)
        assertTrue(round.result().detail.contains("six rounds") && round.result().detail.contains("streak: 6"))

        val slow=Round(Game.peek_a_boo)
        slow.begin()
        repeat(6) {
            slow.tick(slow.peekDelay+1.1f)
            assertEquals(Cue.Giggle,slow.spy())
            slow.tick(.8f)
        }
        assertEquals(6,slow.result().score)
    }

    @Test fun peeksMoveAroundAndTheWrongCurtainBreaksAStreak() {
        val places=mutableSetOf<Int>()
        for(seed in 1..9) {
            val round=Round(Game.peek_a_boo,seed=seed)
            round.begin()
            var before=-1
            repeat(6) {
                assertNotEquals(before,round.spot)
                before=round.spot
                places+=round.spot
                round.tick(round.peekDelay+.1f)
                if(it==2) {
                    assertEquals(Cue.Rustle,round.tap(round.hideX((round.spot+1)%3)+if(round.spot==0) 40f else 0f,180f))
                    assertEquals(0,round.streak)
                }
                round.spy()
                round.tick(.8f)
            }
            assertEquals(6,round.caught)
        }
        assertEquals(setOf(0,1,2),places)
        // A missed peek moves on by itself.
        val shy=Round(Game.peek_a_boo)
        shy.begin()
        shy.play(20f)
        assertTrue(shy.finished)
        assertEquals("Found you 0 times in six rounds of peek-a-boo!",shy.result().detail)
    }

    private fun Round.dropNear(offset:Float) {
        var guard=0
        while(abs(blockX-landing-offset)>2.5f) { tick(1/240f); check(guard++<9000) }
        assertNull(tap(0f,0f))
    }

    @Test fun perfectDropsSnapAndTheTowerTopples() {
        val r=Round(Game.block_tower)
        r.begin()
        r.tap(0f,0f)
        assertEquals(listOf(Cue.Perfect),r.play(.4f))
        assertEquals(Yard.CENTER,r.blocks[0],.01f)
        assertEquals(2,r.score)
        r.play(.6f)
        r.dropNear(3f)
        assertEquals(listOf(Cue.Combo2),r.play(.4f))
        assertEquals("Snaps onto the block below",r.blocks[0],r.blocks[1],3f)
        assertEquals(5,r.score)
        r.play(.6f)
        r.dropNear(30f)
        assertEquals(listOf(Cue.Clack),r.play(.4f))
        assertEquals(6,r.score)
        assertEquals(0,r.streak)
        r.play(.6f)
        r.dropNear(-70f)
        assertEquals(listOf(Cue.Tumble),r.play(.4f))
        assertTrue(r.toppled)
        assertEquals(listOf(Cue.Fanfare),r.play(1.5f))
        assertEquals(6,r.result().score)
        assertEquals("Stacked 3 blocks before a giggly topple! 2 perfect drops in a row.",r.result().detail)
        r.play(1f)
        for(i in 0..3) assertTrue("Block $i left the board",r.tumbleX[i] in Yard.LEFT..Yard.RIGHT && r.tumbleY[i] in 200f..285f)
    }

    @Test fun nineBlocksReachTheSky() {
        val r=Round(Game.block_tower)
        r.begin()
        repeat(9) { r.dropNear(0f); r.play(if(it==8) .5f else .9f) }
        assertTrue(r.finished)
        assertFalse(r.toppled)
        assertEquals("2 + 8 × 3 + 5",31,r.score)
        assertTrue(r.result().detail.contains("all the way to the top"))
    }

    /** Left, right, top and bottom of a drawn block, outline included, turned and stretched about its foot or its middle. */
    private fun bounds(x:Float,y:Float,angle:Float,sx:Float=1f,sy:Float=1f,foot:Boolean=false): FloatArray {
        val a=Math.toRadians(angle.toDouble())
        val half=(44f+1.45f)*Yard.WOOD
        val tall=(13f+1.45f)*Yard.WOOD
        val pivot=if(foot) 13f*Yard.WOOD else 0f
        val xs=mutableListOf<Double>()
        val ys=mutableListOf<Double>()
        for(cx in listOf(-half,half)) for(cy in listOf(-tall,tall)) {
            val px=cx*sx
            val py=(cy-pivot)*sy
            xs+=x+px*cos(a)-py*sin(a)
            ys+=y+pivot+px*sin(a)+py*cos(a)
        }
        return floatArrayOf(xs.min().toFloat(),xs.max().toFloat(),ys.min().toFloat(),ys.max().toFloat())
    }

    /**
     * Every block of towers built as crookedly as the rules allow, from the first swing to the last tumble,
     * stays between the kid's box and the chart's flag. The next one hangs below the cloud all along.
     */
    @Test fun blocksNeverTouchTheKidTheChartOrTheCloud() {
        val kid=Yard.KID_X+Yard.KID
        val flag=Yard.CHART-Yard.FLAG-1.1f
        assertTrue("The cloud's puffs reach 17 above its middle",Yard.CLOUD-17f>=4f)
        var least=Float.MAX_VALUE
        var most=0f
        var low=0f
        var tallest=0
        var tumbles=0
        fun Round.check() {
            fun lane(what:String,b:FloatArray) {
                least=min(least,b[0])
                most=max(most,b[1])
                assertTrue("$what reaches the kid at ${b[0]}",b[0]>kid)
                assertTrue("$what reaches the chart at ${b[1]}",b[1]<flag)
            }
            if(toppled) {
                for(i in 0..caught) lane("Tumbling $i",bounds(tumbleX[i],tumbleY[i],tumbleAngle[i]))
                return
            }
            val bounce=if(still) 0f else squash.value.coerceIn(-1f,1f)
            for(i in 0 until caught) {
                val near=max(0f,1f-(caught-1-i)*.3f)
                lane("Block $i of $caught",bounds(blockAt(i),blockY(i),bend(i)*.5f,1f+bounce*.2f*near,1f-bounce*.34f*near,true))
            }
            if(finished) return
            val air=bounds(blockX,airY,tilt,grown,grown)
            lane("Swinging",air)
            assertTrue("No rope left between the cloud and ${air[2]} at $arrival",air[2]>Yard.CLOUD_END+if(arrival==1f) 6f else 2f)
            assertTrue("The cloud leaves the lane",cloudX-31f>kid && cloudX+31f<flag)
            if(!falling && caught>0) {
                low=max(low,air[3])
                assertTrue("Brushes the stack while it swings",air[3]<blockY(caught-1)-Yard.TALL-5f)
            }
        }
        for(motion in listOf(Motion.LIVELY,Motion.STILL)) for(style in 0..5) for(seed in 1..12) {
            val random=kotlin.random.Random(seed*31+style)
            val r=Round(Game.block_tower,motion,seed)
            r.begin()
            fun run(seconds:Float) = repeat((seconds*120).toInt()) { r.tick(1/120f); r.check() }
            run(random.nextFloat()*3)
            while(!r.toppled && !r.finished) {
                val limit=if(r.caught==0) 49f else 44f
                val wish=when(style) {
                    0 -> limit
                    1 -> -limit
                    2 -> if(r.caught%2==0) limit else -limit
                    3 -> if(r.caught<2) -limit else limit
                    4 -> (random.nextFloat()*2-1)*limit
                    // Outside the rules, so this one falls.
                    else -> if(r.caught<seed%9) (random.nextFloat()*2-1)*limit else if(seed%2==0) 62f else -62f
                }
                // The nearest the swing gets to it, at least once around.
                val goal=(r.landing+wish).coerceIn(Yard.CENTER-Yard.SWING+.5f,Yard.CENTER+Yard.SWING-.5f)
                var guard=0
                while(abs(r.blockX-goal)>1.5f) { r.tick(1/120f); r.check(); check(guard++<4000) }
                r.tap(0f,0f)
                run(.36f+random.nextFloat()*.5f)
            }
            tallest=max(tallest,r.caught)
            if(r.toppled) tumbles++
            run(2.5f)
        }
        println("Block Tower lane: $least..$most between $kid and $flag, hanging down to $low")
        assertEquals("Whole crooked towers were built",9,tallest)
        assertTrue("And some fell",tumbles>12)
    }

    /** The swing has to stay smooth when the pace picks up, or a well timed tap lands somewhere else. */
    @Test fun pendulumNeverJumps() {
        val r=Round(Game.block_tower)
        r.begin()
        repeat(8) {
            r.dropNear(0f)
            r.play(.4f)
            var before=r.blockX
            repeat(90) {
                r.tick(1/60f)
                assertTrue("Jumped from $before to ${r.blockX}",abs(r.blockX-before)<6f)
                before=r.blockX
            }
        }
    }

    @Test fun starStreaksMultiplyAndSpentStarsRest() {
        val r=Round(Game.star_catch)
        r.begin()
        assertNull(r.tap(2f,318f))
        val heard=(0..5).map { i -> r.tap(r.starX(i),r.starY(i)).also { assertNull(r.tap(r.starX(i),r.starY(i))) } }
        assertEquals(listOf(Cue.Star,Cue.Combo1,Cue.Combo2,Cue.Star,Cue.Combo4,Cue.Combo5),heard)
        assertEquals("Three singles, then three doubles",9,r.score)
        r.play(1.6f)
        assertEquals("A streak cools down",0,r.streak)
        assertEquals(Cue.Star,r.tap(r.starX(0),r.starY(0)))
        assertEquals(10,r.score)
    }

    @Test fun roseCometIsWorthThree() {
        for(seed in 1..12) {
            val r=Round(Game.star_catch,seed=seed)
            r.begin()
            var seen=0
            while(r.playing) {
                r.tick(1/60f)
                val c=r.comet
                if(c>=0 && r.cometX(c) in 60f..280f && r.streak==0) {
                    val before=r.score
                    assertEquals(Cue.Comet,r.tap(r.cometX(c),r.cometY(c)))
                    assertEquals(3,r.score-before)
                    assertTrue("Falls below the sky",r.cometY(c)<220f)
                    seen++
                }
            }
            assertEquals("Two a night",2,seen)
            assertEquals(15,r.elapsed)
            assertNull(r.tap(r.starX(0),r.starY(0)))
        }
    }

    @Test fun keyboardSteersAndCatches() {
        val r=Round(Game.star_catch)
        r.begin()
        assertFalse(r.wand)
        var guard=0
        while(r.act()==null) {
            val x=r.starX(1)-r.wandX
            val y=r.starY(1)-r.wandY
            r.steer(if(abs(x)>15) sign(x) else 0f,if(abs(y)>15) sign(y) else 0f)
            check(guard++<20)
        }
        assertTrue(r.wand)
        assertEquals(1,r.caught)
    }

    @Test fun sparklesArePooledAndRespectMotion() {
        fun alive(j:Juice)=(0 until Juice.BITS).count { j.life(it)>0 }
        val lively=Juice(Motion.LIVELY)
        repeat(40) { lively.burst(Bit.Sparkle,170f,160f,14) }
        assertEquals("Wraps instead of growing",Juice.BITS,alive(lively))
        lively.confetti()
        lively.say("+1",0f,0f)
        assertTrue(lively.busy)
        repeat(240) { lively.step(1/60f) }
        assertEquals(0,alive(lively))
        assertFalse("Nothing left to draw, nothing left to run",lively.busy)
        val calm=Juice(Motion.CALM)
        calm.burst(Bit.Sparkle,170f,160f,12)
        assertEquals(4,alive(calm))
        calm.knock(50f)
        assertTrue(calm.bump.resting)
        val still=Juice(Motion.STILL)
        still.burst(Bit.Sparkle,170f,160f,12)
        still.confetti()
        still.flash()
        assertEquals(0,alive(still))
        assertEquals(0f,still.flash,0f)
    }

    /** A hitch of any size leaves springs and tumbling blocks somewhere sensible. */
    @Test fun springsSurviveALongHitch() {
        val spring=Bounce(520f,21f)
        spring.target=1f
        spring.speed=300f
        spring.step(9f)
        assertEquals(1f,spring.value,.01f)
        val r=Round(Game.block_tower)
        r.begin()
        r.tap(0f,0f)
        r.tick(.4f)
        r.dropNear(57f)
        r.tick(.4f)
        repeat(9) { r.tick(.1f) }
        for(i in 0..1) assertTrue(r.tumbleX[i].isFinite() && r.tumbleY[i] in 0f..290f)
    }

    @Test fun allGameResultsReachTheServer()=runBlocking {
        val server=MockWebServer()
        server.start()
        try {
            val client=KinlingApiClient(server.url("/").toString(),"test_only")
            assertEquals(75000,client.careHttp.readTimeoutMillis)
            assertFalse(client.careHttp.retryOnConnectionFailure)
            for(game in listOf(Game.star_catch,Game.peek_a_boo,Game.block_tower)) {
                val round=Round(game)
                round.begin()
                when(game) {
                    Game.peek_a_boo -> repeat(6) { round.tick(round.peekDelay+.2f); round.spy(); round.tick(1f) }
                    Game.block_tower -> { round.tick(1f); round.act(); round.tick(.4f); round.tick(1.5f) }
                    else -> { round.tap(round.starX(1),round.starY(1)); round.tick(15f) }
                }
                server.enqueue(MockResponse().setResponseCode(409).setBody("""{"code":"still_an_egg","detail":"Wait!"}"""))
                val response=runCatching { client.interact("k1",round.result().interaction()) }
                assertEquals("still_an_egg",(response.exceptionOrNull() as ApiError).code)
                val request=server.takeRequest()
                val sent=JSONObject(request.body.readUtf8())
                assertEquals("/api/v1/kids/k1/interact",request.path)
                assertEquals("minigame",sent.getString("action_type"))
                assertEquals(game.name,sent.getString("option_id"))
                assertEquals(round.result().json().toString(),sent.getJSONObject("minigame_result").toString())
            }
        } finally { server.shutdown() }
    }

    @Test fun fallbackCatalogAndRemoteOverride() {
        val catalog=Catalog.bundled(app)
        assertEquals(57,catalog.groups.values.sumOf { it.size })
        assertEquals(Action.story,catalog.option("bedtime_story")?.action)
        assertEquals(Room.kitchen,catalog.option("berry_yogurt_bowl")?.room)
        assertEquals(Action.play,catalog.option("music_jam")?.interaction()?.action)
        assertEquals(10,catalog.hints.size)
        val remote=JSONObject(app.assets.open("catalog.json").bufferedReader().use { it.readText() })
        remote.getJSONArray("foods").getJSONObject(0).put("label","Cloudcakes")
        remote.remove("egg_care")
        val merged=Catalog.decode(remote,catalog)
        assertEquals("Cloudcakes",merged.option("honey_pancakes")?.label)
        assertEquals(catalog["egg_care"],merged["egg_care"])
    }

    @Test fun widgetFollowsSelectionAndRecoversFromRemovedKid()=runBlocking {
        val store=app.store
        val server=MockWebServer()
        server.start()
        try {
            store.signIn(server.url("/").toString(),session)
            store.update(mochi,true)
            val child=mochi.copy(id="k2",name="Hazel")
            server.enqueue(MockResponse().setResponseCode(404).setBody("""{"code":"kid_not_found","detail":"Archived"}"""))
            server.enqueue(MockResponse().setBody(child.snapshot("today").json().toString()))
            server.enqueue(MockResponse().setBody(Nursery(listOf(child),"Our Nursery").json().toString()))
            assertTrue(Widgets.refresh(app,store))
            val request=server.takeRequest()
            assertEquals("Bearer test_only",request.getHeader("Authorization"))
            assertEquals("/api/v1/widget?kid_id=k1",request.path)
            assertEquals("/api/v1/widget",server.takeRequest().path)
            assertEquals("/api/v1/kids",server.takeRequest().path)
            assertEquals("k2",KinlingStore(app).widget!!.kidId)
            server.enqueue(MockResponse().setResponseCode(401).setBody("""{"code":"invalid_token","detail":"Sign in"}"""))
            assertFalse(Widgets.refresh(app,store))
            assertNull(store.widget)
            assertNull(store.session)
        } finally { server.shutdown() }
    }

    @Test fun widgetOfflineAndUnauthenticated()=runBlocking {
        val store=app.store
        store.signOut()
        assertFalse(Widgets.refresh(app,store))
        store.signIn("http://127.0.0.1:1",session)
        store.update(mochi,true)
        val before=store.widget
        assertFalse(Widgets.refresh(app,store))
        assertEquals(before,store.widget)
        store.signOut()
        assertNull(store.widget)
    }

    @Test fun noteForOtherParentIgnoredAndRemovalKeepsSelectedValid() {
        val store=app.store
        store.signIn("http://127.0.0.1:1",session)
        store.update(mochi.copy(unreadNotesCount=0),true)
        store.update(mochi.copy(id="k2"))
        val scope=CoroutineScope(Dispatchers.Main)
        val home=Family(store,session,scope,Catalog.bundled(app)) {}
        val note=FridgeNote("n","k1","Alex","p2","only for p2",null,false,"now")
        home.event(Event.Note("k1","p2",note))
        assertEquals(0,store.widget!!.unreadNotesCount)
        assertEquals(0,home.revision)
        home.remove("k1")
        assertEquals("k2",home.selected?.id)
        home.remove("k2")
        assertNull(store.widget)
        scope.cancel()
    }
}
