package dev.dyna.kinling

import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.*
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.Catalog
import dev.dyna.kinling.data.title
import dev.dyna.kinling.net.*
import dev.dyna.kinling.net.Stage
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.Theme
import dev.dyna.nullblock.ui.*
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

/** A kid hanging out in the real nursery: what the corner says about it, and who a finger finds. */
class HangoutScreenTest : HouseHarness() {
    private fun Phone.focus(value: Boolean = true) {
        view.dispatchWindowFocusChanged(value)
        idle(100)
    }

    private fun Phone.nodes(): List<SemanticsNode> {
        fun find(v: View): RootForTest? = v as? RootForTest
            ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        return find(view)!!.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private fun Phone.stage() = nodes().single { it.config.getOrNull(SemanticsActions.OnClick)?.label?.startsWith("Pet ") == true }

    private fun Phone.tap(x: Float, y: Float) {
        touch(MotionEvent.ACTION_DOWN, x, y)
        touch(MotionEvent.ACTION_UP, x, y)
        idle(50)
    }

    private fun living(species: Species, room: Room = Room.nursery) =
        mochi.copy(species = species, room = room, mood = Mood.happy, pose = Pose.idle, speciesProfile = Catalog.bundled(context).nature(species))

    private fun words(species: Species) = Hangout(species, Stage.toddler, mochi.id.hashCode()).vocabulary

    private fun Phone.caption(species: Species) = words(species).let { all -> texts().first { it in all } }

    /** The smallest phone with the largest letters, lying down and standing up, and then the rest. */
    @Test
    fun theCornerSaysWhatItIsDoing() {
        for ((shot, case) in listOf(
            Triple(320, 660, 1.3f) to (Species.chinchilla to Theme.STORYBOOK), Triple(320, 568, 1.3f) to (Species.red_panda to Theme.CATPPUCCIN_MOCHA),
            Triple(660, 320, 1.3f) to (Species.bat to Theme.STORYBOOK), Triple(390, 844, 1f) to (Species.otter to Theme.STORYBOOK),
            Triple(1050, 590, 1f) to (Species.snake to Theme.CATPPUCCIN_MOCHA),
        ).withIndex()) {
            val (size, kind) = case
            val (width, height, text) = size
            val (species, theme) = kind
            val time = if (theme == Theme.STORYBOOK) Daylight.Afternoon else Daylight.Night
            house(width, height, theme, text, kid = living(species, Room.entries[shot % 4]), motion = Motion.LIVELY, time = time) {
                focus()
                assertEquals("Saying hello", caption(species))
                assertTrue(shows("Online. Mochi: Saying hello"))
                val said = mutableSetOf<String>()
                for (moment in 0 until 9) {
                    idle(5200)
                    val now = caption(species)
                    said += now
                    assertEquals("$width x $height: $now", emptyList<String>(), cut())
                    val chip = bounds("Online. Mochi: $now")
                    val rhythm = bounds(Catalog.bundled(context).nature(species)!!.sleepSchedule.title + ", ")
                    val room = stage().boundsInRoot
                    assertFalse("$width x $height: $chip on top of $rhythm", chip.overlaps(rhythm))
                    assertTrue("$chip in $room", chip.left >= room.left && rhythm.right <= room.right)
                    if (moment == 2 || moment == 5) png("hangout_${width}_${height}_$moment")
                }
                assertTrue("$species only ever does $said", said.size >= 3)
            }
        }
    }

    /** Whoever can't or won't see it move still gets the corner it always had. */
    @Test
    fun aRoomThatHoldsStillSaysNothing() {
        for (motion in listOf(Motion.CALM, Motion.STILL)) house(kid = living(Species.fox), motion = motion) {
            focus()
            idle(6000)
            assertTrue("Online" in texts())
            assertFalse(texts().any { it in words(Species.fox) })
            assertStill("$motion")
        }
    }

    /** A new thought is two words on a chip. Nothing else in the house hears of it. */
    @Test
    fun onlyNewWordsCompose() = house(kid = living(Species.puppy), motion = Motion.LIVELY) {
        focus()
        idle(600)
        var changes = 0
        var was = caption(Species.puppy)
        var composed = recompositions
        repeat(300) {
            idle(200)
            val now = caption(Species.puppy)
            if (now == was) assertEquals("while it goes on with $now", 0L, recompositions - composed)
            else {
                changes++
                assertTrue("${recompositions - composed} for one word", recompositions - composed <= 2)
            }
            was = now
            composed = recompositions
        }
        assertTrue("$changes in a minute", changes in 3..16)
        focus(false)
        assertStill("a hangout nobody watches")
        focus()
        home.panel = Panel.Notes
        idle(900)
        assertStill("a hangout behind a sheet")
    }

    /** The window it stood in front of is a window again as soon as it has gone to do something else. */
    @Test
    fun aFingerFindsItWhereverItIs() {
        for (species in listOf(Species.bear, Species.bat, Species.snake)) house(kid = living(species), motion = Motion.LIVELY, time = Daylight.Afternoon) {
            focus()
            val stage = stage()
            val w = stage.size.width.toFloat()
            val h = stage.size.height.toFloat()
            val density = context.resources.displayMetrics.density
            val zoom = maxOf(h / 450, w / 940)
            val left = stage.positionInRoot.x
            val top = stage.positionInRoot.y
            // At home, in the middle.
            tap(left + w / 2, top + h * .46f)
            assertTrue(shows("Hee hee!"))
            idle(1500)
            // Its twin, who does everything at the same time, tells us where to look.
            val twin = Hangout(species, Stage.toddler, mochi.id.hashCode())
            twin.mind(Room.nursery, Daylight.Afternoon, living(species).portrait(), false)
            twin.stage(w, h, 12 * density, 38 * density)
            twin.settle(0f)
            var t = 0f
            var found = false
            val before = caption(species)
            assertEquals("It goes on with that", "Saying hello", before)
            while (t < 150f && !found) {
                idle(1000)
                t += 1f
                twin.settle(t)
                val settled = !twin.director.travelling(t - 1.6f) && !twin.director.travelling(t + .6f) && t > twin.director.start + 2f && t < twin.director.end - 1f
                if (!settled || twin.director.activity == HangoutActivity.WANDER || caption(species) != twin.caption || abs(twin.middle - w / 2) < twin.half * 1.04f) continue
                found = true
                heard.clear()
                tap(left + w / 2, top + h / 2 + (150f - 225f) * zoom)
                assertEquals("The window is free while it is ${twin.caption}", listOf(Cue.Breeze), heard)
                tap(left + twin.middle, top + (twin.top + twin.bottom) / 2)
                assertEquals("$species, ${twin.caption}", 2, heard.size)
                assertTrue(heard[1] == Cue.Chime || heard[1] == Cue.Giggle)
                assertTrue(shows("Hee hee!"))
            }
            assertTrue("$species never left the middle", found)
        }
    }

    /** Out of its shell or a size larger, in the same room and on the same screen: it's there, and a finger finds it. */
    @Test
    fun whoeverHatchesOrGrowsIsStillInTheRoom() {
        for (species in listOf(Species.fox, Species.bat, Species.snake)) house(kid = living(species).copy(stage = Stage.egg, equippedAccessory = Accessory.none), motion = Motion.LIVELY, time = Daylight.Afternoon) {
            focus()
            idle(1500)
            for (stage in Stage.entries.drop(1)) {
                val kid = living(species).copy(stage = stage, equippedAccessory = Accessory.none)
                home.store.cache(Nursery(listOf(kid), "Our Nursery", 120), kid.id)
                idle(900)
                assertEquals("Saying hello", caption(species))
                val room = stage()
                val w = room.size.width.toFloat()
                val h = room.size.height.toFloat()
                val left = room.positionInRoot.x
                val top = room.positionInRoot.y
                val density = context.resources.displayMetrics.density
                val twin = Hangout(species, stage, kid.id.hashCode())
                twin.mind(Room.nursery, Daylight.Afternoon, kid.portrait(), false)
                twin.stage(w, h, 12 * density, 38 * density)
                twin.settle(0f)
                twin.settle(.9f)
                assertEquals(w / 2, twin.x, 1f)
                // Its eyes, and nothing else in there, are as dark as this.
                val image = android.graphics.BitmapFactory.decodeFile(png("hatched_${species}_$stage").path)
                val dark = dev.dyna.kinling.ui.theme.Pigment.eyeliner
                var seen = 0
                for (x in (left + twin.middle - twin.half).toInt()..(left + twin.middle + twin.half).toInt()) for (y in (top + twin.top).toInt()..(top + twin.bottom).toInt())
                    if (image.getPixel(x.coerceIn(0, image.width - 1), y.coerceIn(0, image.height - 1)) == dark) seen++
                image.recycle()
                assertTrue("Nobody looks at us after a $species has become a $stage: $seen", seen > 150)
                // In front of the window, which would answer if nobody were there.
                heard.clear()
                tap(left + w / 2, top + h / 2 + (150f - 225f) * maxOf(h / 450, w / 940))
                assertTrue("A finger finds a $species $stage: $heard", heard.single() == Cue.Chime || heard.single() == Cue.Giggle)
                // And it goes on from there.
                idle(6500)
                assertNotEquals("Saying hello", caption(species))
                assertTrue(caption(species) in Hangout(species, stage, 1).vocabulary)
            }
        }
    }

    /** In a room where nobody walks about, and in front of the mirror, a bat sleeps on a perch that hangs from somewhere. */
    @Test
    fun everyPerchHangsFromTheCeiling() {
        val bat = living(Species.bat).copy(pose = Pose.sleep, equippedAccessory = Accessory.none)
        val density = context.resources.displayMetrics.density
        // The card draws its edge over the room.
        val frame = 2 * density
        for (motion in listOf(Motion.CALM, Motion.STILL)) for ((width, height) in listOf(390 to 844, 1050 to 590)) house(width, height, kid = bat, motion = motion) {
            focus()
            idle(300)
            val stage = stage()
            val w = stage.size.width.toFloat()
            val h = stage.size.height.toFloat()
            val high = .88f * h - 12 * density
            val scale = minOf(w, high) / 340f
            val top = stage.positionInRoot.y
            val bar = top + .06f * h + 12 * density + high / 2 + scale * (134f + MotionFrameTest.BAR - 304f)
            val image = android.graphics.BitmapFactory.decodeFile(png("perch_${motion.name.lowercase()}_$width").path)
            with(MotionFrameTest) { assertEquals("$motion, $width x $height", emptyList<String>(), image.ropes(stage.positionInRoot.x + w / 2, 62f * scale, (top + frame).toInt(), bar.toInt())) }
            image.recycle()
        }
        // Tall enough for what it is still growing into as well.
        for (motion in Motion.entries) house(height = 1200, kid = bat, motion = motion) {
            focus()
            home.panel = Panel.Clothes
            idle(1200)
            val side = 158 * density
            val mirror = nodes().single { node -> abs(node.size.width - side) < 2f && node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { "bat" in it } == true }
            val scale = side / 340f
            val top = mirror.positionInRoot.y
            val bar = top + side / 2 + scale * (134f + MotionFrameTest.BAR - 304f)
            val image = android.graphics.BitmapFactory.decodeFile(png("wardrobe_sleep_${motion.name.lowercase()}").path)
            with(MotionFrameTest) { assertEquals("$motion in the mirror", emptyList<String>(), image.ropes(mirror.positionInRoot.x + side / 2, 62f * scale, top.toInt() + 1, bar.toInt())) }
            // What it will wear one day, it tries on with its eyes open.
            unhung(image, 60, "$motion in the wardrobe")
            image.recycle()
        }
    }

    /** Every picture [size] wide that is all there has nothing coming out of its upper edge, as half a rope would. */
    private fun Phone.unhung(image: android.graphics.Bitmap, size: Int, where: String) {
        val side = size * context.resources.displayMetrics.density
        val pictures = nodes().filter { node ->
            abs(node.size.width - side) < 2f && node.boundsInRoot.height > side - 2f &&
                node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { "bat, " in it } == true
        }
        assertTrue("$where: nobody is there", pictures.isNotEmpty())
        for (node in pictures) {
            val box = node.boundsInRoot
            for (y in box.top.toInt() + 1..box.top.toInt() + 3) {
                val row = (box.left.toInt() + 2 until box.right.toInt() - 2).map { image.getPixel(it, y) }.toSet()
                assertEquals("$where: something is cut off at $box", 1, row.size)
            }
        }
    }

    /** All over the house: a rope goes up to something, or there is no rope. */
    @Test
    fun noPerchHangsFromNothing() {
        val bat = living(Species.bat).copy(pose = Pose.sleep, isSleeping = true, mood = Mood.sleepy, equippedAccessory = Accessory.none)
        fun shot(phone: Phone, name: String) = android.graphics.BitmapFactory.decodeFile(phone.png(name).path)
        for ((name, theme) in listOf("light" to Theme.STORYBOOK, "dark" to Theme.CATPPUCCIN_MOCHA)) {
            house(390, 2000, kid = bat, theme = theme) {
                hub()
                val image = shot(this, "perch_hub_$name")
                unhung(image, 64, "the mini-games")
                // Its cushion is a circle, and the ropes come from the rim of that.
                val density = context.resources.displayMetrics.density
                val side = 54 * density
                val box = nodes().single { node -> node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it == "Mochi, cheering" } == true }.boundsInRoot
                val scale = side / 340f
                val ground = image.getPixel((box.left + side / 2).toInt(), (box.top - 1).toInt())
                for (x in listOf(-62f, 62f)) {
                    val across = box.left + side / 2 + x * scale
                    // Inside of the rim, which is 29 from the middle and 2 wide at most.
                    val rim = box.bottom - 29 * density - kotlin.math.sqrt((27 * density) * (27 * density) - (x * scale) * (x * scale))
                    val bar = box.top + side / 2 + scale * (134f + MotionFrameTest.BAR - 304f)
                    assertTrue(bar > rim + 2)
                    for (y in rim.toInt()..bar.toInt()) assertNotEquals("Its rope ends $y, between $rim and $bar", ground, image.getPixel(across.toInt(), y))
                }
                image.recycle()
            }
            house(390, 3600, kid = bat, theme = theme) {
                click("Settings")
                idle(600)
                val rows = shot(this, "perch_settings_$name")
                unhung(rows, 55, "our kinlings")
                rows.recycle()
                click("Archive")
                idle(900)
                val sheet = shot(this, "perch_archive_$name")
                unhung(sheet, 124, "saying goodbye")
                sheet.recycle()
            }
        }
    }

