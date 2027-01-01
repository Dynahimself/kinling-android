package dev.dyna.kinling

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.Catalog
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.adopt.AdoptScreen
import dev.dyna.kinling.ui.connect.*
import dev.dyna.kinling.ui.scrapbook.Chapter
import dev.dyna.kinling.ui.theme.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** The whole house after dark: every kind of page in the six dark themes, and no page that still has a light on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DarkModeScreenshotTest : ScreenHarness() {
    private val dark = Theme.entries.filter { it.shelf == ThemeShelf.DARK }

    /** How much of the picture shines like paper in daylight. Fur, stars and buttons may. A wall or a card may not. */
    private fun calm(name: String, most: Float = .1f): (Bitmap) -> Unit = { image ->
        var bright = 0
        var all = 0
        for (x in 0 until image.width step 5) for (y in 0 until image.height step 5) {
            all++
            if (Color(image.getPixel(x, y)).luminance() > .45f) bright++
        }
        val share = bright / all.toFloat()
        println("$name shines on ${(share * 1000).toInt() / 10f}%")
        assertTrue("$name shines on ${share * 100}% of the page", share <= most)
    }

    private fun night(file: String, theme: Theme, width: Int = 390, height: Int = 844, most: Float = .1f, scale: Float = 1f,
        screen: @androidx.compose.runtime.Composable () -> Unit) =
        render(file, width, height, theme, scale = scale, look = calm("$file in $theme", most), screen = screen)

    @Test
    fun rooms() = grid("night_rooms", 4, 6, 510, 422, page = Mocha) { i ->
        val room = Room.entries[i % 4]
        val p = dark[i / 4].palette()
        val time = Daylight.entries[(i + i / 4) % 4]
        RoomArt(room, time, p).draw(this, 510f, 378f)
        save()
        translate(118f, 76f)
        KinlingArt(Portrait(Species.entries[i % Species.entries.size], Coat.entries[i % Coat.entries.size]), p).draw(this, 274f, 274f)
        restore()
        "${p.theme.name.lowercase()} · ${room.name} · ${time.name}"
    }

    @Test
    fun nursery() {
        night("dark_nursery_mocha", Theme.CATPPUCCIN_MOCHA) { preview(time = Daylight.Evening) }
        night("dark_nursery_amoled", Theme.AMOLED_BLACK) { preview(kid = fig, time = Daylight.Night) }
        night("dark_nursery_starlight", Theme.STARLIGHT_BERRY) { preview(kid = dusty, time = Daylight.Morning) }
        night("dark_nursery_egg_sunset", Theme.SUNSET_ARCADE) {
            preview(kid = mochi.copy(stage = Stage.egg, growthXp = 24, nextStageXp = 50, unreadNotesCount = 0), time = Daylight.Night)
        }
    }

    @Test
    fun wideNursery() {
        night("dark_nursery_landscape_nord", Theme.NORD_SLATE, 1050, 590) { preview(time = Daylight.Afternoon) }
        night("dark_nursery_small_contrast", Theme.HIGH_CONTRAST, 320, 700, most = .14f, scale = 1.3f) { preview(kid = noodle, coins = 1480) }
    }

    @Test
    fun sheets() {
        night("dark_care_sheet_starlight", Theme.STARLIGHT_BERRY) { preview(Panel.Food, kid = fig, coins = 11) }
        night("dark_wardrobe_mocha", Theme.CATPPUCCIN_MOCHA) { preview(Panel.Clothes) }
        night("dark_minigame_sunset", Theme.SUNSET_ARCADE, most = .16f) { preview(game = Game.block_tower) }
        night("dark_coin_jar_nord", Theme.NORD_SLATE) { preview(Panel.Coins) }
    }

    @Test
    fun scrapbook() {
        chapter(Chapter.Memories, "dark_scrapbook_memories_mocha", height = 1240, theme = Theme.CATPPUCCIN_MOCHA)
        chapter(Chapter.Growth, "dark_scrapbook_growth_starlight", height = 2880, theme = Theme.STARLIGHT_BERRY)
        chapter(Chapter.Notes, "dark_scrapbook_notes_amoled", theme = Theme.AMOLED_BLACK)
        chapter(Chapter.Memories, null, 320, 1900, Theme.HIGH_CONTRAST, scale = 1.3f)
    }

    @Test
    fun firstVisit() {
        night("dark_connect_mocha", Theme.CATPPUCCIN_MOCHA, most = .14f) {
            Welcome("100.64.0.1:8420", "test", Health(true, "kinling-server", "1", "Our Nursery", true, null, 2, 1), false, null, {}, {}, {}, {})
        }
        night("dark_adopt_starlight", Theme.STARLIGHT_BERRY, height = 980, most = .14f) {
            AdoptScreen(false, null, {}, Catalog.bundled(LocalContext.current)::nature) {}
        }
    }

    @Test
    fun hub() {
        night("dark_hub_mocha", Theme.CATPPUCCIN_MOCHA, height = 1100) { preview(tab = Tab.Games) }
        night("dark_hub_amoled_landscape", Theme.AMOLED_BLACK, 1050, 590) { preview(tab = Tab.Games) }
        night("dark_hub_small_starlight", Theme.STARLIGHT_BERRY, 320, 700, scale = 1.3f) { preview(tab = Tab.Games) }
    }

    /** The picker shows seven bright rooms on purpose, so it may shine a little. */
    @Test
    fun settings() {
        night("dark_settings_mocha", Theme.CATPPUCCIN_MOCHA, height = 2300, most = .16f) { preview(tab = Tab.Settings) }
        night("dark_settings_amoled_landscape", Theme.AMOLED_BLACK, 1050, 590, most = .2f) { preview(tab = Tab.Settings) }
        night("dark_settings_small_contrast", Theme.HIGH_CONTRAST, 320, 2600, most = .2f, scale = 1.3f) { preview(tab = Tab.Settings) }
    }

    @Test
    fun doodles() = render("doodles_dark", 600, 1480, look = calm("doodles", .25f)) { doodleSheet(ThemeShelf.DARK) }

    @Test
    fun widgets() = widgetSheet(ThemeShelf.DARK, "widget_preview_dark")
}
