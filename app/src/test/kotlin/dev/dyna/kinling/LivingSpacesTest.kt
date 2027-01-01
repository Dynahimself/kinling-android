package dev.dyna.kinling

import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.*
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.KinlingStore
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.Theme
import dev.dyna.nullblock.ui.*
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

/** The living rooms in the real nursery: fingers, weather, and when they have to hold still. */
class LivingSpacesTest : HouseHarness() {
    private fun Phone.nodes(merged: Boolean = true): List<SemanticsNode> {
        fun find(v: View): RootForTest? = v as? RootForTest
            ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        return find(view)!!.semanticsOwner.getAllSemanticsNodes(mergingEnabled = merged)
    }

    private fun Phone.stage() = nodes().single { it.config.getOrNull(SemanticsActions.OnClick)?.label?.startsWith("Pet ") == true }

    /** A real finger at a place in the room, in the room's own units. */
    private fun Phone.poke(x: Float, y: Float) {
        // All of the stage, also where a small window has scrolled some of it away.
        val stage = stage()
        val w = stage.size.width.toFloat()
        val h = stage.size.height.toFloat()
        val zoom = maxOf(h / 450, w / 940)
        val px = stage.positionInRoot.x + w / 2 + (x - 300) * zoom
        val py = stage.positionInRoot.y + h / 2 + (y - 225) * zoom
        val seen = stage.boundsInRoot
        assertTrue("$x, $y is off the stage: $px, $py in $seen of $w x $h", px in seen.left..seen.right && py in seen.top..seen.bottom)
        touch(MotionEvent.ACTION_DOWN, px, py)
        touch(MotionEvent.ACTION_UP, px, py)
        idle(50)
    }

    private fun Phone.focus(value: Boolean = true) {
        view.dispatchWindowFocusChanged(value)
        idle(100)
    }

    private val answers = listOf(
        Triple(RoomProp.WINDOW, "Whoosh!", Cue.Breeze), Triple(RoomProp.CLOCK, "Cuckoo!", Cue.Cuckoo), Triple(RoomProp.BUNTING, "Flutter!", Cue.Star),
        Triple(RoomProp.KETTLE, "Toot toot!", Cue.Kettle), Triple(RoomProp.DUCK, "Squeak!", Cue.Squeak), Triple(RoomProp.TUB, "Blub blub!", Cue.Bubbles),
        Triple(RoomProp.TREE, "Rustle!", Cue.Rustle),
    )

    @Test
    fun aFingerPlaysWithTheRoomAndPetsTheKid() {
        for (room in Room.entries) house(kid = mochi.copy(room = room)) {
            for ((prop, word, cue) in answers) if (prop in RoomProp.within(room)) {
                heard.clear()
                poke(if (prop == RoomProp.BUNTING) 90f else prop.x, prop.y)
                assertEquals(listOf(cue), heard)
                assertTrue("$prop says ${texts()}", shows(word))
                // Somebody who touches the kid meanwhile gets an answer from the kid.
                poke(300f, 200f)
                assertEquals(listOf(cue, Cue.Chime), heard.take(2))
                assertTrue(shows("Hee hee!"))
                assertFalse(shows(word))
                idle(1600)
                assertFalse(shows("Hee hee!"))
                assertTrue(shows("Cozy"))
                poke(300f, 260f)
                assertEquals(Cue.Giggle, heard.last())
                idle(1600)
                poke(300f, 260f)
                poke(300f, 260f)
                idle(1600)
            }
        }
    }

