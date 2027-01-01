package dev.dyna.kinling

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.ParentVibe
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Theme
import dev.dyna.kinling.widget.*
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import org.robolectric.shadow.api.Shadow

/** The app is open, and whatever is picked in it is on the home screen a moment later. Once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi", shadows = [CountingWidgetManager::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class WidgetPublishTest : ActivityHarness() {
    private val launcher get() = Shadow.extract<CountingWidgetManager>(AppWidgetManager.getInstance(app))

    private fun settled(): Int {
        var last = -1
        var calm = 0
        while (calm < 6) {
            advance(60)
            Thread.sleep(12)
            if (launcher.sent == last) calm++ else calm = 0
            last = launcher.sent
        }
        return last
    }

    @Test fun aChoiceIsSentOnceAndOnlyIfItShows() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setResponseCode(503)
        }
        launcher.setAllowedToBindAppWidgets(true)
        assertTrue(AppWidgetManager.getInstance(app).bindAppWidgetIdIfAllowed(7, ComponentName(app, KinlingWidgetProvider::class.java)))
        app.store.signIn(server.url("/").toString(), session)
        app.store.update(mochi, true)
        launchApp()
        item("Mochi")
        var sent = settled()
        assertEquals("The first picture", 1, sent)
        fun after(what: String, pictures: Int, change: () -> Unit) {
            change()
            val now = settled()
            assertEquals(what, pictures, now - sent)
            sent = now
        }
        val store = app.store
        after("A rug in the kid's room", 1) { store.decorate(Room.nursery, RoomDecor.classic(Room.nursery).copy(rug = RugStyle.CHECKER)) }
        after("The same rug", 0) { store.decorate(Room.nursery, store.decor(Room.nursery).copy()) }
        after("A rug where nobody is", 0) { store.decorate(Room.kitchen, RoomDecor.classic(Room.kitchen).copy(rug = RugStyle.CHECKER)) }
        after("A badge the room doesn't wear", 0) { store.feel(ParentVibe.COZY) }
        after("Another style", 1) { store.frame(WidgetStyle.STATUS_CARD) }
        after("Another badge", 1) { store.feel(ParentVibe.NAPPING) }
        after("Another weather", 1) { store.atmosphere(SpaceWeather.SNOWY) }
        after("Another theme", 1) { store.appearance(Theme.COTTAGE) }
        after("All at once", 1) {
            store.appearance(Theme.STORYBOOK)
            store.frame(WidgetStyle.POCKET_WINDOW)
            store.feel(ParentVibe.STUDYING)
            store.decorate(Room.nursery, RoomDecor.classic(Room.nursery))
        }
        after("Nothing", 0) {}
    }
}
