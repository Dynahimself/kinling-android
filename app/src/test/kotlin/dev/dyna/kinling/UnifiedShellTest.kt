package dev.dyna.kinling

import androidx.compose.ui.geometry.Rect
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.settings.SettingsPage
import dev.dyna.kinling.ui.theme.*
import dev.dyna.nullblock.engine.GameMode
import dev.dyna.nullblock.ui.*
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Test
import dev.dyna.kinling.ui.Tab as Room
import dev.dyna.nullblock.ui.Tab as ArcadePage

/** One app: the same four tabs around every page, and nothing lost on the way between them. */
class UnifiedShellTest : HouseHarness() {
    private fun Phone.tabs(): List<Rect> = Room.entries.map { last(it.name) }

    private fun Phone.sitDown(game: ActiveGame = ActiveGame.BLOCK) {
        hub()
        click(game.title)
        ready()
        assertTrue("$game is on the table", graph.live(game).active)
    }

    @Test
    fun theTabsNeverMove() {
        for ((width, height, text) in listOf(Triple(390, 844, 1f), Triple(320, 640, 1f), Triple(1050, 590, 1f), Triple(640, 320, 1f),
            Triple(640, 320, 1.3f))) house(width, height, Theme.CATPPUCCIN_MOCHA, text) {
            val home = tabs()
            // What scrolls out of sight is cut to what is left of it.
            assertEquals("$width x $height at $text, every tab in full view", 1, home.map { it.height.roundToInt() }.toSet().size)
            fun check(where: String, open: Room) {
                assertEquals("$width x $height, $where", home, tabs())
                assertTrue("$width x $height, $where", selected(open.name))
                assertFalse("$where: no second row of tabs", shows("TELEMETRY") || shows("SETTINGS"))
            }
            for (game in ActiveGame.entries) {
                sitDown(game)
                check("the board of $game", Room.Games)
                click(LAB)
                idle(600)
                check("the lab of $game", Room.Games)
            }
            for (tab in Room.entries) {
                click(tab.name)
                idle(200)
                check(tab.name, tab)
            }
        }
    }

    /** Left by any tab in the middle of a Blitz, and found again to the tenth of a second. */
    @Test
    fun aBoardWaitsBehindTheOtherTabs() {
        house(height = 1000) {
            hub()
            graph.session.visit(GameMode.BLITZ)
            val s = graph.session
            for (away in listOf("Nursery", "Scrapbook", "Settings")) {
                sitDown()
                val (slot, cell) = Bot(3, .9).choose(s.engine!!)!!
                s.grab(slot)
                s.drop(slot, cell / 8, cell % 8, 0)
                idle(1500)
                val score = s.hud.score
                click(away)
                idle(400)
                val left = s.timeLeftMs
                assertFalse(away, s.active || s.ticking)
                assertStill("$away over a paused board", 3000)
                assertEquals(away, left, s.timeLeftMs)
                click("Games")
                assertEquals("$away: straight back to the board", ArcadePage.PLAY, home.arcade)
                idle(300)
                assertTrue(away, s.active && s.ticking)
                assertEquals(score, s.hud.score)
                assertTrue(away, s.timeLeftMs in left - 1000..left)
            }
        }
    }

    @Test
    fun gamesPressedAgainLeadsToTheHubAndTheHubLeadsBack() {
        played()
        house(theme = Theme.STARLIGHT_BERRY) {
            for (page in listOf(PLAY, LAB)) {
                sitDown(ActiveGame.CRYSTAL)
                click(page)
                idle(500)
                click("Games")
                idle(300)
                assertNull(page, home.arcade)
                assertTrue(page, shows("Right where you left it") && shows("Crystal Classic") && shows("points so far"))
                assertFalse(graph.crystalSession.active)
            }
            assertStill("a hub with a paused run")
            png("games_hub_resume_starlight")
            click("Back to the board")
            ready()
            assertTrue(graph.crystalSession.active)
            // On the hub itself the tab does nothing more.
            click("Games")
            click("Games")
            idle(200)
            assertTrue(shows("Puzzle arcade"))
        }
    }

