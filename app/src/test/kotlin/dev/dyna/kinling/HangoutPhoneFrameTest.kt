package dev.dyna.kinling

import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** On a telephone there's hardly more floor than kid, so everything it plays with and all it wears is close to a wall. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HangoutPhoneFrameTest : TidyLooper() {
    @Test
    fun hangingOutStaysInsideASmallRoom() = HangoutFrameTest.staysInside(320, 300)

    /** All there is to play with, as far to the side as anybody ever goes, for all of a round and while it comes and goes. */
    @Test
    fun noToyReachesThroughAWall() {
        val wide = 320
        val high = 520
        val unit = wide / 340f
        // Two to a pixel, and half of one is still seen.
        val frame = MotionFrameTest.Framed(wide / 2, high / 2)
        for (species in Species.entries) for (stage in Stage.entries.drop(1)) for (room in Room.entries) for (pick in 0..2) {
            val motion = SpeciesMotion(species, stage)
            val gear = HangoutFrameTest.GEARS[(species.ordinal + stage.ordinal) % HangoutFrameTest.GEARS.size]
            val toy = motion.toy(room, pick)
            if (pick > 0 && (0 until pick).any { motion.toy(room, it) == toy } || Room.entries.any { it < room && motion.toy(it, pick) == toy }) continue
            val kid = Portrait(species, Coat.classic, stage, Mood.happy, accessory = gear)
            val art = KinlingArt(kid, Storybook)
            val silhouette = Silhouette(species, stage, gear)
            val rig = Rig()
            for (side in -1..1) for (i in 0 until 30) {
                val u = i / 30f
                motion.fresh(rig, Mood.happy, 4 * u)
                motion.play(rig, toy, u, 0, 4 * u)
                val x = wide / 2f + side * 54f * unit
                silhouette.keep(rig, (2f - x) / unit, (wide - 2f - x) / unit, -60f, 338f)
                frame.look("$species $stage $gear $toy") {
                    scale(.5f, .5f)
                    art.draw(this, rig, x, 440f, unit, 4 * u)
                }
            }
        }
        frame.check()
    }

    /** A wall is something to lean away from in good time: nobody is ever shoved, whatever appears in its paws or is gone again. */
    @Test
    fun nobodyIsShovedAwayFromTheWall() {
        val shoved = sortedMapOf<String, Float>()
        for ((wide, high) in listOf(320f to 300f, 360f to 520f, 366f to 325f)) for (species in Species.entries) for (stage in Stage.entries.drop(1)) for (room in Room.entries) {
            val kid = Portrait(species, Coat.classic, stage, Mood.happy, accessory = HangoutFrameTest.GEARS[(stage.ordinal + room.ordinal) % HangoutFrameTest.GEARS.size])
            val hangout = Hangout(species, stage, 3 + room.ordinal)
            hangout.mind(room, Daylight.Afternoon, kid, false)
            hangout.stage(wide, high, 12f, 38f)
            hangout.settle(0f)
            var t = 0f
            var nudge = hangout.nudge
            var middle = hangout.middle
            while (t < 150f) {
                t += 1 / 60f
                hangout.settle(t)
                // Somersaults are a matter of their own.
                val shove = !(hangout.director.activity == HangoutActivity.WANDER && hangout.director.quirky && !hangout.director.travelling(t))
                // Whoever walks into a wall stops there, and whoever walks away from it is no longer held: neither is a shove.
                val step = minOf(abs(hangout.nudge - nudge), abs(hangout.middle - middle) / hangout.size)
                if (shove && step > 12f) shoved.merge("$species $stage, ${hangout.caption}", step, ::maxOf)
                nudge = hangout.nudge
                middle = hangout.middle
            }
        }
        assertEquals("", shoved.entries.joinToString("\n") { "${it.key} by ${it.value}" })
    }
}
