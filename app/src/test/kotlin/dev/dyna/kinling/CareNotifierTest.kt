package dev.dyna.kinling

import android.Manifest
import android.app.*
import android.graphics.*
import android.view.View
import android.widget.FrameLayout
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.notify.CareNotifier
import dev.dyna.kinling.ui.theme.Theme
import java.time.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*

internal val dustBath = CareAlert("bath", "soon", "Mochi needs a velvet dust bath!", "Where did the poof go? Pour a bowl of dust and stand back.")
internal val hungry = CareAlert("hunger", "soon", "Mochi is really hungry", "Timothy hay biscuits would be a dream, and warm toast is always free.")
internal val bedtime = CareAlert("sleep", "gentle", "It's bedtime for Mochi", "Three yawns in a row, and one of them had a squeak in it.")
private val lonely = CareAlert("comfort", "soon", "Mochi really wants a cuddle", "Nothing is wrong. It's just a very good moment for a hug.")
private val hatching = CareAlert("hatch", "soon", "Mochi is ready to hatch!", "Tap, tap... crack?")

/** Which alerts knock, how often, and when they go away again. Every test brings its own clock. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CareNotifierTest : TidyLooper() {
    private val app get() = RuntimeEnvironment.getApplication() as KinlingApp
    private val store get() = app.store
    private val manager get() = app.getSystemService(NotificationManager::class.java)
    private val noon = ZonedDateTime.of(2026, 12, 30, 12, 0, 0, 0, ZoneOffset.UTC)

    @Before
    fun arrive() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        store.signIn("100.64.0.1:8420", session)
        hear()
        assertTrue(shade().isEmpty())
    }

    private fun hear(vararg alerts: CareAlert, at: ZonedDateTime = noon, notes: Int = 0, others: List<KidSummary> = emptyList()) {
        val kid = mochi.copy(careAlerts = alerts.toList(), unreadNotesCount = notes)
        store.cache(Nursery(listOf(kid) + others, "Our Nursery", 120), "k1")
        CareNotifier.family(app, store, at)
    }

    private fun check(vararg alerts: CareAlert, at: ZonedDateTime = noon, notes: Int = 0) {
        store.cacheWidget(mochi.copy(careAlerts = alerts.toList(), unreadNotesCount = notes).snapshot("now"))
        CareNotifier.widget(app, store, at)
    }

    private fun shade() = manager.activeNotifications.associate { it.tag to it.notification }

    private fun titles() = shade().values.map { it.extras.getCharSequence(Notification.EXTRA_TITLE).toString() }.toSet()

    private fun swipe() = manager.cancelAll()

    /** What a phone checks before it makes a sound for a notification on its own. */
    private fun Notification.audible() = groupAlertBehavior != Notification.GROUP_ALERT_SUMMARY

    @Test
    @Config(sdk = [26, 35])
    fun twoChannelsAndAFullCard() {
        assertEquals(
            mapOf("kinling_care" to "Kinling Care Needs", "kinling_notes" to "Fridge Notes & Family"),
            manager.notificationChannels.associate { it.id to it.name.toString() }.filterKeys { it.startsWith("kinling") },
        )
        hear(dustBath)
        val card = shade().getValue("k1/Bath")
        assertEquals("kinling_care", card.channelId)
        assertEquals(dustBath.title, card.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(dustBath.body, card.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString())
        assertNotNull(card.smallIcon)
        assertNotNull(card.getLargeIcon())
        assertTrue(card.audible())
        assertNotEquals(0, card.flags and Notification.FLAG_AUTO_CANCEL)
        hear()
        assertTrue(shade().isEmpty())
    }

    @Test
    @Config(sdk = [26, 35])
    fun withoutPermissionNothingBreaksAndNothingIsUsedUp() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(CareNotifier.allowed(app))
        hear(dustBath, notes = 1)
        check(hungry)
        assertTrue(shade().isEmpty())
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(manager).setNotificationsEnabled(true)
        assertTrue(CareNotifier.allowed(app))
        hear(dustBath, notes = 1)
        assertEquals(setOf("k1/Bath", "k1/Note"), shade().keys)
    }

    @Test
    fun everyNeedKnocksButGentleMentionsStayInside() {
        for (alert in listOf(dustBath, hungry, bedtime, lonely, hatching)) {
            hear(alert)
            assertEquals(setOf(alert.title), titles())
            hear()
            assertTrue("Settled: ${alert.kind}", shade().isEmpty())
        }
        for (alert in listOf(dustBath, hungry, lonely)) hear(alert.copy(urgency = "gentle"), at = noon.plusHours(5))
        assertTrue(shade().isEmpty())
    }

    @Test
    fun aNeedNeverAsksTwiceInThreeHours() {
        hear(dustBath)
        swipe()
        for (minutes in listOf(1L, 30, 90, 179)) hear(dustBath, at = noon.plusMinutes(minutes))
        assertTrue("Swiped away means heard", shade().isEmpty())
        // Bathed, and right back in the mud.
        hear(at = noon.plusMinutes(100))
        hear(dustBath, at = noon.plusMinutes(110))
        assertTrue(shade().isEmpty())
        hear(hungry, at = noon.plusMinutes(120))
        assertEquals("Another need has a clock of its own", setOf(hungry.title), titles())
        hear(dustBath, at = noon.plusHours(3))
        assertEquals(setOf(dustBath.title), titles())
        // Both words for one need share the clock, and one that is still up isn't sent again.
        val first = shade().getValue("k1/Bath").`when`
        hear(dustBath.copy(kind = "dust_bath"), at = noon.plusHours(7))
        assertEquals(first, shade().getValue("k1/Bath").`when`)
        assertEquals(1, shade().size)
    }

    @Test
    fun whoeverHelpsTheAlertGoesAway() {
        hear(dustBath, hungry)
        assertEquals(2, shade().size)
        hear(hungry)
        assertEquals("A co-parent did the bath", setOf(hungry.title), titles())
        hear(hungry.copy(urgency = "gentle"))
        assertTrue("A snack was enough for now", shade().isEmpty())
    }

    @Test
    fun aTrimmedReplyOnlySettlesWhatItCanTell() {
        check(dustBath, hungry)
        assertEquals(2, shade().size)
        // Two others are more pressing now, and the server has no room for a third.
        check(lonely, hungry, at = noon.plusMinutes(30))
        assertTrue("k1/Bath" in shade())
        check(hungry, at = noon.plusMinutes(60))
        assertEquals(setOf("k1/Tummy"), shade().keys)
        check(at = noon.plusMinutes(90))
        assertTrue(shade().isEmpty())
    }

    @Test
    fun quietHoursPostponeAndNeverSwallow() {
        val night = noon.withHour(23)
        hear(dustBath, at = night, notes = 1)
        hear(dustBath, at = noon.plusDays(1).withHour(7).withMinute(59), notes = 1)
        assertTrue(shade().isEmpty())
        hear(dustBath, at = noon.plusDays(1).withHour(8), notes = 1)
        assertEquals(setOf("k1/Bath", "k1/Note"), shade().keys)
        hear(at = noon.plusDays(1).withHour(22))
        assertTrue("Cleaning up is allowed at night", shade().isEmpty())
        store.rest(QuietHours.ELEVEN_TO_SEVEN)
        hear(hungry, at = noon.withHour(22))
        assertEquals(1, shade().size)
        store.rest(QuietHours.OFF)
        hear(hungry, bedtime, at = night)
        assertEquals(2, shade().size)
    }

    @Test
    fun quietHoursCoverExactlyWhatTheySay() {
        fun awake(hours: QuietHours) = (0..23).filterNot(hours::covers)
        assertEquals((0..23).toList(), awake(QuietHours.OFF))
        assertEquals((8..21).toList(), awake(QuietHours.TEN_TO_EIGHT))
        assertEquals((7..22).toList(), awake(QuietHours.ELEVEN_TO_SEVEN))
    }

    @Test
    fun mutedTopicsAndTheMainSwitch() {
        hear(dustBath, hungry)
        store.mute(AlertTopic.BATH, true)
        CareNotifier.family(app, store, noon)
        assertEquals(setOf(hungry.title), titles())
        hear(dustBath, lonely, at = noon.plusHours(4))
        assertEquals("Cuddles always get through", setOf(lonely.title), titles())
        store.alert(false)
        CareNotifier.family(app, store, noon.plusHours(4))
        assertTrue(shade().isEmpty())
        hear(hungry, at = noon.plusHours(9), notes = 3)
        assertTrue(shade().isEmpty())
        store.alert(true)
        hear(hungry, at = noon.plusHours(9), notes = 3)
        assertEquals("Notes from the quiet time are old news", setOf(hungry.title), titles())
        KinlingStore(app).run {
            assertEquals(setOf(AlertTopic.BATH), muted)
            assertTrue(alerts)
        }
    }

    @Test
    fun notesKnockOnceAndCountUpQuietly() {
        hear(notes = 1)
        val card = shade().getValue("k1/Note")
        assertEquals("kinling_notes", card.channelId)
        assertEquals(setOf("Mochi left you a note"), titles())
        assertTrue(card.audible())
        hear(notes = 1, at = noon.plusHours(4))
        assertEquals("The same note is not news", 1, shade().size)
        swipe()
        hear(notes = 1, at = noon.plusHours(8))
        assertTrue(shade().isEmpty())
        hear(notes = 2, at = noon.plusHours(9))
        assertTrue(shade().getValue("k1/Note").audible())
        hear(notes = 3, at = noon.plusHours(9).plusMinutes(50))
        assertEquals(setOf("Mochi left you 3 notes"), titles())
        assertFalse(shade().getValue("k1/Note").audible())
        hear(at = noon.plusHours(10).minusMinutes(5))
        assertTrue("Read", shade().isEmpty())
    }

    @Test
    fun aBusyNurseryStaysCalm() {
        val fig = mochi.copy(id = "k2", name = "Fig", careAlerts = listOf(hungry.copy(title = "Fig is really hungry")))
        hear(dustBath, hungry, bedtime, lonely, others = listOf(fig))
        assertEquals("Two wishes per kid at most", 3, shade().size)
        assertEquals("And one sound for all of them", 1, shade().values.count { it.audible() })
        val visits = shade().values.map { shadowOf(it.contentIntent).savedIntent }
        assertEquals(setOf("k1", "k2"), visits.map { it.getStringExtra("kid") }.toSet())
        assertEquals("No alert borrows another's destination", 3, visits.map { it.action }.toSet().size)
        assertTrue(visits.all { it.component!!.className == MainActivity::class.java.name })
        // Fig moves out.
        hear(dustBath, hungry)
        assertEquals(setOf("k1/Bath", "k1/Tummy"), shade().keys)
        store.signOut()
        CareNotifier.family(app, store, noon)
        assertTrue(shade().isEmpty())
        assertTrue(app.getSharedPreferences("kinling_alerts", 0).all.isEmpty())
    }

    @Test
    fun whatWasJustSeenInTheAppCanWaitAnHour() {
        store.looking = true
        hear(dustBath, notes = 2)
        assertTrue("Nobody knocks on an open door", shade().isEmpty())
        store.looking = false
        hear(dustBath, notes = 2, at = noon.plusMinutes(5))
        assertTrue(shade().isEmpty())
        hear(dustBath, notes = 2, at = noon.plusMinutes(60))
        assertEquals(setOf(dustBath.title), titles())
        store.looking = true
        hear(at = noon.plusMinutes(70))
        assertTrue("Helping in the app clears it at once", shade().isEmpty())
        store.looking = false
    }

    @Test
    fun olderServersAndUnknownKindsAreFine() {
        val old = Wire.widget(mochi.copy(unreadNotesCount = 0).snapshot("now").json().apply { for (key in listOf("care_alerts", "species_profile", "household_coins")) remove(key) })
        store.cacheWidget(old)
        CareNotifier.widget(app, store, noon)
        assertTrue(shade().isEmpty())
        hear(bedtime.copy(kind = "nap", title = "Yawn"), bedtime.copy(urgency = "soon"))
        assertEquals("One need, one knock, in the more pressing words", setOf(bedtime.title), titles())
        hear()
        hear(CareAlert("sock/lost", "soon", "Mochi lost a sock", "Only the left one."))
        assertEquals(setOf("Mochi lost a sock"), titles())
        hear()
        assertTrue(shade().isEmpty())
    }

    @Test
    fun aSampleIgnoresTheHour() {
        store.rest(QuietHours.TEN_TO_EIGHT)
        CareNotifier.test(app, store)
        CareNotifier.test(app, store)
        assertEquals(setOf("Mochi says hi!"), titles())
        hear(at = noon.withHour(23))
        assertEquals("It isn't a need, so nothing settles it", 1, shade().size)
    }

    /** The system's own card, the way it lays out our words and pictures. */
    @Test
    @Config(qualifiers = "xxhdpi")
    fun cards() {
        val kids = listOf(
            mochi.copy(unreadNotesCount = 0, id = "k3", name = "Pebble", species = Species.chinchilla, coat = Coat.classic, stage = Stage.little_kid, equippedAccessory = Accessory.none, mood = Mood.messy,
                careAlerts = listOf(dustBath.copy(title = "Pebble needs a velvet dust bath!"))),
            mochi.copy(unreadNotesCount = 0, id = "k4", name = "Echo", species = Species.bat, stage = Stage.toddler, equippedAccessory = Accessory.flower_clip, mood = Mood.sleepy,
                careAlerts = listOf(bedtime.copy(title = "It's bedtime for Echo", body = "The sun is up, and bat hours are over. Close the curtains?"))),
            mochi.copy(id = "k5", name = "Noodle", species = Species.snake, stage = Stage.big_kid, equippedAccessory = Accessory.cozy_scarf, mood = Mood.happy, unreadNotesCount = 1),
        )
        hear(others = kids.map { it.copy(careAlerts = emptyList(), unreadNotesCount = 0) })
        hear(others = kids)
        val cards = kids.map { kid -> shade().entries.first { it.key.startsWith(kid.id) }.value }
        val sheet = Bitmap.createBitmap(1080, 360 * cards.size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.LTGRAY)
        for ((i, card) in cards.withIndex()) {
            val holder = FrameLayout(app)
            val view = Notification.Builder.recoverBuilder(app, card).createBigContentView().apply(app, holder)
            holder.addView(view)
            holder.setBackgroundColor(Color.WHITE)
            holder.measure(View.MeasureSpec.makeMeasureSpec(1040, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST))
            holder.layout(0, 0, 1040, holder.measuredHeight)
            canvas.save()
            canvas.translate(20f, 10f + 360 * i)
            holder.draw(canvas)
            canvas.restore()
            val portrait = (card.getLargeIcon().loadDrawable(app) as android.graphics.drawable.BitmapDrawable).bitmap
            assertEquals("Round, so the corners stay clear", 0, Color.alpha(portrait.getPixel(1, 1)))
        }
        sheet.save("care_notifications")
        store.appearance(Theme.STORYBOOK)
    }
}
