package dev.dyna.kinling

import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** By itself, as it takes a while: everybody spends a few minutes in all of the rooms. Where those are small is [HangoutPhoneFrameTest]. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HangoutFrameTest : TidyLooper() {
    /** And in a room: whatever it gets up to, its ears stay under the ceiling and it stays between the walls. */
    @Test
    fun hangingOutStaysInsideTheRoom() = staysInside(360, 230, listOf(Accessory.none))

    @Test
    fun hangingOutStaysInsideASplitScreen() = staysInside(366, 325)

    /** Tired is tired. Whoever lies down right by the wall is longer than it was, and still all there, with everything it wears. */
    @Test
    fun nobodySleepsInTheWall() {
        for ((wide, high) in listOf(320 to 300, 360 to 520)) {
            val frame = MotionFrameTest.Framed(wide, high)
            for (species in Species.entries) for (stage in Stage.entries.drop(1)) for (gear in GEARS) {
                val kid = Portrait(species, Coat.classic, stage, Mood.happy, Pose.sleep, gear)
                val art = KinlingArt(kid, Storybook)
                for (side in -1..1 step 2) for (depth in listOf(.2f, 1f)) {
                    val hangout = atTheWall(kid, side, depth, wide.toFloat(), high.toFloat())
                    // The change is over by then, and everybody breathes, dreams and swings at a pace of its own.
                    for (t in listOf(1.1f, 2.9f, 4.3f, 6.1f)) {
                        hangout.settle(t)
                        assertEquals(Pose.sleep, hangout.rig.pose)
                        frame.look("$species $stage $gear", if (hangout.rig.ground == Ground.PERCH) MotionFrameTest.EDGE else 0) {
                            art.draw(this, hangout.rig, hangout.x, hangout.y, hangout.size, t)
                        }
                    }
                }
            }
            frame.check()
        }
    }

    /** And it gets there in its own time, rather than all at once when it changes shape. Likewise when it wakes up. */
    @Test
    fun nobodyJumpsAwayFromTheWall() {
        for (species in Species.entries) for (stage in Stage.entries.drop(1)) for (side in -1..1 step 2) {
            val asleep = Portrait(species, Coat.classic, stage, Mood.happy, Pose.sleep, Accessory.explorer_pack)
            val hangout = atTheWall(asleep, side, 1f, 320f, 520f)
            var t = .15f
            var last = hangout.middle
            fun go(seconds: Float, what: String) {
                val until = t + seconds
                while (t < until) {
                    t += 1 / 60f
                    hangout.settle(t)
                    val step = abs(hangout.middle - last) / hangout.size
                    assertTrue("$species $stage jumps $step while it $what", step < 8f)
                    last = hangout.middle
                }
            }
            go(1f, "falls asleep")
            hangout.mind(Room.nursery, Daylight.Afternoon, asleep.copy(pose = Pose.idle), true)
            go(1f, "wakes up")
        }
    }

    /** Awake for a moment, right where the floor ends, and then it isn't any more. */
    private fun atTheWall(kid: Portrait, side: Int, depth: Float, wide: Float, high: Float): Hangout {
        val hangout = Hangout(kid.species, kid.stage, 3)
        hangout.mind(Room.nursery, Daylight.Afternoon, kid.copy(pose = Pose.idle), false)
        hangout.stage(wide, high, 12f, 38f)
        hangout.settle(0f)
        hangout.settle(.05f)
        hangout.director.begin(.05f, side * hangout.director.reach, depth)
        hangout.settle(.1f)
        hangout.mind(Room.nursery, Daylight.Afternoon, kid, false)
        hangout.settle(.15f)
        return hangout
    }

    internal companion object {
        val GEARS = listOf(Accessory.none, Accessory.explorer_pack, Accessory.star_beanie, Accessory.sleep_cap, Accessory.rain_hat, Accessory.cozy_scarf)
        val TOYS = listOf(Prop.BLOCKS, Prop.YARN, Prop.PEBBLE, Prop.BALL, Prop.DUCKY, Prop.FLUTTER, Prop.LEAF, Prop.BUG)

        /** Everybody at every size in two of the rooms, until each of them has been through all there is to do. */
        fun staysInside(wide: Int, high: Int, gears: List<Accessory> = GEARS) {
            // Two to a pixel, and half of one is still seen.
            val frame = MotionFrameTest.Framed(wide / 2, high / 2)
            val toys = mutableSetOf<Prop>()
            for (species in Species.entries) {
                val done = mutableSetOf<HangoutActivity>()
                for (stage in Stage.entries.drop(1)) for (k in 0..1) {
                    val room = Room.entries[(stage.ordinal + 2 * k + species.ordinal) % 4]
                    val gear = gears[(stage.ordinal + 4 * k + species.ordinal) % gears.size]
                    val kid = Portrait(species, Coat.classic, stage, Mood.happy, accessory = gear)
                    val art = KinlingArt(kid, Storybook)
                    val hangout = Hangout(species, stage, 3 + room.ordinal)
                    hangout.mind(room, Daylight.Afternoon, kid, false)
                    hangout.stage(wide.toFloat(), high.toFloat(), 12f, 38f)
                    var t = 0f
                    while (t < 150f) {
                        t += .37f
                        hangout.settle(t)
                        if (!hangout.director.travelling(t)) done += hangout.director.activity
                        toys += hangout.rig.prop
                        // A perch comes down from above, and is meant to.
                        frame.look("$species $stage $gear ${hangout.caption}, ${hangout.rig.form}", if (hangout.rig.ground == Ground.PERCH) MotionFrameTest.EDGE else 0) {
                            scale(.5f, .5f)
                            art.draw(this, hangout.rig, hangout.x, hangout.y, hangout.size, t)
                        }
                    }
                }
                assertEquals("$species tries everything", HangoutActivity.entries.toSet(), done)
            }
            assertTrue("There's a toy nobody has found: $toys", toys.containsAll(TOYS))
            frame.check()
        }
    }
}
