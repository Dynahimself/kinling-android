package dev.dyna.kinling

import android.Manifest
import android.app.NotificationManager
import androidx.work.*
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*

/** Alerts through the real activity: its settings, its live socket while it's away, and the way back in. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CareAlertsTest : ActivityHarness() {
    @Volatile private var kids = listOf(mochi, mochi.copy(id = "k2", name = "Fig", unreadNotesCount = 0))
    private val live = CopyOnWriteArrayList<WebSocket>()
    private val closed = CopyOnWriteArrayList<WebSocket>()
    private val calls = CopyOnWriteArrayList<String>()
    private val manager get() = app.getSystemService(NotificationManager::class.java)
    private fun shade() = manager.activeNotifications.map { it.tag }.toSet()

    private fun wire(kid: KidSummary) = Nursery(listOf(kid), session.householdName).json().getJSONArray("kids").getJSONObject(0)

    private fun launch() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        app.store.signIn(server.url("/").toString(), session)
        app.store.rest(QuietHours.OFF)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path!!.removePrefix("/api/v1").substringBefore('?')
                calls += path
                val kid = kids.find { path == "/kids/${it.id}" }
                return when {
                    path == "/ws" -> MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) { live += webSocket }
                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { closed += webSocket }
                    })
                    path == "/kids" -> MockResponse().setBody(Nursery(kids, session.householdName, 120).json().toString())
                    path == "/parents" -> MockResponse().setBody("""{"parents":[]}""")
                    kid != null -> MockResponse().setBody(wire(kid).apply {
                        put("personality", JSONObject("""{"warmth":64,"curiosity":58,"playfulness":61,"bravery":47,"gentleness":72,"expressiveness":59}"""))
                        for (key in listOf("favorites", "unread_notes", "co_parents", "recent_journal")) put(key, JSONArray())
                    }.toString())
                    else -> MockResponse().setResponseCode(503)
                }
            }
        }
        launchApp()
        focus()
        item("Fridge notes, 1 unread")
        waitFor("No live connection") { live.isNotEmpty() }
    }

    private fun hear(kid: KidSummary) {
        kids = kids.map { if (it.id == kid.id) kid else it }
        assertTrue(live.last().send("""{"type":"kid_updated","payload":{"kid_id":"${kid.id}","kid":${wire(kid)}}}"""))
    }

    private fun waitFor(what: String, ready: () -> Boolean) {
        val until = System.nanoTime() + 6_000_000_000L
        while (!ready()) {
            check(System.nanoTime() < until) { "$what. In the shade: ${shade()}, alerts: ${app.store.nursery?.kids?.map { it.careAlerts }}, calls: $calls, closed: ${closed.size}" }
            advance(20)
            Thread.sleep(5)
        }
    }

    @Test
    fun theSocketKeepsListeningForAWhileAfterLeaving() {
        launch()
        val muddy = kids[1].copy(careAlerts = listOf(dustBath.copy(title = "Fig needs a bubble bath!")))
        hear(muddy)
        waitFor("Never arrived") { app.store.nursery!!.kids[1].careAlerts.isNotEmpty() }
        assertTrue("The nursery is open", shade().isEmpty())
        hear(muddy.copy(careAlerts = emptyList()))
        waitFor("Never settled") { app.store.nursery!!.kids[1].careAlerts.isEmpty() }

        leave()
        calls.clear()
        val hungry = kids[0].copy(careAlerts = listOf(hungry))
        hear(hungry)
        waitFor("No knock from the background") { shade() == setOf("k1/Tummy") }
        hear(hungry.copy(careAlerts = emptyList()))
        waitFor("The co-parent's help went unnoticed") { shade().isEmpty() }
        live.last().send("""{"type":"fridge_note","payload":{"kid_id":"k2","target_parent_id":"p1","note":{"id":"n","kid_id":"k2","from_parent_name":"Sam","target_parent_id":"p1","message":"hi","is_read":false,"created_at":"now"}}}""")
        kids = listOf(kids[0], kids[1].copy(unreadNotesCount = 1))
        waitFor("No word about the note") { shade() == setOf("k2/Note") }
        waitFor("The family was never refreshed") { "/kids" in calls }
        assertFalse("Nobody is there to look at the open page", calls.any { it.startsWith("/kids/") })

        advance(9 * 60_000L)
        assertTrue(closed.isEmpty())
        advance(2 * 60_000L)
        waitFor("A phone in a pocket stops listening") { closed.size == 1 }
        comeBack()
        waitFor("Nobody listens after coming back") { live.size == 2 }
    }

    @Test
    fun tappingAnAlertOpensThatKid() {
        launch()
        assertEquals("k1", app.store.widget!!.kidId)
        leave()
        hear(kids[1].copy(careAlerts = listOf(bedtime.copy(title = "It's bedtime for Fig"))))
        waitFor("No knock") { shade() == setOf("k2/Sleep") }
        comeBack(shadowOf(manager.activeNotifications.single().notification.contentIntent).savedIntent)
        waitFor("Still on the other kid") { app.store.widget!!.kidId == "k2" }
        item("Fridge notes, 0 unread")
    }

    @Test
    fun everyChoiceIsOneTap() {
        launch()
        click("Settings")
        item("Care alerts")
        click("11 PM – 7 AM")
        assertEquals(QuietHours.ELEVEN_TO_SEVEN, app.store.quietHours)
        click("Bath")
        assertEquals(setOf(AlertTopic.BATH), app.store.muted)
        click("Bath")
        assertTrue(app.store.muted.isEmpty())
        click("Test alert")
        item("Knock, knock. Have a peek at your notifications.")
        assertEquals(setOf("test"), shade())
        val work = WorkManager.getInstance(app)
        fun background() = work.getWorkInfosForUniqueWork("kinling-background").get().single().state
        assertEquals("Checks run without any widget", WorkInfo.State.ENQUEUED, background())
        app.store.alert(false)
        item("Nobody will knock. Everything still waits for you in the nursery.")
        absent("Quiet hours")
        waitFor("Still checking for nobody") { background() == WorkInfo.State.CANCELLED }
        app.store.alert(true)
        waitFor("Checks never came back") { work.getWorkInfosForUniqueWork("kinling-background").get().any { it.state == WorkInfo.State.ENQUEUED } }
    }

    @Test
    fun askingForPermission() {
        launch()
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(manager).setNotificationsEnabled(false)
        click("Settings")
        item("Allow notifications")
        assertFalse(enabled("Test alert"))
        // Allowed in the system's own settings instead.
        leave()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(manager).setNotificationsEnabled(true)
        comeBack()
        waitFor("Still asking") { count("Allow notifications") == 0 }
        assertTrue(enabled("Test alert"))
    }
}
