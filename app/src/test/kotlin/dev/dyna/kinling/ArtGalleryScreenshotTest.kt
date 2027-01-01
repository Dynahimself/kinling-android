package dev.dyna.kinling

import android.graphics.*
import androidx.compose.ui.graphics.toArgb
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.Catalog
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.nursery.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.*

internal fun Bitmap.save(name: String) {
    val file = File(System.getProperty("screenshots"), "$name.png")
    file.parentFile!!.mkdirs()
    file.outputStream().use { check(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    recycle()
}

/** A contact sheet: [cell] paints the picture and names it. */
internal fun grid(
    name: String,
    cols: Int = 5,
    rows: Int = 2,
    width: Int = 348,
    height: Int = 394,
    count: Int = cols * rows,
    page: Palette = Storybook,
    cell: Canvas.(Int) -> String,
) {
    val sheet = Bitmap.createBitmap(cols * width, rows * height, Bitmap.Config.ARGB_8888)
    val c = Canvas(sheet)
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 21f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    c.drawColor(page.paper.toArgb())
    repeat(count) { i ->
        c.save()
        c.translate((i % cols) * width.toFloat(), (i / cols) * height.toFloat())
        paint.color = page.tints[(i * 5) % 6].copy(alpha = .55f).toArgb()
        c.drawRoundRect(5f, 5f, width - 5f, height - 5f, 32f, 32f, paint)
        c.save()
        c.clipRect(5, 5, width - 5, height - 45)
        val title = c.cell(i)
        c.restore()
        paint.color = page.ink.toArgb()
        c.drawText(title.replace('_', ' '), width * .5f, height - 19f, paint)
        c.restore()
    }
    sheet.save(name)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtGalleryScreenshotTest : TidyLooper() {
    /** Everyone in three mixes of coat, mood, gear and pose, and the newcomers in every pose with every accessory. */
    @Test
    fun portraitsStayInsideTheWidgetFrame() {
        val size = 364
        val edge = 12
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.translate(edge.toFloat(), edge.toFloat())
        // Only the margin matters, so only the margin is read.
        val margins = listOf(Rect(0, 0, size, edge), Rect(0, size - edge, size, size), Rect(0, edge, edge, size - edge), Rect(size - edge, edge, size, size - edge))
        val pixels = IntArray(size * edge)
        val portraits = linkedSetOf<Pair<Portrait, Theme>>()
        for (animal in Species.entries) for (stage in Stage.entries) for (mix in 0..2) for (i in Pose.entries.indices)
            portraits +=
                Portrait(
                    animal,
                    Coat.entries[(i + mix) % 6],
                    stage,
                    Mood.entries[(i + mix * 3) % 10],
                    Pose.entries[i],
                    Accessory.entries[(i + mix * 7) % 10],
                    47,
                ) to Theme.entries[(i + mix) % 3]
        for (animal in newcomers) for (stage in Stage.entries) for (pose in Pose.entries) for (gear in Accessory.entries)
            portraits +=
                Portrait(animal, Coat.entries[gear.ordinal % 6], stage, Mood.entries[(pose.ordinal + gear.ordinal) % 10], pose, gear, 47) to
                    Theme.entries[(pose.ordinal + gear.ordinal) % 3]
        check(portraits.size > 3000) { portraits.size }
        val escaped =
            portraits.filter { (portrait, theme) ->
                bitmap.eraseColor(Clear.toArgb())
                KinlingArt(portrait, theme.palette()).draw(canvas, 340f, 340f, .31f)
                margins.any { m ->
                    bitmap.getPixels(pixels, 0, m.width(), m.left, m.top, m.width(), m.height())
                    (0 until m.width() * m.height()).any { pixels[it] != 0 }
                }
            }
        bitmap.recycle()
        check(escaped.isEmpty()) {
            "${escaped.size} out of bounds: ${escaped.groupingBy { (kid) -> "${kid.species} ${kid.stage} ${kid.pose}" }.eachCount()}, like ${escaped.take(3)}"
        }
    }

    /** A drawer never shows two options with the same picture, and none falls back to the plain smile. */
    @Test
    fun everyMealBathAndRoostHasItsOwnPicture() {
        val catalog = Catalog.bundled(RuntimeEnvironment.getApplication())
        for (group in listOf("foods", "bath_routines", "sleep_routines")) {
            // Two names for one picture would still look the same, so compare what is really drawn.
            val pictures = catalog[group].groupBy { option ->
                val image = Bitmap.createBitmap(52, 52, Bitmap.Config.ARGB_8888)
                Sketch(Storybook).run {
                    c = Canvas(image)
                    at(26f, 26f) { doodle(option.icon) }
                }
                IntArray(52 * 52).also { image.getPixels(it, 0, 52, 0, 0, 52, 52) }.toList()
            }
            val twins = pictures.values.filter { it.size > 1 }.map { same -> same.map { it.id } }
            check(twins.isEmpty()) { "$group repeats $twins" }
        }
        val drawn = catalog["foods"] + catalog["bath_routines"]
        val icons = drawn.map { it.icon }.filter { tag -> Sketch(Storybook).run { c = Canvas(); treat(tag) } }
        val extras = listOf("coin", "jar", "sun", "twilight", "roost", "sun_basking_blanket")
        val tags = icons + extras
        check(tags.size >= 24) { tags }
        for (theme in Theme.entries) grid("treats_${theme.name.lowercase()}", 9, 3, 180, 208, tags.size) { i ->
            translate(90f, 82f)
            scale(2.6f, 2.6f)
            Sketch(theme.palette()).apply { c = this@grid }.treat(tags[i])
            tags[i]
        }
    }

    @Test
    fun species() =
        grid("species_grid", rows = 3, count = Species.entries.size) { i ->
            val species = Species.entries[i]
            KinlingArt(Portrait(species), Storybook).draw(this, 348f, 348f)
            species.name
        }

    @Test
    fun growth() =
        grid("growth_stages") { i ->
            val stage = Stage.entries[i % 5]
            KinlingArt(
                    Portrait(if (i < 5) Species.panda else Species.fox, stage = stage, xp = 44),
                    Storybook,
                )
                .draw(this, 348f, 348f)
            stage.name
        }

    private val newcomers = listOf(Species.bat, Species.chinchilla, Species.snake)

    @Test
    fun newSpeciesGrowUp() =
        grid("new_species_stages", rows = 3) { i ->
            val kid = Portrait(newcomers[i / 5], stage = Stage.entries[i % 5], xp = 44)
            KinlingArt(kid, Storybook).draw(this, 348f, 348f)
            "${kid.species.name} · ${kid.stage.name}"
        }

    @Test
    fun newSpeciesUpClose() =
        grid("new_species_close", 3, 1, 700, 740) { i ->
            KinlingArt(Portrait(newcomers[i], mood = if (i == 0) Mood.excited else Mood.happy, pose = if (i == 0) Pose.wave else Pose.idle), Storybook)
                .draw(this, 700f, 700f)
            newcomers[i].name
        }

    /** Every pose and accessory on every newcomer, in the coats and themes that are hardest to get right. */
    @Test
    fun newSpeciesPlay() {
        for (stage in listOf(Stage.baby, Stage.toddler, Stage.big_kid)) grid("new_species_poses_${stage.name}", 10, 3) { i ->
            val pose = Pose.entries[i % 10]
            val kid =
                Portrait(
                    newcomers[i / 10],
                    if (stage == Stage.toddler) Coat.classic else Coat.entries[(i + i / 10) % 6],
                    stage,
                    Mood.entries[(i % 10 + i / 10 * 3) % 10],
                    pose,
                    Accessory.entries[(i % 10 + i / 10 * 4 + 1) % 10],
                )
            val theme = Theme.entries[if (stage == Stage.toddler) 0 else i % 3]
            KinlingArt(kid, theme.palette()).draw(this, 348f, 348f)
            "${kid.pose.name} · ${kid.mood.name} · ${kid.accessory.name}"
        }
    }

    @Test
    fun expressions() =
        grid("moods_accessories") { i ->
            val mood = Mood.entries[i]
            val poses =
                listOf(
                    Pose.wave,
                    Pose.cuddle,
                    Pose.bounce,
                    Pose.think,
                    Pose.sleep,
                    Pose.eat,
                    Pose.splash,
                    Pose.peek,
                    Pose.idle,
                    Pose.draw,
                )
            val gear = Accessory.entries[i]
            val kid =
                Portrait(
                    Species.entries[i],
                    Coat.entries[i % 6],
                    Stage.toddler,
                    mood,
                    poses[i],
                    gear,
                )
            KinlingArt(kid, Storybook).draw(this, 348f, 348f)
            "${mood.name} · ${gear.name}"
        }

    @Test
    fun hungryWithPack() =
        grid("hungry_explorer_pack", rows = 3, count = Species.entries.size) { i ->
            val species = Species.entries[i]
            val kid = Portrait(species, mood = Mood.hungry, accessory = Accessory.explorer_pack)
            KinlingArt(kid, Storybook).draw(this, 348f, 348f)
            species.name
        }

    /**
     * Draws busy, fully sparkling frames of every game and measures what they allocate. Bitmaps and
     * brushes are made while warming up, after that a frame has to live on what's already there.
     */
    @Test
    fun playingFramesAllocateNothing() {
        val threads = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val me = Thread.currentThread().threadId()
        val image = Bitmap.createBitmap(680, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        for (game in listOf(Game.peek_a_boo, Game.block_tower, Game.star_catch)) {
            val art = GameArt(mochi, Storybook, Typeface.DEFAULT_BOLD)
            val round = Round(game)
            round.begin()
            fun play(frames: Int) = repeat(frames) { i ->
                if (i % 18 == 0) {
                    round.juice.burst(Bit.Sparkle, 170f, 160f, 14)
                    round.juice.burst(Bit.Heart, 90f, 160f, 4)
                    round.juice.puff(170f, 200f, 40f)
                    round.juice.say("+1", 120f, 120f)
                    if (game == Game.star_catch) round.tap(round.starX(i / 18 % 6), round.starY(i / 18 % 6))
                }
                round.tick(1 / 60f)
            }
            // Once around every branch: each path is parsed the first time it's drawn, and never again.
            repeat(90) { play(12); art.draw(canvas, 2f, round) }
            val next = Round(game, seed = 3)
            next.begin()
            val spent = LongArray(300) { i ->
                if (i % 20 == 0) {
                    next.act()
                    next.juice.burst(Bit.Sparkle, 170f, 160f, 14)
                    next.juice.puff(170f, 200f, 40f)
                    next.juice.say("+1", 120f, 120f)
                }
                val before = threads.getThreadAllocatedBytes(me)
                next.tick(1 / 60f)
                art.draw(canvas, 2f, next)
                threads.getThreadAllocatedBytes(me) - before
            }
            spent.sort()
            println("$game median ${spent[150]} p90 ${spent[270]} most ${spent[299]} mean ${spent.average()}")
            assertEquals("$game allocates while it plays", 0L, spent[150])
            assertTrue("$game averages ${spent.average()} bytes a frame", spent.average() < 64)
        }
        image.recycle()
    }

    /** Reads the drawn cloud itself: all of it on the board, then open air crossed by two ropes, then the block. */
    @Test
    fun theLiftingCloudIsWholeAndItsRopesShow() {
        val image = Bitmap.createBitmap(680, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        for (theme in Theme.entries) {
            val p = theme.palette()
            val art = GameArt(mochi, p, Typeface.DEFAULT_BOLD)
            val round = Round(Game.block_tower)
            val growing = mutableSetOf<Int>()
            fun look() {
                art.draw(canvas, 2f, round)
                val x = (round.cloudX * 2).toInt()
                fun rim(px: Int, py: Int) = image.getPixel(px, py) == art.rim
                val top = (0 until 80).first { y -> (x - 62..x + 62).any { rim(it, y) } }
                assertTrue("${theme.name} cuts the cloud at $top", top >= 8)
                // Down its middle: past the face and the outline, and on to the next dark line.
                val end = (Yard.CLOUD.toInt() * 2 + 14 until 100).first { rim(x, it) && !rim(x, it + 1) } + 1
                val block = (end + 1 until 640).first { rim(x, it) }
                val gap = (block - end) / 2f
                val from = if (round.arrival == 1f) 5f else 2f
                assertTrue("${theme.name} leaves $gap for its ropes at ${round.arrival}", gap >= from)
                val y = end + 3
                fun rope(range: IntRange) = range.any { image.getPixel(it, y) == P.crust }
                assertTrue("${theme.name} hides its left rope at ${round.arrival}", rope(x - 60..x - 1))
                assertTrue("${theme.name} hides its right rope at ${round.arrival}", rope(x + 1..x + 60))
                growing += (round.grown * 10).toInt()
            }
            look()
            round.begin()
            for (drop in 1..5) {
                val off = if (drop % 2 == 0) -16f else 16f
                var guard = 0
                while (kotlin.math.abs(round.blockX - round.landing - off) > 2.4f) {
                    round.tick(1 / 240f)
                    check(guard++ < 9000)
                }
                look()
                round.act()
                repeat(70) {
                    round.tick(1 / 60f)
                    if (!round.falling && round.grown > .5f) look()
                }
            }
            assertEquals(5, round.caught)
            assertTrue("Looked while it was arriving", growing.size > 3)
        }
        image.recycle()
    }

    /** Real rounds, played by a script and stopped at their best moments. */
    @Test
    fun miniGames() {
        val context = RuntimeEnvironment.getApplication()
        val letters = context.resources.getFont(R.font.nunito_800)
        fun Round.run(seconds: Float) = repeat((seconds * 60).toInt()) { tick(1 / 60f) }
        fun Round.drop(offset: Float) {
            var guard = 0
            while (kotlin.math.abs(blockX - landing - offset) > 2.4f) { tick(1 / 240f); check(guard++ < 9000) }
            act()
        }
        fun peeking(stop: Int, side: Int, late: Boolean = false) =
            Round(Game.peek_a_boo, seed = (1..99).first { seed -> with(Round(Game.peek_a_boo, seed = seed)) {
                begin()
                repeat(stop - 1) { run(peekDelay + .32f); act(); run(.8f) }
                spot == side
            } }).apply {
            begin()
            repeat(stop) {
                run(peekDelay + .32f)
                if (it < stop - 1 || late) act()
                if (it < stop - 1) run(.8f)
            }
            run(if (late) .17f else .1f)
        }
        val scenes = listOf<Pair<String, () -> Round>>(
            "peek_a_boo · peeking" to { peeking(2, 0) },
            "block_tower · swinging" to { Round(Game.block_tower).apply {
                begin()
                for (off in listOf(0f, 24f, -20f, 14f, 0f)) { drop(off); run(.75f) }
                run(.3f)
            } },
            "star_catch · rose comet" to { Round(Game.star_catch, seed = 3).apply {
                begin()
                while (comet < 0 || cometX(comet) !in 90f..150f) tick(1 / 60f)
                for (i in 3..5) tap(starX(i), starY(i))
                run(.2f)
            } },
            "peek_a_boo · streak" to { peeking(4, 2, true) },
            "block_tower · perfect" to { Round(Game.block_tower).apply {
                begin()
                repeat(4) { drop(0f); run(if (it == 3) .5f else .8f) }
            } },
            "star_catch · combo" to { Round(Game.star_catch, seed = 8).apply {
                begin()
                run(1.4f)
                for (i in 0..5) { tap(starX(i), starY(i)); run(.09f) }
                run(.05f)
            } },
            "peek_a_boo · confetti" to { peeking(6, 1, true).apply { run(1.6f) } },
            "block_tower · tumble" to { Round(Game.block_tower).apply {
                begin()
                for (off in listOf(0f, 20f, -14f, 10f, -60f)) { drop(off); run(if (off < -50) .62f else .75f) }
            } },
            "star_catch · confetti" to { Round(Game.star_catch, seed = 4).apply {
                begin()
                run(3f)
                for (i in 0..5) tap(starX(i), starY(i))
                run(13f)
            } },
        )
        for (theme in Theme.entries) grid(if (theme == Theme.STORYBOOK) "minigames_polished" else "minigames_${theme.name.lowercase()}", 3, 3, 700, 712) { i ->
            val kid = mochi.copy(species = listOf(Species.chinchilla, Species.bat, Species.snake, Species.panda, Species.fox, Species.otter)[(i + i / 3) % 6],
                equippedAccessory = if (i % 2 == 0) Accessory.none else Accessory.leaf_crown)
            translate(10f, 10f)
            clipRect(0f, 0f, 680f, 640f)
            GameArt(kid, theme.palette(), letters).draw(this, 2f, scenes[i].second())
            scenes[i].first
        }
    }

    @Test
    fun rooms() =
        grid("themes_rooms", 4, 3, 510, 422) { i ->
            val room = Room.entries[i % 4]
            val p = Theme.entries[i / 4].palette()
            val time = Daylight.entries[(i + i / 4) % 4]
            RoomArt(room, time, p).draw(this, 510f, 378f)
            save()
            translate(118f, 76f)
            KinlingArt(Portrait(Species.entries[12 - i]), p).draw(this, 274f, 274f)
            restore()
            "${p.theme.name.lowercase()} · ${room.name} · ${time.name}"
        }
}
