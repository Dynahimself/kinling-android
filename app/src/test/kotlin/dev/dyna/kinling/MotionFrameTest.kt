package dev.dyna.kinling

import android.graphics.*
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import kotlin.math.max
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Nobody is cut off, in a picture frame or in a room, whatever it is doing there. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MotionFrameTest : TidyLooper() {
    /** A picture with a margin all around it, and only the margin is ever read. */
    internal class Framed(val wide: Int, val high: Int) {
        private val image = Bitmap.createBitmap(wide + 2 * EDGE, high + 2 * EDGE, Bitmap.Config.ARGB_8888)
        private val canvas = Canvas(image)
        private val pixels = IntArray(image.width * EDGE)
        private val sides = IntArray(EDGE * high)
        val escaped = sortedMapOf<String, Int>()

        /** What [draw] paints may not come further than [air] over the top, nor anywhere over the other edges. */
        fun look(who: String, air: Int = 0, draw: Canvas.() -> Unit) {
            image.eraseColor(0)
            canvas.save()
            canvas.translate(EDGE.toFloat(), EDGE.toFloat())
            canvas.draw()
            canvas.restore()
            image.getPixels(pixels, 0, image.width, 0, 0, image.width, EDGE)
            note(who, "top", EDGE - air - ((0 until image.width * (EDGE - air)).firstOrNull { seen(pixels[it]) } ?: return bottom(who)) / image.width)
            bottom(who)
        }

        private fun bottom(who: String) {
            image.getPixels(pixels, 0, image.width, 0, EDGE + high, image.width, EDGE)
            note(who, "bottom", (pixels.indexOfLast(::seen) + image.width) / image.width)
            image.getPixels(sides, 0, EDGE, 0, EDGE, EDGE, high)
            note(who, "left", sides.indices.maxOf { if (seen(sides[it])) EDGE - it % EDGE else 0 })
            image.getPixels(sides, 0, EDGE, EDGE + wide, EDGE, EDGE, high)
            note(who, "right", sides.indices.maxOf { if (seen(sides[it])) it % EDGE + 1 else 0 })
        }

        private fun seen(pixel: Int) = pixel ushr 24 > 40

        private fun note(who: String, where: String, far: Int) {
            if (far > 0) escaped.merge("$who, $where", far, ::max)
        }

        fun check() {
            image.recycle()
            assertEquals("", escaped.entries.joinToString("\n") { "${it.key} by ${it.value}" })
        }
    }

    /** Everything a kid can do in a picture, at every size, with and without a hat. */
    @Test
    fun everyActStaysInsideItsPicture() {
        // Two units to a pixel, and half a unit is still seen.
        val frame = Framed(170, 170)
        val hats = listOf(Accessory.none, Accessory.star_beanie, Accessory.leaf_crown)
        for (species in Species.entries) for (stage in Stage.entries) for (act in Act.entries) {
            val poses = if (act == Act.POSE) Pose.entries - Pose.sleep else listOf(Pose.idle)
            val arts = poses.flatMap { pose -> hats.map { pose to KinlingArt(Portrait(species, Coat.classic, stage, Mood.happy, pose, it), Storybook) } }
            for (i in 0 until if (act == Act.SHOW || act == Act.ROAM || act == Act.POSE) 108 else 60) {
                val (pose, art) = arts[i % arts.size]
                art.look(if (i % 2 == 0) -.9f else .9f, -.8f)
                // Roaming is for rooms, which have some air under the ceiling.
                frame.look("$species $stage $act ${if (act == Act.POSE) pose else ""}", if (act == Act.ROAM) 18 else 0) { art.draw(this, 170f, 170f, .1f + i * .0871f, act = act) }
            }
        }
        frame.check()
    }

    /** A home screen and a notification show one moment of anything a server may send, in anything there is to wear. */
    @Test
    fun everyStillPictureStaysInsideItsFrame() {
        val frame = Framed(170, 170)
        for (species in Species.entries) for (stage in Stage.entries) for (pose in Pose.entries - Pose.sleep) for (gear in Accessory.entries)
            frame.look("$species $stage $pose in $gear") { KinlingArt(Portrait(species, Coat.classic, stage, Mood.happy, pose, gear), Storybook).signature(this, 170f, 170f) }
        frame.check()
    }

    /** Applause is for whoever is awake to hear it. Nobody grows or shrinks in its sleep because of that. */
    @Test
    fun nobodyIsResizedInItsSleep() {
        fun picture(species: Species, stage: Stage, act: Act, time: Float): IntArray {
            val image = Bitmap.createBitmap(170, 170, Bitmap.Config.ARGB_8888)
            KinlingArt(Portrait(species, Coat.classic, stage, Mood.happy, Pose.sleep), Storybook).draw(Canvas(image), 170f, 170f, time, act = act)
            return IntArray(170 * 170).also { image.getPixels(it, 0, 170, 0, 0, 170, 170); image.recycle() }
        }
        for (species in Species.entries) for (stage in Stage.entries.drop(1)) for (time in listOf(0f, 1.9f))
            assertArrayEquals("$species $stage at $time", picture(species, stage, Act.CHEER, time), picture(species, stage, Act.SHOW, time))
    }

    /** Whoever might move in shows all it can do on a card that is hardly wider than it is high, or a good deal wider. */
    @Test
    fun whoeverRoamsStaysOnItsCard() {
        for ((wide, high) in listOf(344 to 329, 344 to 276, 360 to 140)) {
            // Two to a pixel, and half of one is still seen.
            val frame = Framed(wide / 2, (high + 1) / 2)
            for (species in Species.entries) for (stage in Stage.entries) {
                val arts = listOf(Accessory.none, Accessory.explorer_pack).map { KinlingArt(Portrait(species, Coat.classic, stage, accessory = it), Storybook) }
                val most = if (species == Species.snake || species == Species.penguin) 180 else 120
                for (i in 0 until most) frame.look("$species $stage on $wide x $high", EDGE) {
                    arts[i % 2].draw(this, wide / 2f, high / 2f, .1f + i * 10f / most, act = Act.ROAM)
                }
            }
            frame.check()
        }
    }

    /** Walls are for whoever gets to them. In a wide room a penguin slides as far as it ever did. */
    @Test
    fun aWideRoomIsNotMadeSmaller() {
        fun ends(wide: Int): Pair<Int, Int> {
            val image = Bitmap.createBitmap(wide, 170, Bitmap.Config.ARGB_8888)
            val art = KinlingArt(Portrait(Species.penguin, Coat.classic, Stage.toddler), Storybook)
            var left = wide
            var right = 0
            val row = IntArray(wide * 170)
            for (i in 0 until 110) {
                image.eraseColor(0)
                art.draw(Canvas(image), wide.toFloat(), 170f, .1f + i * .09f, act = Act.ROAM)
                image.getPixels(row, 0, wide, 0, 0, wide, 170)
                for (k in row.indices) if (row[k] ushr 24 > 128) {
                    left = minOf(left, k % wide)
                    right = max(right, k % wide)
                }
            }
            image.recycle()
            return wide / 2 - left to right - wide / 2
        }
        val (left, right) = ends(400)
        assertTrue("It needs $left and $right", left > 105 && right > 105)
        assertEquals(left to right, ends(800))
    }

    /** A window on its way open or shut may have no width or no height for a moment. */
    @Test
    fun nobodyGetsLostInAPictureOfNoSize() {
        val image = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        var strokes = 0
        /** Nothing may even be tried in there: whatever is divided by no size at all is nowhere. */
        val canvas = object : Canvas(image) {
            override fun scale(x: Float, y: Float) { strokes++; super.scale(x, y) }
            override fun drawPath(path: Path, paint: Paint) { strokes++; super.drawPath(path, paint) }
            override fun drawOval(l: Float, t: Float, r: Float, b: Float, paint: Paint) { strokes++; super.drawOval(l, t, r, b, paint) }
            override fun drawLine(x: Float, y: Float, xx: Float, yy: Float, paint: Paint) { strokes++; super.drawLine(x, y, xx, yy, paint) }
        }
        var wasted = 0
        for (species in Species.entries) for (stage in Stage.entries) for (pose in listOf(Pose.idle, Pose.sleep)) {
            strokes = 0
            val art = KinlingArt(Portrait(species, Coat.classic, stage, Mood.happy, pose), Storybook)
            fun sane(what: String) = art.rig.run {
                val numbers = joints.toList() + listOf(x, lift, wide, tall, lean, roll, headX, headY, propX, propY, propSize, reach)
                assertTrue("$species $stage $pose, $what: $numbers", numbers.all { it.isFinite() })
            }
            for ((wide, high) in listOf(0f to 0f, 300f to 0f, 0f to 300f)) {
                for (act in Act.entries) for (time in listOf(0f, .31f, 1.9f, 2.7f, 3.4f)) {
                    art.draw(canvas, wide, high, time, act = act)
                    sane("$act on $wide x $high")
                }
                art.signature(canvas, wide, high)
                sane("signature on $wide x $high")
            }
            art.draw(canvas, Rig(), 0f, 0f, 0f, 1f)
            wasted += strokes
            val pixels = IntArray(64).also { image.getPixels(it, 0, 8, 0, 0, 8, 8) }
            assertTrue("$species $stage $pose leaves something behind", pixels.all { it == 0 })
            // And there it is again.
            strokes = 0
            art.draw(canvas, 8f, 8f, .31f, act = Act.ROAM)
            sane("8 x 8")
            assertTrue("$species $stage $pose is gone", strokes > 0)
            image.eraseColor(0)
        }
        assertEquals("Somebody paints where there is no picture", 0, wasted)
        image.recycle()
    }

    // -- Hanging from the ceiling -----------------------------------------------------------------

    /** In a frame of any shape the ropes go all the way up, and no further. */
    @Test
    fun aPerchHangsFromTheTopOfItsPicture() {
        for (stage in Stage.entries.drop(1)) for ((wide, high) in listOf(680 to 680, 680 to 900, 900 to 680)) for (closeUp in listOf(false, true)) for (act in listOf(Act.POSE, Act.SHOW, Act.ROAM)) for (above in listOf(0, 90)) for (time in listOf(0f, 1.9f)) {
            // From nearby the bar itself is at the top.
            if (closeUp && above == 0) continue
            val image = Bitmap.createBitmap(wide, high + 200, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(image)
            canvas.translate(0f, 200f)
            KinlingArt(Portrait(Species.bat, Coat.classic, stage, Mood.happy, Pose.sleep), Storybook).draw(canvas, wide.toFloat(), high.toFloat(), time, closeUp, act, above.toFloat())
            val scale = minOf(wide, high) / if (closeUp) 260f else 340f
            val bar = 200 + high / 2 + scale * ((if (closeUp) 163f else 134f) + BAR - 304f)
            val who = "$stage $act on $wide x $high${if (closeUp) " from nearby" else ""} at $time"
            assertEquals(who, emptyList<String>(), image.ropes(wide / 2f, 62f * scale, 200 - above, bar.toInt()))
            // Nothing of them is left over outside.
            val over = IntArray(wide * (200 - above)).also { image.getPixels(it, 0, wide, 0, 0, wide, 200 - above) }
            assertTrue("$who goes through the ceiling", over.all { it == 0 })
            image.recycle()
        }
    }

    /** The home screen cuts its pictures in all kinds of shapes, and a bat sleeps in every one. */
    @Test
    fun aPerchHangsFromTheTopOfItsWidget() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        for (stage in Stage.entries.drop(1)) for ((wide, high) in listOf(250 to 160, 160 to 320, 160 to 160, 360 to 190, 320 to 110)) {
            // A short name, so its tag isn't in front of a rope.
            val kid = mochi.copy(name = "M", species = Species.bat, stage = stage, pose = Pose.sleep, mood = Mood.happy, equippedAccessory = Accessory.none)
            val image = dev.dyna.kinling.widget.WidgetRenderer.render(app, kid.snapshot("2026-12-28T10:00:00Z"), Theme.STORYBOOK, 4 * wide, 4 * high, Daylight.Morning)
            val unit = minOf(4 * wide / 155f, 4 * high / 160f)
            val w = 4 * wide / unit
            val h = 4 * high / unit
            val across = w >= 1.5f * h
            val frame = if (across) minOf(.49f * w, 1.15f * h) to h - 6f else w to minOf(w, .64f * h)
            // A high picture keeps its kid just above the bubble.
            val bubble = maxOf(.66f * h, h - 74)
            val air = if (across) 0f else bubble - 5 - .9f * frame.second - .28f * (bubble - .66f * h)
            val scale = unit * minOf(frame.first, frame.second) / 340f
            val bar = unit * (air + frame.second / 2) + scale * (134f + BAR - 304f)
            assertEquals("$stage on $wide x $high", emptyList<String>(), image.ropes(unit * frame.first / 2, 62f * scale, 0, bar.toInt()))
            if (stage == Stage.toddler) image.save("widget_perch_${wide}_$high") else image.recycle()
        }
    }

    internal companion object {
        const val EDGE = 24
        /** Just above the bar of a perch, in a portrait. */
        const val BAR = 9f

        /** Where the ropes of a perch aren't, [out] to either side of [middle] and in every row between [from] and [to]. */
        fun Bitmap.ropes(middle: Float, out: Float, from: Int, to: Int): List<String> {
            assertTrue("There is no room for a rope between $from and $to", to > from + 3)
            return listOf("left" to middle - out, "right" to middle + out).mapNotNull { (side, x) ->
                val gaps = (from until to).filter { y -> (x.toInt() - 1..x.toInt() + 1).none { getPixel(it, y) == Pigment.toast } }
                if (gaps.isEmpty()) null else "$side: ${gaps.size} of ${to - from} rows from ${gaps.first()}"
            }
        }
    }
}
