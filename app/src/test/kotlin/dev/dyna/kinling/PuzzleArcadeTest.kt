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

/** The arcade as a part of the house: its hub, its skins, its settings, and the silence it leaves behind. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi", application = Application::class)
class PuzzleArcadeTest : HouseHarness() {
    // The hub

    @Test
    fun hub() {
        played(history = true)
        house {
            click("Games")
            ready()
            for (text in listOf("Puzzle arcade", "Block", "Crystal", "Words", "Telemetry Lab", "Play with Mochi", "Peek-a-Boo".hyphens(), "Block Tower", "Star Catch"))
                assertTrue(text, shows(text))
            assertTrue("a paused board says so", shows("Paused · "))
            assertStill("the hub")
            png("games_hub_portrait")
        }
        house(1050, 590, Theme.COTTAGE) {
            click("Games")
            ready()
            png("games_hub_landscape")
            assertEquals(emptyList<String>(), cut())
        }
    }

    /** Four tabs and five modes a game, on the narrowest phone, in the largest text most people use, and across a desk. */
    @Test
    fun everythingInTheShellCanBeReadInEveryWindow() {
        played()
        val sizes = listOf(Triple(320, 2300, 1f), Triple(320, 2700, 1.3f), Triple(390, 2200, 1f), Triple(390, 2400, 1.3f), Triple(720, 360, 1f),
            Triple(1050, 590, 1.3f), Triple(1280, 720, 1f))
        val cut = mutableListOf<String>()
        for ((width, height, text) in sizes) for (theme in listOf(Theme.STORYBOOK, Theme.STICKERBOOK)) {
            house(width, height, theme, text, coins = 14_820) {
                click("Games")
                ready()
                val where = "$width x $height at $text, $theme"
                cut().mapTo(cut) { "$where: $it" }
                for (tab in dev.dyna.kinling.ui.Tab.entries) assertTrue("$where ${tab.name}", bounds(tab.name, exact = true).width > 40)
                if (width == 320 && text > 1 && theme == Theme.STICKERBOOK) png("games_hub_small_large_text")
            }
        }
        assertEquals(emptyList<String>(), cut)
    }

    @Test
    fun anEmptyNestAndAnOlderServerStillHaveGames() {
        house(kid = null, coins = null, height = 1700) {
            click("Games")
            ready()
            assertTrue(shows("Somebody is missing"))
            assertFalse(shows("coins in our jar"))
            click("Block")
            ready()
            graph.session.forfeit()
            idle(2500)
            assertTrue(shows("PLAY AGAIN"))
            assertFalse("no jar, no coins", shows("coins for"))
            click("DISMISS")
            click(HUB)
            click("Somebody is missing")
            assertTrue(home.adopting)
        }
    }

    @Test
    fun aModePillLeadsStraightToItsBoard() {
        house(height = 2200) {
            click("Games")
            ready()
            for ((game, mode) in listOf(ActiveGame.BLOCK to "Flux", ActiveGame.CRYSTAL to "Arcane", ActiveGame.WORDS to "Cipher")) {
                click(mode)
                ready()
                assertEquals(game, graph.games.game)
                assertTrue("$mode is on the table", graph.live(game).active)
                val now = when (game) {
                    ActiveGame.BLOCK -> graph.session.mode.name
                    ActiveGame.CRYSTAL -> graph.crystalSession.mode.name
                    ActiveGame.WORDS -> graph.wordSession.mode.name
                }
                assertEquals(mode.uppercase(), now)
                click(HUB)
                idle(300)
                assertTrue(selected(mode))
            }
        }
    }

    /**
     * A board and the lab between the tabs of the house: the way out, the way over, the jar and the settings share one line,
     * and each of them keeps its whole name and its own place in it.
     */
    @Test
    fun theBridgedArcadeCanBeReadInEveryWindow() {
        played()
        val cut = mutableListOf<String>()
        for ((width, height) in listOf(1050 to 590, 640 to 320, 320 to 640)) for (text in listOf(1f, 1.3f)) for (coins in listOf(9_999, 14_820)) {
            house(width, height, if (text > 1) Theme.CATPPUCCIN_MOCHA else Theme.STORYBOOK, text, coins) {
                click("Games")
                ready()
                for (game in ActiveGame.entries) {
                    click(game.title)
                    ready()
                    val where = "$width x $height at $text, $coins coins, $game"
                    for (page in listOf(LAB, PLAY)) {
                        click(page)
                        idle(900)
                        clipped().mapTo(cut) { "$where, $page: $it" }
                        val line = listOf(HUB, PLAY, LAB, jar(coins), TUNE).map { bounds(it, exact = true) }
                        for ((left, right) in line.zipWithNext()) assertTrue("$where, $page: $line", left.right <= right.left && left.width > 0)
                        assertTrue("$where, $page: all in one line", line.maxOf { it.top } < line.minOf { it.bottom })
                        val tabs = dev.dyna.kinling.ui.Tab.entries.map { bounds(it.name, exact = true) }
                        if (Host.wide(width.toFloat(), height.toFloat())) assertTrue("$where, $page: beside the tabs", line.first().left >= tabs.maxOf { it.right })
                        else {
                            assertTrue("$where, $page: over the tabs", line.first().bottom <= tabs.minOf { it.top })
                            assertTrue("$where, $page: $line", line.last().right <= this.width - 7 * scale)
                        }
                    }
                    if (game == ActiveGame.BLOCK && coins == 9_999) png(when {
                        height == 590 -> if (text == 1f) "nullblock_landscape_bridged" else "nullblock_landscape_bridged_large_text"
                        height == 320 -> if (text == 1f) "nullblock_landscape_small" else "nullblock_landscape_small_large_text"
                        else -> if (text == 1f) "nullblock_bridged_small" else "nullblock_bridged_small_large_text"
                    })
                    click(HUB)
                }
            }
        }
        assertEquals(cut.joinToString("\n"), 0, cut.size)
    }

    @Test
    fun theResultsCard() {
        played()
        house(theme = Theme.STICKERBOOK) {
            click("Games")
            ready()
            click("Block")
            ready()
            graph.session.forfeit()
            idle(3000)
            assertTrue(shows("coins for Our Nursery!"))
            assertTrue(shows("VISIT MOCHI"))
            assertEquals(emptyList<String>(), clipped())
            assertStill("a results card that was read")
            png("nullblock_results_coins")
        }
    }

    @Test
    fun telemetry() {
        played(history = true)
        house(height = 1100) {
            click("Games")
            ready()
            click("Telemetry Lab")
            await("High score")
            idle(1200)
            png("nullblock_telemetry_portrait")
            // The lab was opened from the hub, so that is where Back leads.
            click(HUB)
            assertNull(home.arcade)
            assertTrue(shows("Puzzle arcade"))
        }
    }

    // Leaving

    /** Blitz is the only thing in the arcade that ever wakes the phone by itself, so it makes the hardest test. */
    @Test
    fun everyWayOutStopsTheClockAndEveryFrame() {
        val ways = listOf<Pair<String, Phone.() -> Unit>>(
            "the hub" to { click(HUB) },
            "the settings of the arcade" to { click(TUNE) },
            "Games, pressed again" to { click("Games") },
            "the nursery" to { click("Nursery") },
            "the scrapbook" to { click("Scrapbook") },
            "the settings" to { click("Settings") },
            "the lab" to { click(LAB) },
            "the coin jar" to { click(jar(120)) },
            "a notification" to { home.navigate(dev.dyna.kinling.ui.Tab.Nursery) },
        )
        for ((name, leave) in ways) house(height = 1000) {
            click("Games")
            ready()
            graph.session.visit(GameMode.BLITZ)
            click("Block")
            ready()
            val s = graph.session
            assertTrue("$name: the clock runs", s.active && s.ticking)
            val left = s.timeLeftMs
            idle(1000)
            assertTrue(s.timeLeftMs < left)
            leave()
            idle(600)
            assertFalse(name, s.active)
            assertFalse(name, s.ticking)
            val banked = s.timeLeftMs
            assertStill(name, 4000)
            assertEquals("$name: not a tenth is lost", banked, s.timeLeftMs)
            assertTrue("$name: it waits", s.report == null)
        }
    }

    // The settings

    private fun reopened() = SettingsRepository(context).settings.value

    /** Every one of the games' settings, turned by hand from the house's own menu, in effect at once and after a restart. */
    @Test
    fun everyArcadeSettingIsInTheMenu() {
        house(height = 4200) {
            click("Settings")
            idle(300)
            for (page in SettingsPage.entries) assertTrue(page.title, shows(page.title))
            click("Arcade look")
            ready()
            val dials = AppSettings::class.java.declaredFields.filter { !it.isSynthetic && !java.lang.reflect.Modifier.isStatic(it.modifiers) }
                .onEach { it.isAccessible = true }
            assertEquals("a new setting needs a place in this menu, and in this test", 19, dials.size)
            fun turns(vararg changed: String, turn: () -> Unit) {
                val before = graph.settings.settings.value
                turn()
                idle(60)
                val now = graph.settings.settings.value
                assertEquals(changed.toSet(), dials.filter { it.get(now) != it.get(before) }.map { it.name }.toSet())
                assertEquals("saved", now, reopened())
            }
            for (theme in AppTheme.entries - AppTheme.MATCH_KINLING + AppTheme.MATCH_KINLING) turns("theme") {
                // "Storybook" and its two sisters are shown once as a skin, and never as the house's own theme.
                click(theme.label)
                assertEquals(theme, graph.settings.settings.value.theme)
            }
            turns("boardSurface") { click("Checker") }
            turns("blockStyle") { click("Quilt") }
            turns("crystalStyle") { click("Holo") }
            turns("gemShapes") { click("Paw") }
            turns("gemShapes") { click("Celestial") }
            turns("wordTiles") { click("Wood tiles") }
            click("Arcade feel")
            idle(300)
            turns("juice", "fxIntensity", "crystalFx", "wordFx") { clickBeside("All games", "Still") }
            turns("juice") { clickBeside("Juice", "Arcade") }
            turns("fxIntensity") { clickBeside("Block FX", "Reduced") }
            turns("crystalFx") { clickBeside("Crystal FX", "Hyper") }
            turns("wordFx") { clickBeside("Word FX", "Subtle") }
            turns("swapHint") { clickBeside("Swap hint", "8 s") }
            turns("dealing") { clickBeside("Dealing", "Random") }
            turns("soundPack") { clickBeside("Sound pack", "Cozy") }
            turns("audio") { clickBeside("Sound", "Low") }
            turns("haptics") { clickBeside("Haptics", "Strong") }
            turns("thumbLift") { clickBeside("Thumb lift", "High") }
            turns("ghostPreview") { clickBeside("Drop preview", "Footprint") }
            turns("trayLayout") { clickBeside("Tray", "Compact") }
            turns("liveHud") { clickBeside("Live stats", "Nerd") }
            graph.settings.update { it.copy(theme = AppTheme.OCEAN_BREEZE) }
            val now = graph.settings.settings.value
            assertEquals("every single one was turned", emptyList<String>(), dials.filter { it.get(now) == it.get(AppSettings()) }.map { it.name })
        }
    }

    /** Resetting the arcade leaves the family alone, and nothing happens on a single tap. */
    @Test
    fun resettingTheArcadeTouchesNothingOfTheFamily() {
        played()
        house(coins = 77) {
            click("Settings")
            click("Arcade data")
            ready()
            assertTrue(graph.session.best > 0)
            for (text in listOf("EXPORT JSON", "EXPORT CSV", "FAIRNESS AND SCORING")) assertTrue(text, shows(text))
            click("FAIRNESS AND SCORING")
            idle(400)
            assertTrue(shows("A 58-piece bag"))
            click("Close")
            idle(400)
            click("RESET ARCADE STATS")
            idle(300)
            assertTrue(shows("Nothing of your family is touched"))
            click("CONTINUE")
            idle(300)
            assertTrue("still there", graph.session.best > 0)
            click("DELETE ALL")
            pumpUntil("the reset") { !graph.session.busy && graph.session.best == 0L && !graph.crystalSession.busy && !graph.wordSession.busy }
            await("Arcade stats deleted")
            assertEquals(0, graph.session.engine!!.moves)
            val family = KinlingStore(context)
            assertEquals(77, family.nursery!!.householdCoins)
            assertEquals(listOf("Mochi"), family.nursery!!.kids.map { it.name })
            assertNotNull(family.session)
        }
    }

    @Test
    fun settingsOpenedFromABoardLeadBackToIt() {
        house {
            click("Games")
            ready()
            click("Crystal")
            ready()
            click(TUNE)
            idle(300)
            assertEquals(SettingsPage.Look, home.settingsPage)
            assertStill("the look of the arcade")
            click("‹ Back to your game")
            ready()
            assertTrue(graph.crystalSession.active)
            // Another tab in between, and the way back is the ordinary one.
            click(TUNE)
            click("Nursery")
            click("Settings")
            idle(100)
            assertFalse(shows("Back to your game"))
        }
    }

    /** The board and the lab turn into each other behind the house's back. The way back leads to the one that was in view. */
    @Test
    fun theWayBackFromTheSettingsLeadsToThePageThatWasLeft() {
        val ways = listOf<Pair<String, Phone.(String) -> Unit>>("the button" to { click(it) }, "Back" to { home.back() })
        for ((way, back) in ways) house {
            click("Games")
            ready()
            click("Telemetry Lab")
            idle(600)
            assertTrue(selected(LAB))
            click(PLAY)
            ready()
            click(TUNE)
            idle(300)
            assertFalse(shows("‹ Back to Telemetry Lab"))
            assertTrue(shows("‹ Back to your game"))
            back("‹ Back to your game")
            ready()
            assertTrue("$way: on the board", selected(PLAY))
            assertTrue(graph.live(graph.games.game).active)

            click(HUB)
            click("Block")
            ready()
            click(LAB)
            idle(600)
            click(TUNE)
            idle(300)
            assertFalse(shows("‹ Back to your game"))
            assertTrue(shows("‹ Back to Telemetry Lab"))
            back("‹ Back to Telemetry Lab")
            idle(600)
            assertTrue("$way: in the lab", selected(LAB))
            assertFalse(graph.session.active)
        }
    }

    /** Either way back is a single line, on the smallest phone in large print too. */
    @Test
    fun theWayBackFitsOnOneLine() {
        house(320, 800, text = 1.3f) {
            val dp = context.resources.displayMetrics.density
            for ((page, label) in listOf(PLAY to "‹ Back to your game", LAB to "‹ Back to Telemetry Lab")) {
                hub()
                click("Block")
                ready()
                click(page)
                idle(600)
                click(TUNE)
                idle(300)
                val pill = bounds(label, exact = true)
                assertTrue("$label: $pill", pill.height < 56 * dp && pill.left >= 10 * dp && pill.right <= 310 * dp)
                assertFalse(cut().contains(label))
                if (page == LAB) png("big_settings_back_to_lab_small")
            }
        }
    }

    /** All four pages: every word whole, on the smallest phone, in large print, and on a desk. */
    @Test
    fun everySettingsPageCanBeReadInEveryWindow() {
        played()
        val sizes = listOf(Triple(320, 4600, 1f), Triple(320, 5600, 1.3f), Triple(390, 4600, 1.3f), Triple(1050, 2400, 1f), Triple(1050, 2800, 1.3f))
        val cut = mutableListOf<String>()
        for ((width, height, text) in sizes) house(width, height, Theme.COTTAGE, text, coins = 14_820) {
            click("Settings")
            for (page in SettingsPage.entries) {
                click(page.title)
                if (page == SettingsPage.Look) ready()
                idle(2600)
                cut().mapTo(cut) { "${page.title}, $width at $text: $it" }
                if (width == 320 && text > 1) png("big_settings_small_${page.name.lowercase()}")
            }
        }
        assertEquals(emptyList<String>(), cut)
    }

    @Test
    fun bigSettings() {
        house {
            click("Settings")
            idle(300)
            png("big_settings_kinling")
            click("Arcade look")
            ready()
            png("big_settings_arcade_look")
            click("Arcade feel")
            idle(2600)
            assertStill("the feel of the arcade")
            png("big_settings_arcade_feel")
            click("Arcade data")
            idle(600)
            png("big_settings_arcade_data")
            // The games in a look of their own leave the page around their pictures as it was.
            graph.settings.update { it.copy(theme = AppTheme.STARLIGHT_BERRY) }
            click("Arcade look")
            idle(600)
            png("big_settings_arcade_own_look")
        }
        house(theme = Theme.CATPPUCCIN_MOCHA) {
            graph.settings.update { it.copy(theme = AppTheme.MATCH_KINLING) }
            click("Settings")
            click("Arcade look")
            ready()
            png("dark_settings_arcade_look")
            click("Arcade feel")
            idle(2600)
            png("dark_settings_arcade_feel")
            click("Arcade data")
            idle(600)
            png("dark_settings_arcade_data")
        }
        house(1050, 620, Theme.STICKERBOOK) {
            click("Settings")
            click("Arcade look")
            ready()
            png("big_settings_landscape")
        }
    }
}
