package dev.dyna.kinling

import dev.dyna.kinling.art.Motion
import dev.dyna.kinling.data.KinlingStore
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Theme
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreTest {
    @Test
    fun sessionAndOfflineSnapshotAreClearedTogether() {
        fun store() = KinlingStore(RuntimeEnvironment.getApplication())
        store().apply {
            signIn("example.org:8420", sessionFixture())
            appearance(Theme.COTTAGE)
            animate(Motion.STILL)
            audio(false)
            update(mochi, true)
        }
        with(store()) {
            assertEquals("http://example.org:8420", server)
            assertEquals(sessionFixture(), session)
            assertEquals(Theme.COTTAGE, theme)
            assertEquals(Motion.STILL, motion)
            assertFalse(sound)
            assertEquals(mochi, nursery?.kids?.single())
            assertEquals(mochi.id, widget?.kidId)
            signOut()
        }
        with(store()) {
            assertNull(session)
            assertNull(widget)
            assertNull(nursery)
            assertEquals(Theme.COTTAGE, theme)
        }
    }

    private fun sessionFixture() = session
}
