package dev.dyna.kinling

import android.graphics.*
import androidx.compose.ui.graphics.toArgb
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

internal fun Bitmap.save(name: String) {
    val file = File(System.getProperty("screenshots"), "$name.png")
    file.parentFile!!.mkdirs()
    file.outputStream().use { check(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    recycle()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtGalleryScreenshotTest {
    private fun grid(
        name: String,
        cols: Int = 5,
        rows: Int = 2,
        width: Int = 348,
        height: Int = 394,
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
        c.drawColor(Storybook.paper.toArgb())
        repeat(cols * rows) { i ->
            c.save()
            c.translate((i % cols) * width.toFloat(), (i / cols) * height.toFloat())
            paint.color = Storybook.tints[(i * 5) % 6].copy(alpha = .55f).toArgb()
            c.drawRoundRect(5f, 5f, width - 5f, height - 5f, 32f, 32f, paint)
            c.save()
            c.clipRect(5, 5, width - 5, height - 45)
            val title = c.cell(i)
            c.restore()
            paint.color = Storybook.ink.toArgb()
            c.drawText(title.replace('_', ' '), width * .5f, height - 19f, paint)
            c.restore()
        }
        sheet.save(name)
    }

    @Test
    fun portraitsStayInsideTheWidgetFrame() {
        val size = 364
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.translate(12f, 12f)
        val pixels = IntArray(size * size)
        val escaped = mutableListOf<Portrait>()
        for (animal in Species.entries) for (stage in Stage.entries) for (i in
            Pose.entries.indices) {
            val portrait =
                Portrait(
                    animal,
                    Coat.entries[i % 6],
                    stage,
                    Mood.entries[i],
                    Pose.entries[i],
                    Accessory.entries[i],
                    47,
                )
            bitmap.eraseColor(Clear.toArgb())
            KinlingArt(portrait, Theme.entries[i % 3].palette()).draw(canvas, 340f, 340f, .31f)
            bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
            if (
                pixels.indices.any { j ->
                    pixels[j] != 0 && (j % size !in 12..351 || j / size !in 12..351)
                }
            )
                escaped += portrait
        }
        bitmap.recycle()
        check(escaped.isEmpty()) { "Out of bounds: $escaped" }
    }

    @Test
    fun species() =
        grid("species_grid") { i ->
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
        grid("hungry_explorer_pack") { i ->
            val species = Species.entries[i]
            val kid = Portrait(species, mood = Mood.hungry, accessory = Accessory.explorer_pack)
            KinlingArt(kid, Storybook).draw(this, 348f, 348f)
            species.name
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
            KinlingArt(Portrait(Species.entries[(i + 1) % 10]), p).draw(this, 274f, 274f)
            restore()
            "${p.theme.name.lowercase()} · ${room.name} · ${time.name}"
        }
}
