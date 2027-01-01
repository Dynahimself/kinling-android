package dev.dyna.kinling

import android.view.WindowInsets
import androidx.core.view.WindowCompat
import dev.dyna.kinling.ui.theme.Theme
import dev.dyna.kinling.ui.theme.palette
import dev.dyna.nullblock.data.AppTheme
import dev.dyna.nullblock.ui.ActiveGame
import dev.dyna.nullblock.ui.theme.palette
import dev.dyna.nullblock.ui.theme.worn
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import org.robolectric.util.ReflectionHelpers

/** What the puzzles do to the real window around them: its clock, its battery, its bars. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArcadeWindowTest : JarHarness() {
    /** Dark icons on the status bar and on the navigation bar, which is what a light page needs. */
    private fun icons() = WindowCompat.getInsetsController(window, window.decorView).run {
        isAppearanceLightStatusBars to isAppearanceLightNavigationBars
    }

    private fun barsShown(): Boolean {
        val asked = ReflectionHelpers.callInstanceMethod<Int>(window.insetsController!!, "getRequestedVisibleTypes")
        return asked and WindowInsets.Type.systemBars() == WindowInsets.Type.systemBars()
    }

    /**
     * The house keeps its tabs around a board, so the lower bar is always the house's. The clock lies on the puzzle's own
     * ground while the phone is upright, and on the house's page again in a wide window, where the tabs reach up to it.
     */
    private fun checkIcons(house: Theme, skins: List<AppTheme>) {
        val home = !house.palette().isDark
        launch { app.store.appearance(house) }
        click("Games")
        ready()
        for (skin in skins) {
            val worn = skin.worn(house).palette.isLight
            assertEquals("$house before $skin", home to home, icons())
            graph.settings.update { it.copy(theme = skin) }
            sitDown(ActiveGame.BLOCK)
            advance(200)
            assertEquals("$skin in $house", worn to home, icons())
            repeat(2) {
                turn(across = true)
                assertFalse("$skin has the whole wide window", barsShown())
                assertEquals("$skin in $house, turned", home to home, icons())
                turn(across = false)
                assertTrue("$skin gives the bars back", barsShown())
                assertEquals("$skin in $house, turned back", worn to home, icons())
            }
            click(HUB)
            item("Puzzle arcade")
            assertEquals("$house after $skin", home to home, icons())
        }
    }

    @Test
    fun aDarkSkinKeepsItsClockReadableInABrightHouse() = checkIcons(Theme.STORYBOOK,
        AppTheme.entries.filter { !it.worn(Theme.STORYBOOK).palette.isLight } + AppTheme.SAKURA_CREAM + AppTheme.MATCH_KINLING)

    @Test
    fun aBrightSkinKeepsItsClockReadableInADarkHouse() = checkIcons(Theme.CATPPUCCIN_MOCHA,
        listOf(AppTheme.MATCH_KINLING, AppTheme.SAKURA_CREAM, AppTheme.KINLING_STORYBOOK, AppTheme.AMOLED_BLACK))

    /**
     * The open jar shades everything behind it up to the clock. A dark house turns a bright board to night, so the icons go
     * light. A bright house only dims it, but that makes no dark board any brighter.
     */
    @Test
    fun theClockStaysReadableOverTheOpenJar() {
        launch { app.store.appearance(Theme.CATPPUCCIN_MOCHA) }
        click("Games")
        ready()
        for ((house, skin, bright) in listOf(
            Triple(Theme.CATPPUCCIN_MOCHA, AppTheme.SAKURA_CREAM, false),
            Triple(Theme.AMOLED_BLACK, AppTheme.KINLING_STORYBOOK, false),
            Triple(Theme.CATPPUCCIN_MOCHA, AppTheme.MATCH_KINLING, false),
            Triple(Theme.STORYBOOK, AppTheme.AMOLED_BLACK, false),
            Triple(Theme.STORYBOOK, AppTheme.SAKURA_CREAM, true),
        )) {
            val what = "$skin in $house"
            app.store.appearance(house)
            graph.settings.update { it.copy(theme = skin) }
            sitDown(ActiveGame.BLOCK)
            advance(200)
            val home = !house.palette().isDark
            val open = skin.worn(house).palette.isLight to home
            assertEquals(what, open, icons())
            repeat(2) {
                click("120 coins in the jar")
                item("Our coin jar")
                advance(200)
                assertEquals("$what, under the jar", bright to home, icons())
                click("Close")
                item("120 coins in the jar")
                advance(200)
                assertEquals("$what, jar closed", open, icons())
            }
            click(HUB)
        }
    }

    /** Every room of the house in every theme, changed while it is open. */
    @Test
    fun theIconsFollowTheHouse() {
        launch()
        for (theme in Theme.entries + Theme.STORYBOOK) {
            app.store.appearance(theme)
            advance(100)
            val bright = !theme.palette().isDark
            assertEquals("$theme", bright to bright, icons())
        }
    }

    /** Out of a wide board, both the bars and their colours come home, whichever door it is. */
    @Test
    fun leavingAWideBoardGivesEverythingBack() {
        launch()
        click("Games")
        ready()
        graph.settings.update { it.copy(theme = AppTheme.AMOLED_BLACK) }
        for (door in listOf("Arcade settings", "Nursery", "Scrapbook", HUB)) {
            sitDown(ActiveGame.CRYSTAL)
            turn(across = true)
            assertFalse(barsShown())
            assertTrue("the board went on without a break", graph.crystalSession.active)
            click(door)
            advance(200)
            assertEquals(door, true to true, icons())
            assertTrue(door, barsShown())
            assertFalse(door, graph.crystalSession.active)
            turn(across = false)
        }
    }
}