    /** Without a finger there is no place either, so a keyboard and a screen reader always pet. The props are in the menu. */
    @Test
    fun aScreenReaderCanDoAllOfIt() {
        for (room in Room.entries) house(kid = mochi.copy(room = room)) {
            val config = stage().config
            assertEquals("Pet Mochi", config[SemanticsActions.OnClick].label)
            assertEquals(Role.Button, config[SemanticsProperties.Role])
            // Even right after a finger was on the window.
            poke(300f, 60f)
            heard.clear()
            config[SemanticsActions.OnClick].action!!.invoke()
            idle(50)
            assertEquals(Cue.Chime, heard.single())
            assertTrue(shows("Hee hee!"))
            val menu = stage().config[SemanticsActions.CustomActions]
            assertEquals(RoomProp.within(room).map { it.deed }, menu.map { it.label })
            for ((i, prop) in RoomProp.within(room).withIndex()) {
                assertTrue(menu[i].action())
                idle(50)
                assertTrue(shows(answers.first { it.first == prop }.second))
            }
        }
    }

    /** A drag that starts on the window and leaves it is not a tap on anything. */
    @Test
    fun aDragIsNotATap() = house {
        val b = stage().boundsInRoot
        drag(b.center.x, b.top + 30, b.center.x, b.bottom + 400)
        touch(MotionEvent.ACTION_UP, b.center.x, b.bottom + 400)
        idle(200)
        assertEquals(emptyList<Cue>(), heard)
        assertTrue(shows("Cozy"))
    }

    @Test
    fun aLivelyRoomRunsWithoutComposingAndRestsWhenNobodyLooks() = house(motion = Motion.LIVELY) {
        focus()
        idle(600)
        fun frames(ms: Long): Int {
            val before = frames.requested
            idle(ms)
            return frames.requested - before
        }
        val composed = recompositions
        val steady = frames(2000)
        assertTrue("$steady frames in two seconds", steady in 35..70)
        assertEquals("Frames only draw", 0L, recompositions - composed)
        poke(300f, 60f)
        assertTrue("A tap gets every frame", frames(1000) > 50)
        idle(3000)
        focus(false)
        assertStill("a window without focus")
        focus()
        assertTrue(frames(1000) > 15)
        // The wardrobe has a live kid of its own in front of the mirror. The notes only hang there.
        home.panel = Panel.Notes
        idle(900)
        assertStill("a nursery behind a sheet")
        home.panel = null
        idle(900)
        assertTrue(frames(1000) > 15)
    }

    @Test
    fun aCalmRoomOnlyAnswers() = house(motion = Motion.CALM) {
        focus()
        idle(600)
        assertStill("a calm room")
        for (i in 0..1) {
            val before = frames.requested
            poke(300f, 60f)
            idle(600)
            assertTrue("The curtains blow", frames.requested - before > 20)
            idle(3000)
            assertStill("a calm room after a tap")
        }
    }

    @Test
    fun aStillRoomIsOnlyHeard() = house(motion = Motion.STILL) {
        focus()
        idle(600)
        assertStill("a still room")
        poke(300f, 60f)
        assertEquals(listOf(Cue.Breeze), heard)
        idle(1700)
        assertStill("a still room after a tap")
    }

