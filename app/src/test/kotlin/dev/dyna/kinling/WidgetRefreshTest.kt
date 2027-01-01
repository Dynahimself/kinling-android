package dev.dyna.kinling

import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Looper
import android.widget.RemoteViews
import androidx.work.*
import androidx.work.testing.*
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.QuietHours
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Theme
import dev.dyna.kinling.widget.*
import kotlinx.coroutines.*
import okhttp3.mockwebserver.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAppWidgetManager

/** Counts pictures sent to the launcher. */
@Implements(AppWidgetManager::class)
class CountingWidgetManager : ShadowAppWidgetManager() {
    var sent=0

    @Implementation
    public override fun updateAppWidget(appWidgetId:Int,views:RemoteViews) {
        sent++
        super.updateAppWidget(appWidgetId,views)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],shadows=[CountingWidgetManager::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetRefreshTest : TidyLooper() {
    private val app get()=RuntimeEnvironment.getApplication() as KinlingApp
    private val server=MockWebServer()
    private val manager get()=AppWidgetManager.getInstance(app)
    private val launcher get()=Shadow.extract<CountingWidgetManager>(manager)

    @Before fun pin() {
        server.start()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        launcher.setAllowedToBindAppWidgets(true)
        assertTrue(manager.bindAppWidgetIdIfAllowed(7,ComponentName(app,KinlingWidgetProvider::class.java)))
    }

    @After fun stop() = server.shutdown()

    private fun until(done:()->Boolean) {
        val end=System.nanoTime()+6_000_000_000L
        while(!done()) {
            shadowOf(Looper.getMainLooper()).idle()
            check(System.nanoTime()<end) { "Timed out after ${launcher.sent} pictures" }
            Thread.sleep(5)
        }
    }

    /** Runs the real worker and returns how many pictures it sent. */
    private fun tick():Int {
        val before=launcher.sent
        val worker=TestListenableWorkerBuilder<WidgetRefreshWorker>(app).build()
        val job=CoroutineScope(Dispatchers.Main).async { worker.doWork() }
        until { job.isCompleted }
        assertEquals(ListenableWorker.Result.success(),runBlocking { job.await() })
        return launcher.sent-before
    }

    private fun signIn() {
        app.store.signIn(server.url("/").toString(),session)
        app.store.update(mochi,true)
    }

    private fun answer(kid:KidSummary,date:String) {
        server.enqueue(MockResponse().setBody(kid.snapshot(date).json().toString()))
    }

    @Test fun signedOutIsDrawnOnce() {
        app.store.signOut()
        assertEquals(1,tick())
        assertEquals(0,tick())
        assertEquals(0,server.requestCount)
        app.store.appearance(Theme.COTTAGE)
        assertEquals(1,tick())
    }

    @Test fun signedInFetchesFirstAndSendsOnlyChanges() {
        signIn()
        val hungry=mochi.copy(widgetThought="Is it pancake time?")
        answer(hungry,"one")
        assertEquals("Only the fetched picture",1,tick())
        assertEquals("Is it pancake time?",app.store.widget!!.thoughtBubble)
        answer(hungry,"two")
        assertEquals("A newer timestamp isn't a new picture",0,tick())
        assertEquals("two",app.store.widget!!.updatedAt)
        answer(hungry.copy(mood=Mood.excited),"three")
        assertEquals(1,tick())
        server.enqueue(MockResponse().setResponseCode(503))
        assertEquals("Offline keeps the last picture",0,tick())
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"code":"invalid_token","detail":"Sign in"}"""))
        assertEquals("Signing out clears the launcher",1,tick())
        assertNull(app.store.session)
        assertEquals(0,tick())
        assertEquals(5,server.requestCount)
    }

    @Test fun oneReplyServesTheWidgetAndTheAlerts() {
        val shade=app.getSystemService(NotificationManager::class.java)
        fun tags()=shade.activeNotifications.map { it.tag }
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        signIn()
        app.store.rest(QuietHours.OFF)
        answer(mochi,"one")
        tick()
        answer(mochi.copy(careAlerts=listOf(dustBath)),"two")
        assertEquals("Alerts and coins aren't in the picture",0,tick())
        assertEquals(listOf("k1/Bath"),tags())
        server.enqueue(MockResponse().setResponseCode(503))
        tick()
        assertEquals("Offline proves nothing",listOf("k1/Bath"),tags())
        answer(mochi,"three")
        tick()
        assertTrue("A co-parent did it",tags().isEmpty())
        answer(mochi.copy(careAlerts=listOf(hungry)),"four")
        tick()
        assertEquals(1,tags().size)
        assertEquals("One call per check",5,server.requestCount)
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"code":"invalid_token","detail":"Sign in"}"""))
        tick()
        assertTrue("A signed-out phone keeps nothing",tags().isEmpty())
    }

    @Test fun anotherWeatherIsAnotherPicture() {
        signIn()
        answer(mochi,"one")
        assertEquals(1,tick())
        for(weather in listOf(SpaceWeather.RAINY,SpaceWeather.PETALS,SpaceWeather.SNOWY,SpaceWeather.BREEZY)) {
            app.store.atmosphere(weather)
            answer(mochi,weather.name)
            assertEquals("$weather",1,tick())
            answer(mochi,"${weather.name} again")
            assertEquals("$weather twice",0,tick())
        }
        val snapshot=mochi.copy(room=Room.backyard).snapshot("now")
        val pictures=SpaceWeather.entries.map { weather ->
            val image=WidgetRenderer.render(app,snapshot,Theme.STORYBOOK,510,250,Daylight.Morning,weather)
            IntArray(image.width*image.height).also { image.getPixels(it,0,image.width,0,0,image.width,image.height) }.contentHashCode()
        }
        assertEquals(4,pictures.toSet().size)
    }

    @Test fun launcherRequestsAlwaysDraw() {
        app.store.signOut()
        assertEquals(1,tick())
        val provider=KinlingWidgetProvider()
        provider.onUpdate(app,manager,intArrayOf(7))
        until { launcher.sent==2 }
        provider.onAppWidgetOptionsChanged(app,manager,7,android.os.Bundle())
        until { launcher.sent==3 }
        assertEquals(0,tick())
    }

    @Test fun periodicWorkWaitsForANetwork() {
        val provider=KinlingWidgetProvider()
        val work=WorkManager.getInstance(app)
        fun background()=work.getWorkInfosForUniqueWork("kinling-background").get().single()
        provider.onEnabled(app)
        assertEquals(NetworkType.CONNECTED,background().constraints.requiredNetworkType)
        assertEquals(WorkInfo.State.ENQUEUED,background().state)
        provider.onDisabled(app)
        assertEquals(WorkInfo.State.CANCELLED,background().state)
        signIn()
        provider.onEnabled(app)
        provider.onDisabled(app)
        assertTrue("Alerts still need it",work.getWorkInfosForUniqueWork("kinling-background").get().any { it.state==WorkInfo.State.ENQUEUED })
        app.store.alert(false)
        provider.onDisabled(app)
        assertTrue(work.getWorkInfosForUniqueWork("kinling-background").get().all { it.state==WorkInfo.State.CANCELLED })
    }
}
