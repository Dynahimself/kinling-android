package dev.dyna.kinling

import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Theme
import dev.dyna.kinling.widget.WidgetStyle
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreTest : TidyLooper() {
    @Test
    fun sessionAndOfflineSnapshotAreClearedTogether() {
        fun store() = KinlingStore(RuntimeEnvironment.getApplication())
        store().apply {
            signIn("example.org:8420", sessionFixture())
            appearance(Theme.COTTAGE)
            animate(Motion.STILL)
            atmosphere(SpaceWeather.PETALS)
            audio(false)
            update(mochi, true)
        }
        with(store()) {
            assertEquals("http://example.org:8420", server)
            assertEquals(sessionFixture(), session)
            assertEquals(Theme.COTTAGE, theme)
            assertEquals(Motion.STILL, motion)
            assertEquals(SpaceWeather.PETALS, weather)
            assertFalse(sound)
            assertEquals(mochi, nursery?.kids?.single())
            assertEquals(mochi.id, widget?.kidId)
            signOut()
        }
        with(store()) {
            assertNull(session)
            assertNull(widget)
            assertNull(nursery)
            assertEquals("The weather stays, like the theme does", SpaceWeather.PETALS, weather)
            assertEquals(Theme.COTTAGE, theme)
        }
    }

    /** How the rooms are done up belongs to the phone on the wall, like the theme, and one room is none of another's business. */
    @Test
    fun roomsWidgetAndBadgeOutliveTheAppAndTheSession() {
        val app = RuntimeEnvironment.getApplication()
        fun store() = KinlingStore(app)
        val prefs = app.getSharedPreferences("kinling", android.content.Context.MODE_PRIVATE)
        val done = RoomDecor(RugStyle.PATCHWORK, LampStyle.STAR_GARLAND, RoomToy.BEANBAG)
        with(store()) {
            for (room in Room.entries) assertEquals("As it always was", RoomDecor.classic(room), decor(room))
            assertEquals(WidgetStyle.LIVING_ROOM, widgetStyle)
            assertEquals(ParentVibe.NONE, vibe)
            signIn("nursery.example", sessionFixture())
            decorate(Room.kitchen, done)
            frame(WidgetStyle.POCKET_WINDOW)
            feel(ParentVibe.MISSING_YOU)
        }
        with(store()) {
            assertEquals(done, decor(Room.kitchen))
            for (room in Room.entries - Room.kitchen) assertEquals(RoomDecor.classic(room), decor(room))
            signOut()
        }
        with(store()) {
            assertNull(session)
            assertEquals(done, decor(Room.kitchen))
            assertEquals(WidgetStyle.POCKET_WINDOW, widgetStyle)
            assertEquals(ParentVibe.MISSING_YOU, vibe)
            decorate(Room.kitchen, RoomDecor.classic(Room.kitchen))
        }
        assertEquals(RoomDecor.classic(Room.kitchen), store().decor(Room.kitchen))
        // Every choice in every room comes back as what it was.
        for (room in Room.entries) for (rug in RugStyle.entries) for (lamp in LampStyle.entries) for (toy in RoomToy.entries)
            RoomDecor(rug, lamp, toy).let { assertEquals(it, RoomDecor.read(room, it.code)) }
        // And what another version wrote only costs what this one doesn't know.
        assertEquals(RoomDecor.classic(Room.bath).copy(rug = RugStyle.CHECKER), RoomDecor.read(Room.bath, "CHECKER LAVA_LAMP"))
        assertEquals(RoomDecor.classic(Room.bath).copy(toy = RoomToy.ART_EASEL), RoomDecor.read(Room.bath, "? ? ART_EASEL and more"))
        assertEquals(RoomDecor.classic(Room.bath), RoomDecor.read(Room.bath, ""))
        prefs.edit().putString("widget_style", "HOLOGRAM").putString("vibe", "").commit()
        assertEquals(WidgetStyle.LIVING_ROOM to ParentVibe.NONE, store().run { widgetStyle to vibe })
    }

    @Test
    fun alertAndTouchChoicesOutliveTheApp() {
        fun store() = KinlingStore(RuntimeEnvironment.getApplication())
        with(store()) {
            assertTrue(alerts && haptics)
            assertEquals(QuietHours.TEN_TO_EIGHT, quietHours)
            assertTrue(muted.isEmpty())
            alert(false)
            touch(false)
            rest(QuietHours.OFF)
            mute(AlertTopic.SLEEP, true)
            mute(AlertTopic.NOTES, true)
            mute(AlertTopic.SLEEP, false)
        }
        with(store()) {
            assertFalse(alerts || haptics)
            assertEquals(QuietHours.OFF, quietHours)
            assertEquals(setOf(AlertTopic.NOTES), muted)
        }
    }

    /** Two equal rounds are still two rounds, and each can be claimed by one sender only. */
    @Test
    fun owedRoundsAreClaimedOneByOne() {
        fun store() = KinlingStore(RuntimeEnvironment.getApplication())
        val run = EarnRequest("star_catch", "minigame", 7, 15, "k1")
        val other = run.copy(score = 2)
        with(store()) {
            signIn("nursery.example", sessionFixture())
            owe(run)
            bank(run)
            bank(run)
            bank(other)
            assertNull(untold)
        }
        assertEquals(listOf(run, run, other), store().owed)
        assertNull(store().untold)
        with(store()) {
            assertTrue(claim(run))
            assertEquals("On disk before it's sent", listOf(run, other), store().owed)
            assertTrue(claim(run))
            assertFalse(claim(run))
            assertEquals(listOf(other), store().owed)
            signOut()
        }
        assertTrue("Somebody else's nursery owes nothing", store().owed.isEmpty())
    }

    /** [KinlingStore.claim] runs on OkHttp's thread, while the main one looks at the list without the lock. */
    @Test
    fun everyThreadSeesWhatIsOwed() {
        val field = KinlingStore::class.java.getDeclaredField("owed")
        assertTrue(java.lang.reflect.Modifier.isVolatile(field.modifiers))
    }

    private fun sessionFixture() = session
}
