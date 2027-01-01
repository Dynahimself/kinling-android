package dev.dyna.kinling

import android.graphics.*
import androidx.compose.ui.graphics.toArgb
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.ParentVibe
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.widget.*
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*

/** The pictures on the home screen, in every style and shape a launcher can ask for. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetStylesTest : TidyLooper() {
    private class Hung(val w: Int, val h: Int, val style: WidgetStyle, val kid: KidSummary?, val decor: RoomDecor = DONE, val vibe: ParentVibe = ParentVibe.NONE,
        val weather: SpaceWeather = SpaceWeather.BREEZY, val light: Daylight = Daylight.Morning, val theme: Theme? = null)

    private fun Hung.picture(theme: Theme, density: Float = 2f) = WidgetRenderer.render(RuntimeEnvironment.getApplication(), kid?.snapshot("2026-12-28T10:00:00Z"),
        this.theme ?: theme, (w * density).toInt(), (h * density).toInt(), light, weather, decor, style, vibe)

    /** Row after row on somebody's wallpaper. */
    private fun wall(name: String, theme: Theme, pictures: List<Hung>, across: Int = 1560) {
        val places = mutableListOf<Point>()
        var x = 20
        var y = 20
        var row = 0
        for (one in pictures) {
            if (x + one.w * 2 + 20 > across) {
                x = 20
                y += row + 20
                row = 0
            }
            places += Point(x, y)
            x += one.w * 2 + 20
            row = maxOf(row, one.h * 2)
        }
        val image = Bitmap.createBitmap(across, y + row + 20, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        canvas.drawPaint(Paint().apply {
            val p = theme.palette()
            shader = LinearGradient(0f, 0f, across.toFloat(), image.height.toFloat(), intArrayOf(p.sky.toArgb(), p.lavender.toArgb(), p.rose.toArgb()), null, Shader.TileMode.CLAMP)
        })
        for ((i, one) in pictures.withIndex()) one.picture(theme).let {
            canvas.drawBitmap(it, places[i].x.toFloat(), places[i].y.toFloat(), null)
            it.recycle()
        }
        image.save(name)
    }

    private val bat = mochi.copy(name = "Fig", species = Species.bat, pose = Pose.sleep, mood = Mood.sleepy, isSleeping = true, equippedAccessory = Accessory.none, widgetThought = "Shh… the moon is reading to me.", unreadNotesCount = 0)
    private val egg = mochi.copy(name = "Pebble", stage = Stage.egg, widgetThought = "Tap, tap… is somebody there?", unreadNotesCount = 0)
    private val fox = mochi.copy(name = "Clementine", species = Species.entries[3], room = Room.kitchen, mood = Mood.hungry, needs = Needs(18.0, 64.0, 91.0, 46.0, 50.0),
        widgetThought = "Could we make the little pancakes, the ones that look like the moon?")

    private fun every(style: WidgetStyle, kid: KidSummary?, light: Daylight, weather: SpaceWeather, vibe: ParentVibe, decor: RoomDecor) =
        SIZES.map { (w, h) -> Hung(w, h, style, kid, decor, vibe, weather, light) }

    private fun sheet(style: WidgetStyle) {
        val of = style.name.lowercase()
        wall("widget_${of}_day", Theme.STORYBOOK, every(style, mochi, Daylight.Morning, SpaceWeather.BREEZY, ParentVibe.MISSING_YOU, DONE) +
            every(style, fox, Daylight.Evening, SpaceWeather.RAINY, ParentVibe.NONE, DONE.copy(toy = RoomToy.SNACK_TRAY)))
        wall("widget_${of}_dark", Theme.CATPPUCCIN_MOCHA, every(style, mochi.copy(room = Room.backyard), Daylight.Night, SpaceWeather.SNOWY, ParentVibe.STUDYING, DONE.copy(toy = RoomToy.BEANBAG)) +
            every(style, bat, Daylight.Night, SpaceWeather.PETALS, ParentVibe.NONE, DONE))
        wall("widget_${of}_empty", Theme.STICKERBOOK, every(style, egg, Daylight.Morning, SpaceWeather.PETALS, ParentVibe.FREE_TO_HANG, RoomDecor.classic(Room.nursery)) +
            every(style, null, Daylight.Morning, SpaceWeather.BREEZY, ParentVibe.NONE, RoomDecor.classic(Room.nursery)))
    }

    @Test fun livingRooms() = sheet(WidgetStyle.LIVING_ROOM)

    @Test fun statusCards() = sheet(WidgetStyle.STATUS_CARD)

    @Test fun pocketWindows() = sheet(WidgetStyle.POCKET_WINDOW)

    // -- What holds in every one of them ------------------------------------------------------

    private fun kid(species: Species, stage: Stage, name: String = "M") = mochi.copy(name = name, species = species, stage = stage, pose = Pose.sleep, mood = Mood.sleepy, isSleeping = true,
        equippedAccessory = Accessory.none, unreadNotesCount = 0)

    /**
     * Where a bat's ropes come out of the upper edge of its frame: [x] and [y] in the picture's own units, and how long and
     * far apart they are there. The frames are measured here once more, so one that moves without its kid is found out.
     */
    private class Hook(val x: Float, val y: Float, val b: Float, val h: Float, val round: Float = 0f) {
        private val zoom = maxOf(minOf(h / 450, b / 430), h / 530, b / 940)
        private val ceiling = if (450 * zoom > h) (h - 450 * zoom) * .72f else 0f
        private val tall = minOf(405 * zoom, h * .98f)
        private val scale = minOf(b, tall) / 340
        val out = 62 * scale
        /** Where an arch has come down to by there. */
        val edge = y + (round - (b / 2 - out)).coerceAtLeast(0f).let { round - sqrt(round * round - it * it) }
        val bar = y + ceiling + 384 * zoom - tall * .9f + tall / 2 + scale * (134f + MotionFrameTest.BAR - 304f)
    }

    private fun hook(style: WidgetStyle, w: Float, h: Float): Hook {
        if (style == WidgetStyle.POCKET_WINDOW) {
            val sill = h - 15 - if (h >= 1.45f * w) 77f else 0f
            return Hook(w / 2, 10.5f, w - 25, sill - 10.5f, minOf((w - 12) * .5f, sill * .46f) - 6.5f)
        }
        val (x, y, b, high) = when {
            w >= 2.4f * h -> listOf(8f, 8f, minOf(.36f * w, (h - 16) * 1.12f), h - 16)
            w >= 1.5f * h -> listOf(9f, 9f, minOf(.42f * w, (h - 18) * 1.06f), h - 18)
            h >= 1.3f * w -> listOf(9f, 46f, w - 18, h - 46 - 11 - 52 - 62 - 16)
            else -> listOf(9f, 9f, .43f * w, 70f)
        }
        return Hook(x + b / 2, y + 4, b - 8, high - 8)
    }

    /** Whatever the frame and however the launcher cuts it, the ropes go up to its edge without a gap. */
    @Test fun everyPerchHangsFromItsFrame() {
        for (style in listOf(WidgetStyle.STATUS_CARD, WidgetStyle.POCKET_WINDOW)) for (stage in Stage.entries.drop(1)) for ((wide, high) in SIZES + listOf(360 to 190, 220 to 300)) {
            val image = Hung(wide, high, style, kid(Species.bat, stage), RoomDecor.classic(Room.nursery)).picture(Theme.STORYBOOK, 4f)
            val unit = minOf(4 * wide / 155f, 4 * high / 160f)
            val hook = hook(style, 4 * wide / unit, 4 * high / unit)
            val who = "$stage in a $style on $wide x $high"
            // Under the line around the frame.
            val from = ((hook.edge + 1.2f) * unit).toInt()
            val to = (hook.bar * unit).toInt()
            assertTrue("$who: no room for a rope between $from and $to", to > from + 2)
            for (side in listOf(-1, 1)) {
                val x = ((hook.x + side * hook.out) * unit).toInt()
                // The pane is shiny, so a rope behind it may be a little paler.
                val gaps = (from until to).filter { y -> (x - 2..x + 2).none { near(image.getPixel(it, y), Pigment.toast, 52) } }
                assertEquals("$who, side $side, $from to $to", emptyList<Int>(), gaps)
            }
            image.recycle()
        }
    }

    private fun near(a: Int, b: Int, by: Int) = listOf(16, 8, 0).all { abs((a shr it and 255) - (b shr it and 255)) <= by }

    /** Words at four and a half to one, bars and frames at three, in every theme there is. */
    @Test fun everythingCanBeReadInEveryTheme() {
        for (theme in Theme.entries) {
            val p = theme.palette()
            for (color in listOf(p.ink, p.legible(p.quiet, p.paper), p.legible(p.primary, p.paper), p.legible(p.danger, p.paper))) assertTrue("$theme", contrast(color, p.paper) >= 4.5f)
            assertTrue("$theme thoughts", contrast(p.ink, p.card) >= 4.5f)
            assertTrue("$theme badge", contrast(p.legible(p.ink, p.lavender), p.lavender) >= 4.5f)
            val bars = listOf(Pigment.marigold, Pigment.dusk, Pigment.lake, Pigment.coral).map { p.shows(androidx.compose.ui.graphics.Color(it), p.card) }
            for (bar in bars) assertTrue("$theme ${bar.value}", contrast(bar, p.card) >= 3f)
            assertEquals("$theme has four of them", 4, bars.toSet().size)
            assertTrue("$theme track", contrast(p.shows(p.edge, p.paper), p.paper) >= 3f)
            // The name on the window, whatever goes on behind it.
            for (behind in listOf(Pigment.icing, Pigment.twilight)) {
                val plate = androidx.compose.ui.graphics.Color(tint(p.card.toArgb(), behind, 1 - WidgetRenderer.THROUGH / 255f))
                assertTrue("$theme plate ${contrast(p.ink, plate)}", contrast(p.ink, plate) >= 4.5f)
            }
        }
    }

    /** And as it is painted: a full bar is its colour from end to end, an empty one is its track, and a quarter is a quarter. */
    @Test fun barsSayHowMuch() {
        for (theme in Theme.entries) {
            val p = theme.palette()
            for (share in listOf(0.0, 25.0, 50.0, 100.0)) {
                val image = Hung(160, 320, WidgetStyle.STATUS_CARD, mochi.copy(needs = Needs(share, share, share, share, 0.0))).picture(theme, 4f)
                val unit = 640 / 155f
                val h = 1280 / unit
                for ((i, color) in listOf(Pigment.marigold, Pigment.dusk, Pigment.lake, Pigment.coral).withIndex()) {
                    val fill = p.shows(androidx.compose.ui.graphics.Color(color), p.card).toArgb()
                    val y = ((h - 71 + 62 * (i + .5f) / 4) * unit).toInt()
                    val row = (0 until image.width).count { near(image.getPixel(it, y), fill, 3) } / unit
                    val all = (0 until image.width).count { near(image.getPixel(it, y), fill, 3) || near(image.getPixel(it, y), p.card.toArgb(), 3) } / unit
                    assertTrue("$theme is $all long", all > 80)
                    assertEquals("$theme at $share is $row of $all", share / 100, (row / all).toDouble(), .03)
                }
                image.recycle()
            }
        }
    }

    /** Every style is another picture in every theme and shape, whoever is home. Nothing spills out of a card, and around a window there is nothing at all. */
    @Test fun everyPictureIsItsOwn() {
        val homes = listOf(mochi, kid(Species.bat, Stage.toddler, "Fig"), mochi.copy(stage = Stage.egg), null)
        for (theme in Theme.entries) for ((i, size) in SIZES.take(4).withIndex()) {
            val kid = homes[(theme.ordinal + i) % 4]
            val seen = mutableSetOf<Int>()
            for (style in WidgetStyle.entries) {
                val image = Hung(size.first, size.second, style, kid, light = Daylight.entries[i], weather = SpaceWeather.entries[(theme.ordinal + i) % 4]).picture(theme, 1f)
                val pixels = IntArray(image.width * image.height).also { image.getPixels(it, 0, image.width, 0, 0, image.width, image.height) }
                seen += pixels.contentHashCode()
                assertTrue("$style in $theme at $size is a picture", pixels.toSet().size > 300)
                assertEquals("$style in $theme at $size has round corners", 0, pixels[0] ushr 24)
                val middle = pixels[image.height / 2 * image.width + image.width / 2] ushr 24
                assertEquals("$style in $theme at $size", 255, middle)
                image.recycle()
            }
            assertEquals("$theme at $size", 3, seen.size)
        }
    }

    /** A badge shows where there's a place for it, and decor shows everywhere. */
    @Test fun everythingAFamilyPicksCanBeSeen() {
        fun print(hung: Hung) = hung.picture(Theme.STORYBOOK, 1f).let { image ->
            IntArray(image.width * image.height).also { image.getPixels(it, 0, image.width, 0, 0, image.width, image.height) }.contentHashCode()
        }
        val classic = RoomDecor.classic(Room.nursery)
        for (style in WidgetStyle.entries) for ((w, h) in SIZES) {
            val plain = print(Hung(w, h, style, mochi, classic))
            assertEquals("$style is the same every time", plain, print(Hung(w, h, style, mochi, classic)))
            // A window one icon high and four wide looks at the floor. It has no ceiling for lamps to hang from.
            val low = style == WidgetStyle.POCKET_WINDOW && h == 110
            for (decor in listOfNotNull(classic.copy(rug = RugStyle.PATCHWORK), classic.copy(toy = RoomToy.TOY_BASKET), classic.copy(lamp = LampStyle.STAR_GARLAND).takeIf { !low }))
                assertNotEquals("$style at $w x $h shows ${decor.code}", plain, print(Hung(w, h, style, mochi, decor)))
            val badges = ParentVibe.entries.map { print(Hung(w, h, style, mochi, classic, it)) }.toSet().size
            assertEquals("$style at $w x $h", if (style == WidgetStyle.LIVING_ROOM) 1 else ParentVibe.entries.size, badges)
            assertEquals("An empty nest wears no badge", print(Hung(w, h, style, null, classic)), print(Hung(w, h, style, null, classic, ParentVibe.STUDYING)))
        }
    }

    /** All of them next to each other, as they are in Settings. */
    @Test fun allThemesAtAGlance() {
        for (style in listOf(WidgetStyle.STATUS_CARD, WidgetStyle.POCKET_WINDOW)) wall("widget_${style.name.lowercase()}_themes", Theme.NORD_SLATE, Theme.entries.mapIndexed { i, theme ->
            val species = Species.entries[i]
            val low = Needs(if (i % 3 == 0) 21.0 else 82.0, 64.0, if (i % 4 == 1) 12.0 else 91.0, 46.0, 50.0)
            Hung(250, 160, style, mochi.copy(species = species, room = Room.entries[i % 4], mood = Mood.entries[i % Mood.entries.size], needs = low, unreadNotesCount = i % 2),
                RoomDecor(RugStyle.entries[i % 4], LampStyle.entries[(i + 1) % 4], RoomToy.entries[i % 6]), ParentVibe.entries[i % 7], SpaceWeather.entries[i % 4], Daylight.entries[i % 4], theme)
        }, 1600)
    }

    private companion object {
        val DONE = RoomDecor(RugStyle.STARLIGHT, LampStyle.PAPER_LANTERNS, RoomToy.GAME_NOOK)
        val SIZES = listOf(160 to 160, 250 to 160, 320 to 110, 160 to 320, 660 to 320)
    }
}
