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
import org.junit.Assert.*
import org.junit.Test

/** Doing up a room: the drawer, the corner and the kid who notices. */
class DecoratingTest : HouseHarness() {
    private fun Phone.nodes(): List<SemanticsNode> {
        fun find(v: View): RootForTest? = v as? RootForTest
            ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        return find(view)!!.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private fun Phone.stage() = nodes().single { it.config.getOrNull(SemanticsActions.OnClick)?.label?.startsWith("Pet ") == true }

    /** The room at the top of the drawer, which is a picture and not a button. */
    private fun Phone.preview() = nodes().single { n -> n.config.getOrNull(SemanticsProperties.ContentDescription)?.any { mochi.stage.name in it } == true &&
        n.config.getOrNull(SemanticsActions.OnClick) == null }

    private fun Phone.poke(x: Float, y: Float) {
        val stage = stage()
        val w = stage.size.width.toFloat()
        val h = stage.size.height.toFloat()
        val zoom = maxOf(h / 450, w / 940)
        val px = stage.positionInRoot.x + w / 2 + (x - 300) * zoom
        val py = stage.positionInRoot.y + h / 2 + (y - 225) * zoom
        touch(MotionEvent.ACTION_DOWN, px, py)
        touch(MotionEvent.ACTION_UP, px, py)
        idle(50)
    }

    private fun Phone.focus(value: Boolean = true) {
        view.dispatchWindowFocusChanged(value)
        idle(100)
    }

    private fun Phone.frames(ms: Long): Int {
        val before = frames.requested
        idle(ms)
        return frames.requested - before
    }

    private fun corner(room: Room, toy: RoomToy) = KinlingStore(context).decorate(room, RoomDecor.classic(room).copy(toy = toy))

    private val answers = mapOf(RoomToy.GAME_NOOK to ("Blip blop!" to Cue.Blip), RoomToy.ART_EASEL to ("Splish!" to Cue.Brush), RoomToy.SNACK_TRAY to ("Clink!" to Cue.Clink),
        RoomToy.TOY_BASKET to ("Tumble!" to Cue.Tumble), RoomToy.BEANBAG to ("Pouf!" to Cue.Pouf))

    @Test
    fun everyCornerAnswersAFingerAndAScreenReader() {
        for ((toy, answer) in answers) for (room in listOf(Room.entries[toy.ordinal % 4], Room.entries[(toy.ordinal + 2) % 4])) {
            corner(room, toy)
            house(kid = mochi.copy(room = room)) {
                val prop = toy.prop!!
                heard.clear()
                poke(prop.x, prop.y)
                assertEquals("$toy in the $room", listOf(answer.second), heard)
                assertTrue("$toy says ${texts()}", shows(answer.first))
                // The kid is still the kid, right next to it.
                poke(330f, 260f)
                assertEquals(Cue.Chime, heard.last())
                assertTrue(shows("Hee hee!"))
                val menu = stage().config[SemanticsActions.CustomActions]
                assertEquals(RoomProp.within(room, toy).map { it.deed }, menu.map { it.label })
                assertEquals(prop.deed, menu.first().label)
                assertTrue(menu.first().action())
                idle(50)
                assertTrue(shows(answer.first))
            }
        }
        // And nothing is there where nothing is.
        corner(Room.nursery, RoomToy.CLASSIC)
        house {
            heard.clear()
            poke(RoomProp.NOOK.x, RoomProp.NOOK.y)
            assertEquals("Only the kid", listOf(Cue.Chime), heard)
        }
    }

    /** It looks over to where the noise comes from, and that is a new picture of the kid and not only of the toy. */
    @Test
    fun aCornerMovesInALivelyRoom() {
        corner(Room.nursery, RoomToy.GAME_NOOK)
        house(motion = Motion.LIVELY) {
            focus()
            idle(600)
            val composed = recompositions
            assertTrue(frames(1000) > 15)
            assertEquals("Frames only draw", composed, recompositions)
            poke(RoomProp.NOOK.x, RoomProp.NOOK.y)
            assertTrue("A tap gets every frame", frames(1000) > 50)
            idle(3000)
            focus(false)
            assertStill("a decorated window without focus")
        }
        house(motion = Motion.CALM) {
            focus()
            idle(600)
            assertStill("a calm decorated room")
            poke(RoomProp.NOOK.x, RoomProp.NOOK.y)
            assertTrue(frames(600) > 20)
            idle(3000)
            assertStill("a calm decorated room after a tap")
        }
        house(motion = Motion.STILL) {
            focus()
            idle(600)
            assertStill("a still decorated room")
        }
    }

    @Test
    fun everythingInTheDrawerIsOneTapAndStays() {
        for (room in Room.entries) house(kid = mochi.copy(room = room)) {
            val classic = RoomDecor.classic(room)
            click("Decorate")
            idle(600)
            assertEquals(Panel.Decor, home.panel)
            assertFalse("Nothing to reset yet", shows("Reset room"))
            val shelves = listOf(listOf("Rug", "Runner", "Mat", "Blanket")[listOf(Room.nursery, Room.kitchen, Room.bath, Room.backyard).indexOf(room)], "Lights", "Corner")
            assertEquals(listOf(shelves[0]), shelves.filter { selected(it) })
            for (rug in RugStyle.entries.reversed()) {
                click(rug.label)
                idle(60)
                assertEquals(rug, home.store.decor(room).rug)
                assertEquals(listOf(rug), RugStyle.entries.filter { selected(it.label) })
                assertTrue(shows(rug.line))
            }
            click("Lights")
            idle(60)
            for (lamp in LampStyle.entries) {
                click(lamp.label)
                idle(60)
                assertEquals(lamp, home.store.decor(room).lamp)
                assertEquals(listOf(lamp), LampStyle.entries.filter { selected(it.label) })
            }
            click("Corner")
            idle(60)
            for (toy in RoomToy.entries) {
                heard.clear()
                click(toy.label)
                idle(60)
                assertEquals(listOf(answers[toy]?.second ?: Cue.Drop), heard)
                assertEquals(toy, home.store.decor(room).toy)
                assertEquals(listOf(toy), RoomToy.entries.filter { selected(it.label) })
                assertTrue(shows(toy.line))
            }
            assertTrue("No sliders", nodes().none { SemanticsActions.SetProgress in it.config })
            assertEquals("It's still there tomorrow", home.store.decor(room), KinlingStore(context).decor(room))
            for (other in Room.entries - room) assertEquals("$other is none of its business", RoomDecor.classic(other), home.store.decor(other))
            home.panel = null
            idle(400)
            assertEquals("The nursery has it too", RoomToy.entries.last().prop!!.deed, stage().config[SemanticsActions.CustomActions].first().label)
            click("Decorate")
            idle(600)
            click("Reset room")
            idle(100)
            assertEquals(classic, home.store.decor(room))
            assertFalse(shows("Reset room"))
        }
    }

    /** Nobody should have to wait until tonight to find out why nothing happened. */
    @Test
    fun lightsExplainThemselvesByDay() {
        for ((theme, time, lit) in listOf(Triple(Theme.STORYBOOK, Daylight.Morning, false), Triple(Theme.STORYBOOK, Daylight.Night, true), Triple(Theme.CATPPUCCIN_MOCHA, Daylight.Morning, true))) house(theme = theme, time = time) {
            home.panel = Panel.Decor
            idle(600)
            click("Lights")
            click("Star garland")
            idle(60)
            assertEquals("$theme $time", lit, shows(LampStyle.STAR_GARLAND.line))
            assertEquals("$theme $time", !lit, shows("They light up after dark"))
            home.store.decorate(Room.nursery, RoomDecor.classic(Room.nursery))
        }
        // The ones in the kitchen hang there by day as well, the ones in the nursery only come out at night.
        for (room in listOf(Room.kitchen, Room.nursery)) house(kid = mochi.copy(room = room), time = Daylight.Morning) {
            home.panel = Panel.Decor
            idle(600)
            click("Lights")
            idle(60)
            assertEquals("$room", room == Room.kitchen, shows("They light up after dark"))
            assertEquals("$room", room == Room.nursery, shows("They come out after dark"))
        }
    }

    /** Only the room on top is alive in there. It rests like every other room does. */
    @Test
    fun theDrawerRestsWhenNobodyLooks() {
        for (motion in Motion.entries) house(motion = motion) {
            focus()
            home.panel = Panel.Decor
            idle(900)
            if (motion == Motion.LIVELY) {
                val composed = recompositions
                assertTrue("The preview lives", frames(1000) in 15..40)
                assertEquals("Frames only draw", composed, recompositions)
                focus(false)
            }
            assertStill("the drawer for $motion")
            focus()
            click("Corner")
            click("Toy basket")
            if (motion != Motion.STILL) {
                assertTrue("Something new says hello", frames(600) > 20)
                idle(3200)
            } else idle(200)
            if (motion == Motion.LIVELY) focus(false)
            assertStill("the drawer for $motion after a choice")
            home.store.decorate(Room.nursery, RoomDecor.classic(Room.nursery))
        }
    }

    /** What the kid says and what can be tapped share one edge, on the narrowest phone with the largest letters. */
    @Test
    fun theTagAndTheButtonsKeepApart() {
        corner(Room.kitchen, RoomToy.TOY_BASKET)
        for ((width, height, text) in listOf(Triple(320, 660, 1.3f), Triple(320, 568, 1.3f), Triple(390, 844, 1.3f), Triple(660, 320, 1.3f), Triple(1050, 590, 1f)))
            house(width, height, text = text, kid = mochi.copy(room = Room.kitchen)) {
                val density = context.resources.displayMetrics.density
                val decorate = bounds("Decorate")
                val wardrobe = bounds("Wardrobe")
                assertFalse(decorate.overlaps(wardrobe))
                val stage = stage().boundsInRoot
                val zoom = maxOf(stage().size.height / 450f, stage().size.width / 940f)
                for (button in listOf(decorate, wardrobe)) {
                    assertTrue("$button", button.width >= 44 * density - 1 && button.height >= 44 * density - 1)
                    // The face of the clock in the nursery and the belly of the kettle in here.
                    for ((x, y) in listOf(524f to 148f, 510f to 160f)) {
                        val spot = androidx.compose.ui.geometry.Offset(stage.left + stage().size.width / 2 + (x - 300) * zoom, stage.top + stage().size.height / 2 + (y - 225) * zoom)
                        assertFalse("$button covers $x, $y at $width", button.contains(spot))
                    }
                }
                for (mood in Mood.entries) {
                    home.store.update(mochi.copy(room = Room.kitchen, mood = mood))
                    idle(60)
                    assertFalse("$mood at $width", bounds(mood.label(), exact = true).overlaps(decorate))
                }
                for (i in RoomProp.within(Room.kitchen, RoomToy.TOY_BASKET).indices) {
                    stage().config[SemanticsActions.CustomActions][i].action()
                    idle(60)
                    val tag = bounds(listOf("Tumble!", "Toot toot!", "Whoosh!")[i], exact = true)
                    assertFalse("$tag and $decorate at $width", tag.overlaps(decorate))
                    assertEquals(emptyList<String>(), cut())
                }
            }
    }

    /** A bat asleep in the preview hangs from its ceiling, as it does in the nursery. */
    @Test
    fun aBatSleepsInTheDrawerToo() {
        val bat = mochi.copy(species = Species.bat, pose = Pose.sleep, isSleeping = true, equippedAccessory = Accessory.none)
        val density = context.resources.displayMetrics.density
        for (motion in Motion.entries) for ((width, height, text) in listOf(Triple(320, 660, 1.3f), Triple(390, 844, 1f), Triple(1050, 590, 1f))) house(width, height, text = text, kid = bat, motion = motion) {
            focus()
            home.panel = Panel.Decor
            idle(900)
            val room = preview()
            val w = room.size.width.toFloat()
            val h = room.size.height.toFloat()
            val high = .88f * h - 12 * density
            val scale = minOf(w, high) / 340f
            val top = room.positionInRoot.y
            val bar = top + .06f * h + 12 * density + high / 2 + scale * (134f + MotionFrameTest.BAR - 304f)
            val image = android.graphics.BitmapFactory.decodeFile(png("decor_perch_${motion.name.lowercase()}_$width").path)
            with(MotionFrameTest) {
                assertEquals("$motion, $width x $height", emptyList<String>(), image.ropes(room.positionInRoot.x + w / 2, 62f * scale, (top + 2 * density).toInt(), bar.toInt()))
            }
            image.recycle()
        }
    }
}
