package dev.dyna.kinling

import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.nursery.Round
import dev.dyna.kinling.widget.Widgets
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
class PlayTest {
    private val app get()=RuntimeEnvironment.getApplication() as KinlingApp

    @Test fun peekTimingSixRounds() {
        val round=Round(Game.peek_a_boo)
        round.begin()
        repeat(6) {
            assertNull(round.tap())
            round.tick(round.peekDelay+.1f)
            assertEquals(Cue.Giggle,round.tap())
            assertNull(round.tap())
            round.tick(.8f)
        }
        assertEquals(6,round.result().score)
        assertTrue(round.result().detail.contains("six"))
    }

    @Test fun towerMustBalanceAndCanTopple() {
        val r=Round(Game.block_tower)
        r.begin()
        r.tap()
        assertEquals(Cue.Drop,r.tick(.4f))
        r.tick(.55f)
        r.tap()
        assertEquals(Cue.Giggle,r.tick(.4f))
        r.tick(.9f)
        assertEquals(1,r.result().score)
        assertTrue(r.result().detail.contains("topple"))
    }

    @Test fun starHitAndCooldown() {
        val r=Round(Game.star_catch)
        r.begin()
        assertNull(r.tap(2f,2f))
        repeat(6) {
            assertEquals(Cue.Chime,r.tap(r.starX(it),r.starY(it)))
            assertNull(r.tap(r.starX(it),r.starY(it)))
        }
        r.tick(14.9f)
        assertFalse(r.finished)
        r.tick(.1f)
        assertEquals(6,r.result().score)
        assertNull(r.tap(r.starX(0),r.starY(0)))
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
                    Game.peek_a_boo -> repeat(6) { round.tick(round.peekDelay+.2f); round.tap(); round.tick(1f) }
                    Game.block_tower -> { round.tick(1f); round.tap(); round.tick(.4f); round.tick(1f) }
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
        assertEquals(40,catalog.groups.values.sumOf { it.size })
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
