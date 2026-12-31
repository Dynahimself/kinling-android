package dev.dyna.kinling

import android.view.WindowInsets
import androidx.core.view.WindowCompat
import dev.dyna.nullblock.data.AppTheme
import dev.dyna.nullblock.ui.ActiveGame
import dev.dyna.nullblock.ui.theme.palette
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

    @Test
    fun aDarkSkinKeepsItsClockReadableHoweverTheWindowTurns() {
        val dark = AppTheme.entries.filter { !it.palette.isLight }
        assertTrue("$dark", dark.containsAll(listOf(AppTheme.AMOLED_BLACK, AppTheme.CATPPUCCIN_MOCHA)))
        val bright = true to true
        launch()
        click("Games")
        ready()
        for (skin in dark + AppTheme.SAKURA_CREAM) {
            val wanted = skin.palette.isLight to skin.palette.isLight
            assertEquals("before $skin", bright, icons())
            graph.settings.update { it.copy(theme = skin) }
            sitDown(ActiveGame.BLOCK)
            advance(200)
            assertEquals("$skin", wanted, icons())
            repeat(2) {
                turn(across = true)
                assertFalse("$skin has the whole wide window", barsShown())
                assertEquals("$skin, turned", wanted, icons())
                turn(across = false)
                assertTrue("$skin gives the bars back", barsShown())
                assertEquals("$skin, turned back", wanted, icons())
            }
            click("GAMES")
            item("Puzzle arcade")
            assertEquals("after $skin", bright, icons())
        }
    }

    /** Out of a wide board, both the bars and their colours come home. */
    @Test
    fun leavingAWideBoardGivesEverythingBack() {
        launch()
        click("Games")
        ready()
        graph.settings.update { it.copy(theme = AppTheme.AMOLED_BLACK) }
        sitDown(ActiveGame.CRYSTAL)
        turn(across = true)
        assertEquals(false to false, icons())
        assertFalse(barsShown())
        click("SETTINGS")
        item("‹ Back to your game")
        assertEquals(true to true, icons())
        assertTrue(barsShown())
    }
}
