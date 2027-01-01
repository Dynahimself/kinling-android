package dev.dyna.kinling

import android.graphics.*
import androidx.compose.ui.graphics.toArgb
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Rugs, lamps and whatever stands in the corner: how they look, what they do when touched and what they cost. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DecorArtTest : TidyLooper() {
    private fun Canvas.scene(room: Room, light: Daylight, p: Palette, weather: SpaceWeather, t: Float, decor: RoomDecor, kid: Portrait?, width: Float, height: Float,
        impulse: RoomImpulse? = null) {
        val art = RoomArt(room, light, p, weather, decor)
        art.draw(this, width, height, t, impulse)
        if (kid != null) {
            save()
            translate(0f, height * .06f + 9f)
            KinlingArt(kid, p).draw(this, width, height * .88f - 18f, t)
            restore()
        }
        if (art.closer) art.drawNear(this, width, height, t, impulse)
    }

    private fun kid(i: Int) = Portrait(Species.entries[i % Species.entries.size], Coat.entries[i % Coat.entries.size])

    private val toys = RoomToy.entries.drop(1)

    private fun rooms(name: String, theme: Theme, light: (Int) -> Daylight) = grid(name, 3, 4, 620, 472, page = theme.palette()) { i ->
        val room = Room.entries[i / 3]
        val decor = RoomDecor(RugStyle.entries[1 + i % 3], LampStyle.entries[(i + i / 3) % 4], toys[i % 5])
        scene(room, light(i), theme.palette(), SpaceWeather.entries[(i / 3 + i) % 4], 7.3f + i * 1.7f, decor, kid(i), 620f, 430f)
        "${decor.rug.label} · ${decor.lamp.label} · ${decor.toy.label}"
    }

    @Test fun decoratedRoomsByDay() = rooms("decor_rooms_day", Theme.STORYBOOK) { Daylight.entries[it % 2] }

    @Test fun decoratedRoomsByLamplight() {
        rooms("decor_rooms_mocha", Theme.CATPPUCCIN_MOCHA) { Daylight.entries[2 + it % 2] }
        rooms("decor_rooms_amoled", Theme.AMOLED_BLACK) { Daylight.entries[it % 4] }
        rooms("decor_rooms_sticker_night", Theme.STICKERBOOK) { Daylight.Night }
        rooms("decor_rooms_cottage", Theme.COTTAGE) { Daylight.entries[1 + it % 2] }
    }

    @Test fun everyToyUpClose() {
        for ((name, theme, light) in listOf(Triple("decor_toys_day", Theme.STORYBOOK, Daylight.Morning), Triple("decor_toys_dark", Theme.STARLIGHT_BERRY, Daylight.Night),
            Triple("decor_toys_sticker", Theme.STICKERBOOK, Daylight.Afternoon))) grid(name, 5, 2, 420, 400, page = theme.palette()) { i ->
            val impulse = RoomImpulse()
            val toy = toys[i % 5]
            val art = RoomArt(Room.entries[(i + i / 5) % 4], light, theme.palette(), SpaceWeather.PETALS, RoomDecor(RugStyle.CHECKER, LampStyle.STAR_GARLAND, toy))
            save()
            clipRect(0f, 0f, 420f, 360f)
            translate(-1000f, -700f)
            var t = 5f
            art.draw(this, 1500f, 1125f, t, impulse)
            if (i >= 5) {
                impulse.tap(toy.prop!!)
                impulse.settle(t)
                t += .34f
            }
            art.draw(this, 1500f, 1125f, t, impulse)
            art.drawNear(this, 1500f, 1125f, t, impulse)
            restore()
            toy.label + if (i >= 5) ", tapped" else ""
        }
    }

    /** One room unit is this many pixels below. */
    private val fine = 3

    /** The kitchen with nobody in it, [t] seconds into [light]. */
    private fun kitchen(lamp: LampStyle, theme: Theme, light: Daylight, t: Float): Bitmap {
        val image = Bitmap.createBitmap(600 * fine, 450 * fine, Bitmap.Config.ARGB_8888)
        val decor = RoomDecor.classic(Room.kitchen).copy(lamp = lamp)
        Canvas(image).scene(Room.kitchen, light, theme.palette(), SpaceWeather.BREEZY, t, decor, null, image.width.toFloat(), image.height.toFloat())
        return image
    }

    /** The air under both shelves, left of the curtains and right of the steam, and above the fruit and the lid. */
    private val shelves = listOf(Rect(4, 83, 120, 103), Rect(484, 83, 596, 103))

    /** How many bulbs of [color], give or take [haze], hang in [place], counted from left to right. */
    private fun Bitmap.bulbs(place: Rect, color: Int, haze: Int): Int {
        fun same(x: Int, y: Int) = getPixel(x, y).let { maxOf(abs(Color.red(it) - Color.red(color)), abs(Color.green(it) - Color.green(color)), abs(Color.blue(it) - Color.blue(color))) < haze }
        var found = 0
        var wide = 0
        for (x in place.left * fine..place.right * fine) {
            val tall = (place.top * fine until place.bottom * fine).count { same(x, it) }
            // A bulb is a good deal larger than a speck of something else in its colour.
            if (tall >= 2 * fine) wide++ else wide = 0
            if (wide == fine) found++
        }
        return found
    }

    /** Notes down how brightly each bulb glints, from the first to the last. */
    private class Glints(image: Bitmap, private val colors: List<Int>) : Canvas(image) {
        val seen = mutableListOf<Int>()
        private var bulb = false

        override fun drawOval(l: Float, t: Float, r: Float, b: Float, paint: Paint) {
            if (paint.style != Paint.Style.FILL) return
            if (bulb) seen += paint.alpha
            bulb = paint.shader == null && abs(r - l - 9.6f) < .01f && paint.color in colors
        }
    }

    /** Whoever picks the fairy lights gets bulbs in all three colours under both shelves, hung up by day and glowing by turns after dark. */
    @Test fun theKitchenHasFairyLights() {
        for (theme in listOf(Theme.STORYBOOK, Theme.STICKERBOOK, Theme.CATPPUCCIN_MOCHA, Theme.AMOLED_BLACK)) for (light in listOf(Daylight.Afternoon, Daylight.Night)) {
            val p = theme.palette()
            val lit = p.isDark || light == Daylight.Night
            val colors = listOf(Pigment.lemon, p.paints.rose.toArgb(), p.paints.sky.toArgb()).map { if (lit) it else tint(it, p.paints.card.toArgb(), .2f) }
            // After dark the glow of the next string lies over some of them.
            val haze = if (lit) 20 else 5
            val image = kitchen(LampStyle.FAIRY_LIGHTS, theme, light, 3f)
            val bare = kitchen(LampStyle.STAR_GARLAND, theme, light, 3f)
            for (place in shelves) {
                val there = colors.map { image.bulbs(place, it, haze) }
                println("$theme $light $place: $there bulbs, ${colors.map { bare.bulbs(place, it, haze) }} on the bare shelf")
                assertTrue("$theme $light $place: $there", there.all { it >= 1 } && there.sum() >= 6)
                assertEquals("$theme $light: nothing else hangs there", 0, colors.sumOf { bare.bulbs(place, it, haze) })
            }
            bare.recycle()
            image.recycle()
            if (!lit) continue
            // All the way through a breath, every one of them comes up and fades again, and never all of them together.
            val sheet = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888)
            fun glints(lamp: LampStyle) = (0..20).map { k ->
                Glints(sheet, colors).also { it.scene(Room.kitchen, light, p, SpaceWeather.BREEZY, 3f + k * .25f, RoomDecor.classic(Room.kitchen).copy(lamp = lamp), null, 120f, 90f) }.seen
            }
            val frames = glints(LampStyle.FAIRY_LIGHTS)
            assertEquals("$theme $light", setOf(20), frames.map { it.size }.toSet())
            for (one in 0 until 20) frames.map { it[one] }.let { assertTrue("$theme $light: bulb $one only goes from ${it.min()} to ${it.max()}", it.max() - it.min() > 80) }
            for (frame in frames) assertTrue("$theme $light: all of them at once, $frame", frame.max() - frame.min() > 60)
            assertTrue("$theme $light: nothing else glints like that", glints(LampStyle.STAR_GARLAND).all { it.isEmpty() })
            sheet.recycle()
        }
    }
}
