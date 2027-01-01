package dev.dyna.kinling

import android.graphics.*
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** The four rooms as they breathe: what moves, what a tap does, and what a frame costs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LivingRoomsTest : TidyLooper() {
    private val w = 510
    private val h = 378

    private fun Canvas.scene(room: Room, light: Daylight, p: Palette, weather: SpaceWeather, t: Float, impulse: RoomImpulse? = null, kid: Portrait? = null,
        width: Float = w.toFloat(), height: Float = h.toFloat(), decor: RoomDecor = RoomDecor.classic(room)) {
        val art = RoomArt(room, light, p, weather, decor)
        art.draw(this, width, height, t, impulse)
        if (kid != null) {
            // As the nursery lays them out: the kid in the middle, and the nearest weather before it.
            save()
            translate(0f, height * .06f + 9f)
            KinlingArt(kid, p).draw(this, width, height * .88f - 18f, t)
            restore()
        }
        if (art.closer) art.drawNear(this, width, height, t, impulse)
    }

    private fun frame(room: Room, light: Daylight, weather: SpaceWeather, t: Float, theme: Theme = Theme.STORYBOOK, impulse: RoomImpulse? = null,
        decor: RoomDecor = RoomDecor.classic(room)): IntArray {
        val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(image).scene(room, light, theme.palette(), weather, t, impulse, decor = decor)
        return IntArray(w * h).also {
            image.getPixels(it, 0, w, 0, 0, w, h)
            image.recycle()
        }
    }

    /** The share of a part of the picture that isn't what it was. In the room's own units, like everything in it. */
    private fun changed(a: IntArray, b: IntArray, left: Float = -36f, top: Float = 0f, right: Float = 636f, bottom: Float = 450f): Float {
        val scale = h / 450f
        fun px(x: Float) = ((x - 300) * scale + w / 2f).toInt().coerceIn(0, w - 1)
        fun py(y: Float) = (y * scale).toInt().coerceIn(0, h - 1)
        var all = 0
        var moved = 0
        for (y in py(top)..py(bottom)) for (x in px(left)..px(right)) {
            all++
            val one = a[y * w + x]
            val two = b[y * w + x]
            if (abs((one shr 16 and 255) - (two shr 16 and 255)) + abs((one shr 8 and 255) - (two shr 8 and 255)) + abs((one and 255) - (two and 255)) > 24) moved++
        }
        return moved / all.toFloat()
    }

    private fun kid(i: Int) = Portrait(Species.entries[i % Species.entries.size], Coat.entries[i % Coat.entries.size], pose = if (i % 3 == 0) Pose.wave else Pose.idle)

    private fun sheet(name: String, theme: Theme, light: (Int) -> Daylight) = grid(name, 4, 4, 510, 422, page = theme.palette()) { i ->
        val room = Room.entries[i % 4]
        val weather = SpaceWeather.entries[i / 4]
        val time = light(i)
        scene(room, time, theme.palette(), weather, 7.3f + i * 1.7f, kid = kid(i))
        "${room.name} · ${weather.name.lowercase()} · ${time.name}"
    }

    @Test
    fun brightRoomsInEveryWeather() {
        sheet("living_rooms_storybook_day", Theme.STORYBOOK) { Daylight.entries[i2(it)] }
        sheet("living_rooms_storybook_late", Theme.STORYBOOK) { Daylight.entries[2 + i2(it)] }
    }

    private fun i2(i: Int) = (i + i / 4) % 2

    @Test
    fun darkRoomsInEveryWeather() {
        sheet("living_rooms_mocha", Theme.CATPPUCCIN_MOCHA) { Daylight.entries[(it + it / 4) % 4] }
        sheet("living_rooms_starlight", Theme.STARLIGHT_BERRY) { Daylight.entries[(it + it / 4 + 2) % 4] }
    }

    /** Large enough to see every leaf. One weather per room, and another theme every time. */
    @Test
    fun roomsUpClose() {
        fun close(name: String, theme: Theme, shots: List<Triple<Room, SpaceWeather, Daylight>>) = grid(name, 2, shots.size / 2, 900, 719, page = theme.palette()) { i ->
            val (room, weather, light) = shots[i]
            scene(room, light, theme.palette(), weather, 4.1f + i * 2.3f, kid = kid(i + 4), width = 900f, height = 675f)
            "${room.name} · ${weather.name.lowercase()} · ${light.name}"
        }
        close("living_rooms_close_day", Theme.STORYBOOK, listOf(
            Triple(Room.nursery, SpaceWeather.PETALS, Daylight.Morning), Triple(Room.kitchen, SpaceWeather.RAINY, Daylight.Afternoon),
            Triple(Room.backyard, SpaceWeather.BREEZY, Daylight.Morning), Triple(Room.backyard, SpaceWeather.SNOWY, Daylight.Afternoon),
        ))
        close("living_rooms_close_dark", Theme.CATPPUCCIN_MOCHA, listOf(
            Triple(Room.bath, SpaceWeather.SNOWY, Daylight.Night), Triple(Room.kitchen, SpaceWeather.BREEZY, Daylight.Evening),
            Triple(Room.backyard, SpaceWeather.PETALS, Daylight.Night), Triple(Room.backyard, SpaceWeather.SNOWY, Daylight.Night),
        ))
        close("living_rooms_close_cottage", Theme.COTTAGE, listOf(
            Triple(Room.nursery, SpaceWeather.BREEZY, Daylight.Afternoon), Triple(Room.kitchen, SpaceWeather.SNOWY, Daylight.Evening),
            Triple(Room.bath, SpaceWeather.PETALS, Daylight.Night), Triple(Room.backyard, SpaceWeather.RAINY, Daylight.Afternoon),
        ))
    }

    // -- What moves ---------------------------------------------------------------------------

    /** A part of a room, and how much of it has to be somewhere else a moment later. */
    private class Spot(val name: String, val room: Room, val left: Float, val top: Float, val right: Float, val bottom: Float, val least: Float,
        val light: Daylight = Daylight.Morning, val weather: SpaceWeather = SpaceWeather.BREEZY)

    private val spots = listOf(
        Spot("left curtain", Room.nursery, 120f, 20f, 205f, 215f, .03f),
        Spot("right curtain", Room.nursery, 395f, 20f, 480f, 215f, .03f),
        Spot("bunting", Room.nursery, -30f, 20f, 110f, 90f, .03f),
        Spot("fairy lights", Room.nursery, -30f, 20f, 110f, 90f, .05f, Daylight.Night),
        Spot("pendulum", Room.nursery, 505f, 158f, 541f, 190f, .05f),
        Spot("potted plant", Room.nursery, 530f, 230f, 630f, 300f, .02f),
        Spot("dust in the sun", Room.nursery, 0f, 230f, 180f, 420f, .004f),
        Spot("stars in the window", Room.nursery, 205f, 42f, 395f, 120f, .004f, Daylight.Night),
        Spot("teapot steam", Room.kitchen, 385f, 20f, 450f, 104f, .05f),
        Spot("herbs", Room.kitchen, 50f, 240f, 175f, 310f, .02f),
        Spot("light under the shelves", Room.kitchen, 440f, 82f, 600f, 130f, .01f, Daylight.Night),
        Spot("duck", Room.bath, 45f, 125f, 155f, 212f, .03f),
        Spot("foam and water", Room.bath, 430f, 196f, 630f, 222f, .02f),
        Spot("bubbles", Room.bath, 405f, 20f, 600f, 190f, .01f),
        Spot("candles", Room.bath, 0f, 5f, 110f, 50f, .03f, Daylight.Night),
        Spot("tree", Room.backyard, -30f, 0f, 190f, 130f, .03f),
        Spot("meadow", Room.backyard, -30f, 255f, 110f, 440f, .02f),
        Spot("clouds and sun", Room.backyard, 190f, 20f, 420f, 110f, .01f),
        Spot("lanterns", Room.backyard, 110f, 60f, 490f, 130f, .02f, Daylight.Night),
        Spot("rings on a puddle", Room.backyard, 318f, 405f, 430f, 444f, .03f, Daylight.Morning, SpaceWeather.RAINY),
        Spot("fireflies", Room.backyard, 20f, 120f, 190f, 400f, .01f, Daylight.Night, SpaceWeather.PETALS),
        Spot("petals", Room.backyard, 0f, 140f, 600f, 440f, .01f, Daylight.Afternoon, SpaceWeather.PETALS),
        Spot("snow", Room.backyard, 0f, 140f, 600f, 440f, .01f, Daylight.Afternoon, SpaceWeather.SNOWY),
        Spot("rain on the glass", Room.kitchen, 205f, 42f, 395f, 196f, .02f, Daylight.Afternoon, SpaceWeather.RAINY),
        Spot("snow past the glass", Room.bath, 205f, 42f, 395f, 196f, .01f, Daylight.Afternoon, SpaceWeather.SNOWY),
        Spot("petals past the glass", Room.nursery, 205f, 42f, 395f, 196f, .01f, Daylight.Afternoon, SpaceWeather.PETALS),
    )

    @Test
    fun everythingThatShouldMoveDoes() {
        val lazy = spots.mapNotNull { s ->
            val share = changed(frame(s.room, s.light, s.weather, 5f), frame(s.room, s.light, s.weather, 5.9f), s.left, s.top, s.right, s.bottom)
            println("${s.room} ${s.name}: %.3f".format(share))
            "${s.name} only moved $share".takeIf { share < s.least }
        }
        assertEquals(emptyList<String>(), lazy)
    }

    /** In any of the 13 themes, at any time of day and in any weather, a second later is another picture. */
    @Test
    fun noRoomIsEverAPainting() {
        var i = 0
        for (theme in Theme.entries) for (room in Room.entries) {
            val light = Daylight.entries[i % 4]
            val weather = SpaceWeather.entries[(i / 4 + i) % 4]
            i++
            val share = changed(frame(room, light, weather, 3f, theme), frame(room, light, weather, 4f, theme))
            assertTrue("$theme $room $light $weather moved $share", share > .006f)
        }
    }

    /** What stands still does: the floor in the middle, where nothing has any business moving, is the same to the last pixel. */
    @Test
    fun furnitureKeepsStill() {
        for ((room, left, top, right, bottom) in listOf(
            listOf(Room.nursery, 10f, 400f, 90f, 440f), listOf(Room.kitchen, 430f, 320f, 590f, 440f), listOf(Room.bath, 180f, 250f, 420f, 300f))) {
            val a = frame(room as Room, Daylight.Night, SpaceWeather.BREEZY, 2f)
            val b = frame(room, Daylight.Night, SpaceWeather.BREEZY, 9f)
            assertEquals("$room", 0f, changed(a, b, left as Float, top as Float, right as Float, bottom as Float), 0f)
        }
    }

    @Test
    fun theSameMomentAlwaysLooksTheSame() {
        for (room in Room.entries) for (weather in SpaceWeather.entries) {
            val light = Daylight.entries[(room.ordinal + weather.ordinal) % 4]
            assertArrayEquals("$room $weather", frame(room, light, weather, 6.4f), frame(room, light, weather, 6.4f))
        }
    }

    @Test
    fun everyWeatherIsAnotherPicture() {
        for (room in Room.entries) for (light in Daylight.entries) {
            val all = SpaceWeather.entries.map { frame(room, light, it, 4f) }
            for (a in all.indices) for (b in 0 until a) {
                val share = changed(all[a], all[b])
                assertTrue("$room $light ${SpaceWeather.entries[a]} and ${SpaceWeather.entries[b]} differ by $share", share > if (room == Room.backyard) .12f else .02f)
            }
        }
    }

    /** Sunbeams fall through the glass. They used to lie on it, and every fine day was a grey one. */
    @Test
    fun theDaySkyKeepsItsColour() {
        for (light in listOf(Daylight.Morning, Daylight.Afternoon)) for (weather in SpaceWeather.entries) {
            val scene = frame(Room.nursery, light, weather, 5f)
            val scale = h / 450f
            val sum = IntArray(3)
            for (x in 212..290) for (y in 42..62) {
                val pixel = scene[(y * scale).toInt() * w + ((x - 300) * scale + w / 2f).toInt()]
                for (i in 0..2) sum[i] += pixel shr (16 - 8 * i) and 255
            }
            val spread = (sum.max() - sum.min()) / (79 * 21)
            println("$light $weather sky ${sum.map { it / (79 * 21) }}")
            assertTrue("$light $weather is grey: $spread", spread >= 30)
        }
    }

    /** The walls come from one bitmap for as long as nothing about them changes. */
    @Test
    fun wallsArePaintedOnce() {
        val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (room in Room.entries) {
            val art = RoomArt(room, Daylight.Evening, Storybook, SpaceWeather.RAINY)
            val impulse = RoomImpulse()
            repeat(40) {
                if (it == 10) impulse.tap(RoomProp.within(room).first())
                art.draw(Canvas(image), w.toFloat(), h.toFloat(), it * .1f, impulse)
            }
            assertEquals("$room", 1, art.painted)
            art.draw(Canvas(image), w * .5f, h * .5f, 4f)
            assertEquals("$room in a smaller window", 2, art.painted)
        }
        image.recycle()
    }

    /** A widget's canvas enlarges what it is given. It gets the picture itself, not a blown-up bitmap, and the same one. */
    @Test
    fun aScaledCanvasIsPaintedStraight() {
        for (room in Room.entries) {
            val art = RoomArt(room, Daylight.Night, Storybook, SpaceWeather.SNOWY)
            val scaled = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Canvas(scaled).apply { scale(2f, 2f) }.let { art.draw(it, w / 2f, h / 2f) }
            assertEquals(0, art.painted)
            val flat = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            art.draw(Canvas(flat), w.toFloat(), h.toFloat())
            assertEquals(1, art.painted)
            val a = IntArray(w * h).also { scaled.getPixels(it, 0, w, 0, 0, w, h) }
            val b = IntArray(w * h).also { flat.getPixels(it, 0, w, 0, 0, w, h) }
            assertTrue("$room", changed(a, b) < .01f)
        }
    }

    // -- What a frame costs -------------------------------------------------------------------

    @Test
    fun livingFramesAllocateNothing() {
        val threads = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val me = Thread.currentThread().threadId()
        val image = Bitmap.createBitmap(300, 222, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        for (room in Room.entries) for (weather in SpaceWeather.entries) {
            // Lit rooms have the most going on, and the day has the sunbeams and the butterfly.
            val light = if ((room.ordinal + weather.ordinal) % 2 == 0) Daylight.Night else Daylight.Morning
            for (p in listOf(Storybook, Theme.COTTAGE.palette()).take(if (weather == SpaceWeather.BREEZY) 2 else 1)) {
                val art = RoomArt(room, light, p, weather)
                val impulse = RoomImpulse()
                fun look(t: Float) {
                    art.draw(canvas, 300f, 222f, t, impulse)
                    art.drawNear(canvas, 300f, 222f, t)
                }
                // Once around everything that comes and goes, so every path is parsed and every branch has run.
                var t = 0f
                repeat(150) {
                    if (it % 12 == 0) impulse.tap(RoomProp.within(room)[it / 12 % RoomProp.within(room).size])
                    look(t)
                    t += .11f
                }
                val spent = LongArray(160)
                for (i in spent.indices) {
                    if (i % 40 == 0) impulse.tap(RoomProp.within(room)[i / 40 % RoomProp.within(room).size])
                    val before = threads.getThreadAllocatedBytes(me)
                    look(t)
                    spent[i] = threads.getThreadAllocatedBytes(me) - before
                    t += .07f
                }
                spent.sort()
                println("$room $weather $light ${p.roomStyle} median ${spent[80]} p90 ${spent[144]} most ${spent[159]} mean ${spent.average()}")
                assertEquals("$room $weather allocates while it lives", 0L, spent[80])
                assertTrue("$room $weather averages ${spent.average()} bytes a frame", spent.average() < 64)
            }
        }
        image.recycle()
    }

    /** Everything a frame sends to the screen. Curves are counted apart: a phone has to work out their edges every time. */
    private class Counter(image: Bitmap) : Canvas(image) {
        var curves = 0
        var simple = 0

        override fun drawPath(path: Path, paint: Paint) { curves++; super.drawPath(path, paint) }
        override fun drawArc(l: Float, t: Float, r: Float, b: Float, from: Float, sweep: Float, middle: Boolean, paint: Paint) { curves++; super.drawArc(l, t, r, b, from, sweep, middle, paint) }
        override fun drawOval(l: Float, t: Float, r: Float, b: Float, paint: Paint) { simple++; super.drawOval(l, t, r, b, paint) }
        override fun drawRoundRect(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float, paint: Paint) { simple++; super.drawRoundRect(l, t, r, b, rx, ry, paint) }
        override fun drawLine(x: Float, y: Float, xx: Float, yy: Float, paint: Paint) { simple++; super.drawLine(x, y, xx, yy, paint) }
        override fun drawBitmap(bitmap: Bitmap, left: Float, top: Float, paint: Paint?) { simple++; super.drawBitmap(bitmap, left, top, paint) }
    }

    @Test
    fun aFrameStaysLight() {
        val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val heavy = mutableListOf<String>()
        for (room in Room.entries) for (weather in SpaceWeather.entries) for (light in listOf(Daylight.Morning, Daylight.Night)) {
            val art = RoomArt(room, light, Storybook, weather)
            art.draw(Canvas(image), w.toFloat(), h.toFloat())
            var curves = 0
            var simple = 0
            for (i in 0..20) Counter(image).let {
                art.draw(it, w.toFloat(), h.toFloat(), i * .53f)
                art.drawNear(it, w.toFloat(), h.toFloat(), i * .53f)
                curves = maxOf(curves, it.curves)
                simple = maxOf(simple, it.simple)
            }
            println("$room $weather $light at most $curves curves and $simple others")
            if (curves > 300 || simple > 300) heavy += "$room $weather $light: $curves, $simple"
        }
        assertEquals(emptyList<String>(), heavy)
        image.recycle()
    }

    /** Three in every half minute or so, over the yard and behind the window, and never through clouds of rain or snow. */
    @Test
    fun aShootingStarCrossesTheNight() {
        // Only the open sky it crosses, left of the moon and above the lanterns, which have a flicker of their own.
        fun bright(room: Room, t: Float): Int {
            val scene = frame(room, Daylight.Night, SpaceWeather.BREEZY, t)
            val scale = h / 450f
            val (left, right) = if (room == Room.backyard) 236 to 326 else 204 to 294
            val (top, bottom) = if (room == Room.backyard) 2 to 52 else 42 to 96
            var found = 0
            for (y in (top * scale).toInt()..(bottom * scale).toInt()) for (x in ((left - 300) * scale + w / 2f).toInt()..((right - 300) * scale + w / 2f).toInt())
                scene[y * w + x].let { if ((it shr 16 and 255) > 200 && (it shr 8 and 255) > 200 && (it and 255) > 200) found++ }
            return found
        }
        grid("living_rooms_shooting_star", 4, 2, 510, 422) { i ->
            val t = listOf(3.6f, 3.8f, 4f, 4.25f)[i % 4]
            scene(if (i < 4) Room.nursery else Room.backyard, Daylight.Night, if (i < 4) Storybook else Theme.CATPPUCCIN_MOCHA.palette(), SpaceWeather.BREEZY, t)
            "%.2f s".format(t)
        }
        for (room in listOf(Room.nursery, Room.backyard)) {
            val during = bright(room, 3.95f)
            val after = bright(room, 4.75f)
            println("$room: $during bright pixels with a star, $after without")
            assertTrue("$room has no shooting star: $during, $after", during > after + 12)
        }
    }

    // -- What a tap does ----------------------------------------------------------------------

    /** What has to stand in the corner for a prop to be there at all. */
    private fun RoomProp.toy() = RoomToy.entries.find { it.prop == this } ?: RoomToy.CLASSIC

    private fun RoomProp.decor(room: Room) = RoomDecor.classic(room).copy(toy = toy())

    /** A room for each of them. What a family brings itself can stand in any, so it gets to see them all. */
    private val homes = RoomProp.entries.associateWith { prop ->
        if (prop.toy() == RoomToy.CLASSIC) Room.entries.first { prop in RoomProp.within(it) } else Room.entries[prop.ordinal % 4]
    }

    @Test
    fun everyPropAnswersATapAndForgetsIt() {
        for ((prop, room) in homes) for (light in listOf(Daylight.Afternoon, Daylight.Night)) for (weather in SpaceWeather.entries) {
            fun at(age: Float): Float {
                val impulse = RoomImpulse()
                impulse.tap(prop)
                // The first frame after a tap is the one that dates it.
                impulse.settle(4f)
                // Around the thing itself, and a clock is a small one.
                val reach = if (prop == RoomProp.CLOCK || prop.toy() != RoomToy.CLASSIC) 62f else 130f
                return changed(frame(room, light, weather, 4f + age, decor = prop.decor(room)), frame(room, light, weather, 4f + age, impulse = impulse, decor = prop.decor(room)),
                    prop.x - reach, prop.y - reach * .7f, prop.x + reach, prop.y + reach)
            }
            assertEquals("$prop jumps", 0f, at(0f), .004f)
            val share = at(.5f)
            assertTrue("$prop in $weather at $light only moved $share", share > .05f)
            assertEquals("$prop is still at it", 0f, at(RoomImpulse.LASTS + .05f), 0f)
        }
    }

    @Test
    fun aSecondTapNeverSnapsBack() {
        val impulse = RoomImpulse()
        for (prop in RoomProp.entries) {
            impulse.settle(100f)
            assertFalse(impulse.busy)
            assertEquals(0f, impulse.energy(prop), 0f)
            impulse.tap(prop)
            assertTrue(impulse.busy)
            var last = 0f
            var peak = 0f
            for (i in 0..200) {
                if (i in listOf(7, 12, 31)) impulse.tap(prop)
                impulse.settle(100f + i / 60f)
                val now = impulse.energy(prop)
                assertTrue("$prop leapt from $last to $now", abs(now - last) < .25f)
                assertTrue("$prop at $now", now in 0f..1.6f)
                peak = maxOf(peak, now)
                last = now
            }
            assertTrue("$prop peaked at $peak", peak > .8f)
            impulse.settle(106f)
            assertFalse(impulse.busy)
        }
    }

    @Test
    fun aFingerFindsWhatItPointsAt() {
        // A tall phone, a small one, a landscape window and a desktop.
        for ((width, height) in listOf(366f to 325f, 296f to 155f, 537f to 155f, 440f to 300f, 760f to 440f)) for (room in Room.entries) for (toy in RoomToy.entries) {
            val zoom = maxOf(height / 450, width / 940)
            fun touch(x: Float, y: Float) =
                RoomProp.at(room, RoomArt.across(width / 2 + (x - 300) * zoom, width, height), RoomArt.down(height / 2 + (y - 225) * zoom, width, height),
                    RoomArt.kid(width, height), toy = toy)
            // Everything can still be touched in its middle, whatever is new in front of it.
            for (prop in RoomProp.within(room, toy)) assertEquals("$room with $toy", prop, touch(prop.x, prop.y))
            // The face, both paws and the feet belong to the kid, whatever is behind them.
            val kid = RoomArt.kid(width, height)
            for ((x, y) in listOf(300f to 225f, 240f to 180f, 360f to 180f, 300f to 130f, 210f to 290f, 390f to 290f, 300f to 380f))
                assertNull("$room at $x, $y", touch(300 + (x - 300) * kid, 225 + (y - 225) * kid))
            assertNull("The floor", touch(40f, 420f))
        }
        assertEquals(RoomProp.entries.toSet(), Room.entries.flatMap { room -> RoomToy.entries.flatMap { RoomProp.within(room, it) } }.toSet())
        assertEquals(RoomProp.entries.size, RoomProp.entries.map { it.deed }.toSet().size)
    }

    /** The corner is a place of its own: in front of the furniture, to the side of the kid and out of the way of every other prop. */
    @Test
    fun theCornerIsNobodyElses() {
        val corner = RoomToy.entries.mapNotNull { it.prop }
        assertEquals(5, corner.size)
        for (toy in corner) {
            assertTrue("The kid stands to its left", toy.left > 300 + 112)
            for (other in RoomProp.entries - corner.toSet()) assertTrue("$toy and $other",
                toy.left >= other.right || toy.right <= other.left || toy.top >= other.bottom || toy.bottom <= other.top)
        }
        // All of what is painted there is where a finger would look for it, in every room and weather.
        for (toy in RoomToy.entries.drop(1)) for (room in Room.entries) {
            val (left, right) = toy.prop!!.left - 12 to toy.prop!!.right + 12
            val art = RoomArt(room, Daylight.Afternoon, Storybook, decor = RoomDecor.classic(room).copy(toy = toy))
            val image = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
            art.drawCorner(Canvas(image), 2 * CORNER_X, 2 * CORNER_Y, 2f)
            val pixels = IntArray(1200 * 900).also { image.getPixels(it, 0, 1200, 0, 0, 1200, 900) }
            image.recycle()
            val solid = pixels.indices.filter { pixels[it] ushr 24 > 120 }
            assertTrue("$toy", solid.size > 9000)
            assertTrue("$toy is ${solid.minOf { it % 1200 } / 2}..${solid.maxOf { it % 1200 } / 2} wide", solid.all { it % 1200 / 2f in left..right })
            assertTrue("$toy is ${solid.minOf { it / 1200 } / 2}..${solid.maxOf { it / 1200 } / 2} high", solid.all { it / 1200 / 2f in toy.prop!!.top - 16..toy.prop!!.bottom + 6 })
        }
    }

    // -- Galleries ----------------------------------------------------------------------------

    @Test
    fun allThemesAtHome() = grid("living_rooms_themes", 4, 4, 510, 422, 13) { i ->
        val theme = Theme.entries[i]
        scene(Room.entries[i % 4], Daylight.entries[(i / 4 + i) % 4], theme.palette(), SpaceWeather.entries[(i + 1 + i / 4) % 4], 5f + i, kid = kid(i))
        "${theme.title} · ${SpaceWeather.entries[(i + 1 + i / 4) % 4].name.lowercase()}"
    }

    /** Left to right is time. A third of a second from one to the next. */
    @Test
    fun asTimeGoesBy() = grid("living_rooms_motion", 5, 4, 510, 422) { i ->
        val room = Room.entries[i / 5]
        val t = 4.9f + i % 5 * .35f
        scene(room, if (i / 5 % 2 == 0) Daylight.Night else Daylight.Afternoon, Storybook, SpaceWeather.entries[i / 5], t, kid = kid(i / 5))
        "${room.name} · %.2f s".format(t)
    }

    @Test
    fun afterATap() = grid("living_rooms_taps", 4, RoomProp.entries.size, 510, 422) { i ->
        val prop = RoomProp.entries[i / 4]
        val age = listOf(.15f, .45f, .9f, 1.6f)[i % 4]
        val impulse = RoomImpulse()
        impulse.tap(prop)
        impulse.settle(4f)
        scene(homes.getValue(prop), if (i / 4 % 2 == 0) Daylight.Afternoon else Daylight.Evening, Storybook, SpaceWeather.entries[i / 4 % 4], 4f + age, impulse, kid(i / 4 + 2), decor = prop.decor(homes.getValue(prop)))
        "${prop.deed} · %.2f s".format(age)
    }
}
