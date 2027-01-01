package dev.dyna.kinling

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.games.*
import dev.dyna.kinling.ui.settings.SettingsPage
import dev.dyna.kinling.ui.theme.*
import dev.dyna.nullblock.AppGraph
import dev.dyna.nullblock.ArcadeHost
import dev.dyna.nullblock.crystal.*
import dev.dyna.nullblock.data.*
import dev.dyna.nullblock.engine.*
import dev.dyna.nullblock.telemetry.MoveTiming
import dev.dyna.nullblock.ui.*
import dev.dyna.nullblock.ui.crystal.CrystalModeMemory
import dev.dyna.nullblock.ui.game.ModeMemory
import dev.dyna.nullblock.ui.settings.label
import dev.dyna.nullblock.ui.theme.LocalHouse
import dev.dyna.nullblock.ui.theme.palette
import dev.dyna.nullblock.ui.theme.skin
import dev.dyna.nullblock.ui.words.WordModeMemory
import dev.dyna.nullblock.words.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.*
import dev.dyna.nullblock.ui.Tab as ArcadePage

/** One choice of theme dresses the rooms and the puzzles alike. */
class ArcadeSkinsTest : HouseHarness() {
    /** Three boards beside each other in one skin, each played by a bot and opened from the hub. */
    @Test
    fun theHouseSkins() {
        played()
        for (theme in Theme.entries) house(360, 800, theme) {
            click("Games")
            ready()
            val boards = ActiveGame.entries.map { game ->
                click(game.title)
                ready()
                assertEquals("$theme $game page", theme.skin.palette.base.toArgb(), render().getPixel(4, 200))
                assertEquals("$theme $game", emptyList<String>(), clipped())
                render().also { click(HUB) }
            }
            side("nullblock_${theme.name.lowercase()}", boards)
        }
    }

    @Test
    fun theArcadeDressesWithTheHouse() {
        house {
            click("Games")
            ready()
            click("Block")
            ready()
            fun page() = render().getPixel(4, 200)
            for (theme in Theme.entries + Theme.STORYBOOK) {
                home.store.appearance(theme)
                idle(200)
                assertEquals("$theme", theme.skin.palette.base.toArgb(), page())
            }
            // A skin of one's own stays on, whatever the house wears.
            graph.settings.update { it.copy(theme = AppTheme.CATPPUCCIN_MOCHA) }
            idle(200)
            for (theme in Theme.entries) {
                home.store.appearance(theme)
                idle(200)
                assertEquals("$theme", AppTheme.CATPPUCCIN_MOCHA.palette.base.toArgb(), page())
            }
            graph.settings.update { it.copy(theme = AppTheme.KINLING_COTTAGE) }
            idle(200)
            assertEquals(AppTheme.KINLING_COTTAGE.palette.base.toArgb(), page())
        }
    }
}