    @Test
    fun aFinishedOrUntouchedBoardAsksForNobody() {
        house {
            hub()
            assertFalse(shows("Right where you left it"))
            sitDown()
            val (slot, cell) = Bot(3, .9).choose(graph.session.engine!!)!!
            graph.session.grab(slot)
            graph.session.drop(slot, cell / 8, cell % 8, 0)
            idle(1500)
            click(HUB)
            assertTrue(shows("Block Pure"))
            click("Back to the board")
            graph.session.forfeit()
            idle(2500)
            click("DISMISS")
            click(HUB)
            assertFalse(shows("Right where you left it"))
        }
    }

    /** The very sheet of the nursery, over a game that holds its breath. */
    @Test
    fun theJarOpensOverAPausedBoard() {
        played()
        for ((width, height) in listOf(390 to 844, 1050 to 590)) house(width, height, Theme.CATPPUCCIN_MOCHA) {
            hub()
            graph.session.visit(GameMode.BLITZ)
            sitDown()
            val s = graph.session
            idle(500)
            click(jar(120))
            idle(400)
            assertTrue(shows("Our coin jar"))
            assertEquals("the board is not left", ArcadePage.PLAY, home.arcade)
            assertFalse(s.active || s.ticking)
            val left = s.timeLeftMs
            assertStill("a jar over a board", 3000)
            assertEquals(left, s.timeLeftMs)
            png(if (width < 400) "nullblock_jar_mocha" else "nullblock_jar_mocha_landscape")
            click("Close")
            idle(300)
            assertTrue(s.active && s.ticking)
            // From the lab as well, which has no clock to stop.
            click(LAB)
            idle(500)
            click(jar(120))
            idle(300)
            assertTrue(shows("Our coin jar"))
            click("Play a game to earn coins!")
            idle(300)
            assertTrue("to all the games", shows("Puzzle arcade") && home.arcade == null)
        }
    }

    @Test
    fun theResultsLeadHomeToTheKid() {
        played()
        house(theme = Theme.CATPPUCCIN_MOCHA) {
            sitDown()
            graph.session.forfeit()
            idle(3000)
            assertTrue(shows("coins for Our Nursery!") && shows("Spend them on Mochi"))
            assertEquals(emptyList<String>(), clipped())
            png("nullblock_results_mocha")
            click("VISIT MOCHI")
            idle(400)
            assertEquals(Room.Nursery, home.tab)
            assertTrue(shows("Talk to Mochi"))
            assertStill("the nursery after a run")
            click("Games")
            ready()
            assertTrue("the next open board comes up, and not the finished one", shows("Puzzle arcade") && shows("Crystal Classic") && !shows("Block Pure"))
        }
        // A long name and an empty nest get a key that fits.
        for (kid in listOf(mochi.copy(name = "Bartholomew the 3rd"), null)) house(320, 640, text = 1.3f, kid = kid) {
            sitDown()
            graph.session.forfeit()
            idle(3000)
            assertEquals(emptyList<String>(), clipped())
            click("VISIT THE NURSERY")
            assertEquals(Room.Nursery, home.tab)
        }
    }

    /** What a tab says from afar, in a seal and in words. */
    @Test
    fun theTabsSayWhatWaitsBehindThem() {
        val needy = mochi.copy(careAlerts = listOf(CareAlert("hunger", "soon", "Mochi is really hungry", "Toast would do.")), unreadNotesCount = 12)
        house(theme = Theme.AMOLED_BLACK, kid = needy) {
            assertNull("its own banner says it better", state("Nursery"))
            assertEquals("12 unread notes", state("Scrapbook"))
            assertNull("nobody has played yet, and asking opens nothing", state("Games"))
            assertNull(arcade.visited)
            sitDown()
            assertEquals("Somebody needs you", state("Nursery"))
            assertNull("a board on show isn't waiting", state("Games"))
            val (slot, cell) = Bot(3, .9).choose(graph.session.engine!!)!!
            graph.session.grab(slot)
            graph.session.drop(slot, cell / 8, cell % 8, 0)
            idle(1500)
            click("Settings")
            idle(200)
            assertEquals("A game is paused", state("Games"))
            assertStill("the marks")
            png("shell_marks_amoled")
            click("Scrapbook")
            idle(200)
            assertNull(state("Scrapbook"))
        }
        // On the smallest phone in large print the seals still leave every name whole.
        for (theme in listOf(Theme.STICKERBOOK, Theme.HIGH_CONTRAST)) house(320, 640, theme, 1.3f, kid = needy) {
            click("Settings")
            idle(200)
            val names = Room.entries.map { it.name }
            assertEquals(emptyList<String>(), cut().filter { it in names })
            png("shell_marks_small_${theme.name.lowercase()}")
        }
    }