    /** What the weather button and every label around it look like where there is the least room. */
    @Test
    fun theWeatherIsATapAway() {
        for ((width, height, text) in listOf(Triple(390, 844, 1f), Triple(320, 660, 1.3f), Triple(320, 568, 1.3f), Triple(660, 320, 1.3f), Triple(1050, 590, 1f))) {
            KinlingStore(context).atmosphere(SpaceWeather.BREEZY)
            house(width, height, text = text) {
                // The words themselves, not the buttons they are on: there is air between them.
                val words = Room.entries.map { room ->
                    nodes(false).first { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == room.label() } == true &&
                        abs(n.boundsInRoot.center.y - bounds("Atmosphere").center.y) < 4 }.boundsInRoot
                }
                for ((a, b) in words.zipWithNext()) assertTrue("$width x $height: $words", b.left - a.right >= 9 * context.resources.displayMetrics.density)
                for (weather in SpaceWeather.entries) {
                    val name = "Atmosphere, ${weather.label()}"
                    val button = bounds(name)
                    val density = context.resources.displayMetrics.density
                    assertTrue("$button", button.width >= 44 * density && button.height >= 39 * density)
                    for (room in Room.entries) assertFalse("$room at $width", last(room.label()).overlaps(button))
                    assertFalse("The stage keeps clear of it", stage().boundsInRoot.overlaps(button))
                    click(name)
                    assertEquals(weather.next, home.store.weather)
                    assertEquals("It's still there tomorrow", weather.next, KinlingStore(context).weather)
                    assertTrue(shows("Atmosphere, ${weather.next.label()}"))
                    val tag = bounds(weather.next.label(), exact = true)
                    assertFalse("The tag and the wardrobe", tag.overlaps(bounds("Wardrobe")))
                    assertEquals("$width x $height", emptyList<String>(), cut())
                    idle(1600)
                }
                assertEquals(SpaceWeather.BREEZY, home.store.weather)
                // A curtain, which even the lowest window shows.
                poke(160f, 130f)
                assertTrue(shows("Whoosh!"))
                assertEquals(emptyList<String>(), cut())
            }
        }
    }

    @Test
    fun settingsShowAllFour() {
        for ((width, height, text) in listOf(Triple(390, 2400, 1f), Triple(320, 2900, 1.3f), Triple(660, 320, 1.3f), Triple(1050, 1800, 1f))) {
            KinlingStore(context).atmosphere(SpaceWeather.BREEZY)
            house(width, height, if (width == 1050) Theme.CATPPUCCIN_MOCHA else Theme.STORYBOOK, text, time = if (width == 1050) Daylight.Night else Daylight.Afternoon) {
                click("Settings")
                idle(300)
                assertTrue(selected("Breezy"))
                for (weather in SpaceWeather.entries.reversed()) {
                    click(weather.label())
                    idle(100)
                    assertEquals(weather, home.store.weather)
                    assertEquals(listOf(weather), SpaceWeather.entries.filter { selected(it.label()) })
                    assertTrue(shows(weather.line))
                }
                click("Snowy")
                assertEquals("$width x $height", emptyList<String>(), cut())
                assertTrue("No sliders", nodes().none { SemanticsActions.SetProgress in it.config })
                if (height > 1000) png("atmosphere_settings_$width")
                click("Nursery")
                idle(200)
                assertTrue("The nursery has it too", shows("Atmosphere, Snowy"))
            }
        }
    }

    @Test
    fun theNurseryInAllKindsOfWeather() {
        data class Shot(val width: Int, val height: Int, val text: Float, val theme: Theme, val room: Room, val weather: SpaceWeather, val time: Daylight)
        for ((i, s) in listOf(
            Shot(390, 844, 1f, Theme.STORYBOOK, Room.nursery, SpaceWeather.BREEZY, Daylight.Morning),
            Shot(390, 844, 1f, Theme.STARLIGHT_BERRY, Room.backyard, SpaceWeather.PETALS, Daylight.Night),
            Shot(320, 660, 1.3f, Theme.STICKERBOOK, Room.kitchen, SpaceWeather.RAINY, Daylight.Afternoon),
            Shot(320, 660, 1.3f, Theme.CATPPUCCIN_MOCHA, Room.bath, SpaceWeather.SNOWY, Daylight.Evening),
            Shot(660, 320, 1.3f, Theme.COTTAGE, Room.backyard, SpaceWeather.RAINY, Daylight.Afternoon),
            Shot(1050, 590, 1f, Theme.CATPPUCCIN_MOCHA, Room.kitchen, SpaceWeather.PETALS, Daylight.Night),
            Shot(1050, 590, 1f, Theme.STORYBOOK, Room.backyard, SpaceWeather.SNOWY, Daylight.Afternoon),
        ).withIndex()) {
            KinlingStore(context).atmosphere(s.weather)
            house(s.width, s.height, s.theme, s.text, kid = mochi.copy(room = s.room), motion = Motion.LIVELY, time = s.time) {
                focus()
                idle(4300)
                poke(160f, 130f)
                idle(350)
                assertEquals(emptyList<String>(), cut())
                png("living_nursery_${i}_${s.width}_${s.room}_${s.weather}".lowercase())
            }
        }
    }
}