    /** New clothes are worth a dance, and then a turn in front of the mirror. Where nothing moves, nothing does. */
    @Test
    fun theWardrobeIsAPlaceToShowOff() {
        for ((species, motion) in listOf(Species.fox to Motion.LIVELY, Species.bat to Motion.LIVELY, Species.otter to Motion.STILL)) house(kid = living(species), motion = motion) {
            focus()
            home.panel = Panel.Clothes
            idle(1200)
            fun frames(ms: Long): Int {
                val before = frames.requested
                idle(ms)
                return frames.requested - before
            }
            click("Berry")
            idle(600)
            if (motion == Motion.LIVELY) {
                png("wardrobe_dance_$species")
                assertTrue("It dances", frames(1000) > 20)
                idle(2400)
                png("wardrobe_turn_$species")
                assertTrue("It goes on", frames(1000) > 20)
                focus(false)
            } else idle(1600)
            assertStill("a wardrobe for $motion")
        }
    }

    /** Somebody new says what it is before it has a name. */
    @Test
    fun whoeverMightMoveInShowsWhatItCanDo() {
        for ((species, motion) in listOf(Species.penguin to Motion.LIVELY, Species.froglet to Motion.LIVELY, Species.fox to Motion.STILL)) house(motion = motion) {
            focus()
            home.adopting = true
            idle(600)
            click(species.label())
            val before = frames.requested
            idle(2300)
            if (motion == Motion.LIVELY) {
                assertTrue(frames.requested - before > 40)
                png("adopt_show_$species")
                assertEquals(emptyList<String>(), cut())
            } else assertStill("adopting for $motion")
        }
    }

    /** Whoever is talked to listens, shows what came of it, and only then goes back to its own things. */
    @Test
    fun careComesFirst() = house(kid = living(Species.kitten), motion = Motion.LIVELY) {
        focus()
        idle(9000)
        home.thinking = true
        idle(300)
        assertEquals("Having a think", caption(Species.kitten))
        idle(5000)
        assertEquals("Having a think", caption(Species.kitten))
        home.thinking = false
        idle(300)
        assertEquals("All ears", caption(Species.kitten))
        idle(5200)
        assertFalse(caption(Species.kitten) in listOf("All ears", "Having a think"))
    }
}