    /** A co-parent's move or a coin must not make a live board compose anything around it. */
    @Test
    fun aMoveOnTheBoardLeavesTheTabsAlone() {
        house {
            sitDown()
            val s = graph.session
            val before = tabs()
            repeat(3) {
                val (slot, cell) = Bot(it, .9).choose(s.engine!!)!!
                s.grab(slot)
                s.drop(slot, cell / 8, cell % 8, 0)
                idle(1200)
            }
            assertEquals(before, tabs())
            assertStill("a board between two moves")
        }
    }

    @Test
    fun theLabKeepsItsPlaceWhileSomebodyLooksElsewhere() {
        played()
        house(theme = Theme.CATPPUCCIN_MOCHA, height = 1100) {
            hub()
            click("Telemetry Lab")
            idle(900)
            click("RUNS")
            idle(600)
            assertTrue(selected("RUNS"))
            png("nullblock_lab_mocha")
            click("Nursery")
            idle(200)
            click("Games")
            idle(600)
            assertTrue("still in the lab", selected(LAB))
            assertTrue("and still on the same page of it", selected("RUNS"))
            click(PLAY)
            ready()
            click(LAB)
            idle(600)
            assertTrue(selected("RUNS"))
        }
    }

    /** The settings are one menu, and they know the way back to where they were asked for, whichever button asked. */
    @Test
    fun theSettingsTabKnowsTheWayBackToo() {
        house {
            sitDown(ActiveGame.WORDS)
            click("Settings")
            idle(200)
            assertEquals("the family's page stays the first one", SettingsPage.Kinling, home.settingsPage)
            click("‹ Back to your game")
            ready()
            assertTrue(graph.wordSession.active)
            click(TUNE)
            idle(200)
            assertEquals(SettingsPage.Look, home.settingsPage)
            assertEquals("Games leads back as well", ArcadePage.PLAY, home.arcade)
            click("Games")
            ready()
            assertTrue(graph.wordSession.active)
        }
    }

    /** A turned phone and a dragged window keep the page that is open, and the board on it. */
    @Test
    fun aTurnedPhoneKeepsTheBoardAndTheLab() {
        val dp = context.resources.displayMetrics.density
        house {
            sitDown(ActiveGame.CRYSTAL)
            for ((width, height) in listOf(844 to 390, 390 to 844)) {
                resize((width * dp).toInt(), (height * dp).toInt())
                idle(600)
                assertTrue("$width x $height", graph.crystalSession.active && selected(PLAY))
            }
            click(LAB)
            idle(600)
            click("RUNS")
            idle(300)
            for ((width, height) in listOf(844 to 390, 390 to 844)) {
                resize((width * dp).toInt(), (height * dp).toInt())
                idle(600)
                assertTrue("$width x $height", selected(LAB) && selected("RUNS"))
            }
        }
    }

    /** Everything that is played or read inside the shell, at night. */
    @Test
    fun boardsAfterDark() {
        played(history = true)
        for ((theme, size) in listOf(Theme.STARLIGHT_BERRY to (390 to 844), Theme.CATPPUCCIN_MOCHA to (1050 to 590))) house(size.first, size.second, theme) {
            // The lab opens on the game that was played last.
            for (game in ActiveGame.entries.reversed()) {
                sitDown(game)
                assertEquals(emptyList<String>(), clipped())
                png("dark_${game.name.lowercase()}_${theme.name.lowercase()}")
            }
            click(LAB)
            await("High score")
            idle(1200)
            assertEquals(emptyList<String>(), clipped())
            png("dark_lab_${theme.name.lowercase()}")
        }
    }
}
