package dev.dyna.kinling

import android.graphics.*
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** What a room costs once a family has done it up: the same as it did before, which is next to nothing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DecorBudgetTest : TidyLooper() {
    private class Counter(image: Bitmap) : Canvas(image) {
        var curves = 0
        var simple = 0

        override fun drawPath(path: Path, paint: Paint) { curves++ }
        override fun drawArc(l: Float, t: Float, r: Float, b: Float, from: Float, sweep: Float, middle: Boolean, paint: Paint) { curves++ }
        override fun drawOval(l: Float, t: Float, r: Float, b: Float, paint: Paint) { simple++ }
        override fun drawRoundRect(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float, paint: Paint) { simple++ }
        override fun drawLine(x: Float, y: Float, xx: Float, yy: Float, paint: Paint) { simple++ }
        override fun drawBitmap(bitmap: Bitmap, left: Float, top: Float, paint: Paint?) { simple++ }
        override fun drawLines(ends: FloatArray, from: Int, count: Int, paint: Paint) { simple++ }
        override fun drawPoints(ends: FloatArray, from: Int, count: Int, paint: Paint) { simple++ }
    }

    /** Whatever a family puts into whichever room, in every weather, by day and by night, in all three kinds of room. Only counted, so nothing is painted. */
    @Test
    fun aDecoratedFrameStaysLight() {
        val image = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888)
        val heavy = mutableListOf<String>()
        for (theme in listOf(Theme.STORYBOOK, Theme.STICKERBOOK, Theme.COTTAGE, Theme.CATPPUCCIN_MOCHA)) for (room in Room.entries) for (weather in SpaceWeather.entries)
            for (light in listOf(Daylight.Morning, Daylight.Night)) {
                var most = ""
                var curves = 0
                var simple = 0
                for (i in 0 until 24) {
                    // Every lamp meets every toy.
                    val decor = RoomDecor(RugStyle.PATCHWORK, LampStyle.entries[i % 4], RoomToy.entries[i / 4])
                    val art = RoomArt(room, light, theme.palette(), weather, decor)
                    art.draw(Canvas(image), 120f, 90f)
                    for (k in 0..11) Counter(image).let {
                        art.draw(it, 120f, 90f, k * 1.03f + i * .31f)
                        art.drawNear(it, 120f, 90f, k * 1.03f + i * .31f)
                        if (it.curves > curves) most = decor.code
                        curves = maxOf(curves, it.curves)
                        simple = maxOf(simple, it.simple)
                    }
                }
                println("$theme $room $weather $light at most $curves curves and $simple others, with $most")
                if (curves > 300 || simple > 300) heavy += "$theme $room $weather $light $most: $curves, $simple"
            }
        assertEquals(emptyList<String>(), heavy)
        image.recycle()
    }

    /** Lights that breathe, a cup that steams and a duck that looks round cost no memory, and neither does touching them. */
    @Test
    fun decoratedFramesAllocateNothing() {
        val threads = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val me = Thread.currentThread().threadId()
        val image = Bitmap.createBitmap(200, 148, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        var turn = 0
        for (room in Room.entries) for (weather in SpaceWeather.entries) for (shift in 0..1) {
            val n = turn++
            val decor = RoomDecor(RugStyle.entries[n % 4], LampStyle.entries[(n + n / 4) % 4], RoomToy.entries[1 + n % 5])
            val light = if ((n + n / 8) % 2 == 0) Daylight.Night else Daylight.Morning
            val theme = Theme.entries[n % 13]
            val art = RoomArt(room, light, theme.palette(), weather, decor)
            val impulse = RoomImpulse()
            val props = RoomProp.within(room, decor.toy)
            fun look(t: Float) {
                art.draw(canvas, 200f, 148f, t, impulse)
                art.drawNear(canvas, 200f, 148f, t, impulse)
            }
            var t = 0f
            repeat(130) {
                if (it % 12 == 0) impulse.tap(props[it / 12 % props.size])
                look(t)
                t += .11f
            }
            val spent = LongArray(120)
            for (i in spent.indices) {
                if (i % 30 == 0) impulse.tap(props[i / 30 % props.size])
                val before = threads.getThreadAllocatedBytes(me)
                look(t)
                spent[i] = threads.getThreadAllocatedBytes(me) - before
                t += .07f
            }
            spent.sort()
            println("$room $weather $light $theme ${decor.code} median ${spent[60]} p90 ${spent[108]} most ${spent[119]}")
            assertEquals("$room $weather ${decor.code} allocates while it lives", 0L, spent[60])
            assertEquals("$room $weather ${decor.code} allocates now and then", 0L, spent[108])
        }
        image.recycle()
    }

    /** One set of walls and cutouts per size, however long anybody looks. */
    @Test
    fun cutoutsAreMadeOnce() {
        val image = Bitmap.createBitmap(510, 378, Bitmap.Config.ARGB_8888)
        val art = RoomArt(Room.nursery, Daylight.Night, Storybook, decor = RoomDecor(RugStyle.STARLIGHT, LampStyle.PAPER_LANTERNS, RoomToy.TOY_BASKET))
        val impulse = RoomImpulse()
        repeat(40) {
            if (it == 10) impulse.tap(RoomProp.BASKET)
            art.draw(Canvas(image), 510f, 378f, it * .1f, impulse)
            art.drawNear(Canvas(image), 510f, 378f, it * .1f, impulse)
        }
        assertEquals(1, art.painted)
        art.draw(Canvas(image), 255f, 189f, 4f)
        assertEquals(2, art.painted)
        image.recycle()
    }
}
