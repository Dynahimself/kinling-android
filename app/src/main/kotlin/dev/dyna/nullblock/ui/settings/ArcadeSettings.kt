package dev.dyna.nullblock.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.dyna.nullblock.AppGraph
import dev.dyna.nullblock.data.AppSettings
import dev.dyna.nullblock.telemetry.CrystalStatsFilter
import dev.dyna.nullblock.telemetry.StatsFilter
import dev.dyna.nullblock.telemetry.WordStatsFilter
import dev.dyna.nullblock.ui.ActiveGame
import dev.dyna.nullblock.ui.GameSwitcher
import dev.dyna.nullblock.ui.Notices
import dev.dyna.nullblock.ui.components.Sheet
import dev.dyna.nullblock.ui.crystal.CrystalFairnessPage
import dev.dyna.nullblock.ui.game.FairnessPage
import dev.dyna.nullblock.ui.rememberExporter
import dev.dyna.nullblock.ui.tap
import dev.dyna.nullblock.ui.theme.LocalHouse
import dev.dyna.nullblock.ui.theme.LocalPalette
import dev.dyna.nullblock.ui.theme.NullBlockTheme
import dev.dyna.nullblock.ui.theme.skin
import dev.dyna.nullblock.ui.theme.worn
import dev.dyna.nullblock.ui.words.WordFairnessPage

/** The arcade's three pages in Kinling's settings menu. Between them they hold every setting the games have. */
enum class ArcadePane(internal val title: String) { LOOK("Arcade look"), FEEL("Arcade feel"), DATA("Arcade data") }

/**
 * One [pane] of the arcade's settings under the menu's own [top]. It wears the skin the games wear, so all of it is the
 * preview, and a dark skin makes it a dark room in a bright house. Sheets and questions cover the menu as well.
 */
@Composable
fun ArcadeSettings(graph: AppGraph, pane: ArcadePane, wide: Boolean, top: @Composable () -> Unit) {
    val s by graph.settings.settings.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val tap = remember(graph) { { graph.tap() } }
    val tell = { text: String -> graph.session.notice = text }
    val export = rememberExporter(graph, tell)
    var exported by rememberSaveable { mutableStateOf(graph.games.game) }
    // Null while the rules are closed.
    var rules by rememberSaveable { mutableStateOf<ActiveGame?>(null) }
    var confirming by remember { mutableStateOf(false) }
    for (game in ActiveGame.entries) Notices(graph.live(game), snackbar)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            top()
            NullBlockTheme(s, tap, bars = false) {
                Room(s, pane, wide) {
                    val pick = remember(graph) {
                        { change: (AppSettings) -> AppSettings ->
                            with(graph.settings.settings.value) { if (change(this) != this) tap() }
                            graph.settings.update(change)
                        }
                    }
                    when (pane) {
                        ArcadePane.LOOK -> Halves(wide, 18.dp, { ThemeTab(s, pick) }) { PiecesTab(s, graph.settings, pick) }
                        ArcadePane.FEEL -> Halves(wide, 10.dp, { MotionFeel(s, graph.settings, graph.feedback, tap) }) {
                            HandFeel(s, graph.settings, graph.feedback)
                        }
                        ArcadePane.DATA -> DataTab(exported, { exported = it }, { game, format ->
                            when (game) {
                                ActiveGame.BLOCK -> export.block(format, StatsFilter())
                                ActiveGame.CRYSTAL -> export.crystal(format, CrystalStatsFilter())
                                ActiveGame.WORDS -> export.words(format, WordStatsFilter())
                            }
                        }, {
                            tap()
                            rules = exported
                        }) { confirming = true }
                    }
                }
            }
        }
        NullBlockTheme(s, tap, bars = false) {
            val p = LocalPalette.current
            rules?.let { game ->
                Sheet("Seed and fairness", { rules = null }) {
                    GameSwitcher(game, { rules = it }, Modifier.fillMaxWidth().padding(bottom = 14.dp), 40.dp)
                    // New runs start at the board. Here is only the rule book.
                    when (game) {
                        ActiveGame.BLOCK -> FairnessPage(graph.session, null)
                        ActiveGame.CRYSTAL -> CrystalFairnessPage(graph.crystalSession, null)
                        ActiveGame.WORDS -> WordFairnessPage(graph.wordSession, null)
                    }
                }
            }
            if (confirming) ResetFlow({ confirming = false }) {
                confirming = false
                graph.resetAll { ok -> if (ok) tell("Arcade stats deleted") }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)) {
                Snackbar(it, containerColor = p.notice, contentColor = p.onNotice, shape = RoundedCornerShape(12.dp))
            }
        }
    }
}

/** The page itself: the look on show stays at the top while everything below it scrolls. */
@Composable
private fun ColumnScope.Room(s: AppSettings, pane: ArcadePane, wide: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    // In the house's own skin this is just another page of the house. Any other is a room of its own.
    val house = LocalHouse.current
    val room = if (s.theme.worn(house) == house.skin) Modifier.padding(horizontal = 15.dp)
        else Modifier.padding(horizontal = 6.dp).clip(shape).background(p.base).border(1.dp, p.hairline, shape).padding(horizontal = 9.dp).padding(top = 10.dp)
    Column(Modifier.weight(1f).align(Alignment.CenterHorizontally).widthIn(max = if (wide && pane != ArcadePane.DATA) 1024.dp else 560.dp)
        .fillMaxWidth().then(room), Arrangement.spacedBy(8.dp)) {
        if (pane != ArcadePane.DATA) Showcase(s, title = pane.title)
        // A page keeps its own place while the menu is open.
        Column(Modifier.weight(1f).clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).verticalScroll(key(pane) { rememberScrollState() })
            .padding(top = 4.dp, bottom = 18.dp), Arrangement.spacedBy(if (pane == ArcadePane.LOOK) 18.dp else 10.dp), content = content)
    }
}

/** Two halves of a page, beside each other where there is room for both. */
@Composable
private fun ColumnScope.Halves(wide: Boolean, gap: Dp, one: @Composable () -> Unit, other: @Composable () -> Unit) {
    if (!wide) {
        one()
        other()
    } else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(gap)) { one() }
        Column(Modifier.weight(1f), Arrangement.spacedBy(gap)) { other() }
    }
}
