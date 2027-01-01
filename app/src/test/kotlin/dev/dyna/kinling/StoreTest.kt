package dev.dyna.kinling

import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Theme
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
