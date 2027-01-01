package dev.dyna.kinling.ui.games

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.nursery.CoinPill
import dev.dyna.kinling.ui.theme.*
import dev.dyna.nullblock.*
import dev.dyna.nullblock.crystal.CrystalMode
import dev.dyna.nullblock.data.AppSettings
import dev.dyna.nullblock.engine.GameMode
import dev.dyna.nullblock.ui.ActiveGame
import dev.dyna.nullblock.ui.GamePoster
import dev.dyna.nullblock.ui.grouped
import dev.dyna.nullblock.ui.theme.NullBlockTheme
import dev.dyna.nullblock.words.WordMode
import dev.dyna.nullblock.ui.Tab as ArcadePage

/** The run somebody left in the middle, the latest table first, or null when every board is empty or finished. */
internal fun AppGraph.waiting() = (listOf(games.game) + ActiveGame.entries).firstOrNull { table(it).open }

/** Everything there is to play. The puzzles are for parents, the mini-games for two, and all of it fills one jar. */
@Composable
internal fun GamesHub(home: Family, kid: KidSummary?, wide: Boolean) {
    val graph = rememberArcade().graph
    val settings by graph.settings.settings.collectAsState()
    fun open(game: ActiveGame, page: ArcadePage = ArcadePage.PLAY) {
        graph.games.game = game
        home.enterArcade(page)
        home.sound(Cue.Drop)
    }
    val lab: @Composable () -> Unit = {
        Ticket("chart", "Telemetry Lab", "Every run, heatmap and habit, and your data to take along.", palette.sky) {
            open(graph.games.game, ArcadePage.TELEMETRY)
        }
    }
    val puzzles: @Composable ColumnScope.() -> Unit = {
        Text("Puzzle arcade", style = type.titleLarge, modifier = Modifier.semantics { heading() })
        for (game in ActiveGame.entries) Cabinet(graph, game, settings) { open(game) }
    }
    val together: @Composable ColumnScope.() -> Unit = {
        Text(
            if (kid == null) "Mini-games" else "Play with ${kid.name}",
            style = type.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        if (kid == null)
            Ticket("egg", "Somebody is missing", "Adopt a Kinling, and these three games are for the two of you.", palette.butter) {
                home.error = null
                home.adopting = true
            }
        else MiniGames(home, kid)
    }
    val paused = graph.waiting()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val split = wide && maxWidth >= 740.dp
        val spacing = Arrangement.spacedBy(12.dp)
        Column(
            Modifier.widthIn(max = if (split) 1024.dp else 530.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(15.dp),
            verticalArrangement = spacing,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (kid != null) Cheer(kid)
                Text("Games", style = type.headlineMedium, modifier = Modifier.weight(1f).semantics { heading() })
                CoinPill(home)
            }
            Text(
                when {
                    kid == null && home.coins == null -> "A little break for everybody."
                    kid == null -> "Every round drops coins into our jar."
                    home.coins == null -> "${kid.name} is cheering for you."
                    else -> "${kid.name} is cheering for you. Every round drops coins into our jar."
                },
                style = type.bodyMedium,
                color = palette.quiet,
            )
            if (paused != null) Resume(graph, paused, settings, wide) { open(paused) }
            if (split) Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(Modifier.weight(1.15f), verticalArrangement = spacing, content = puzzles)
                Column(Modifier.weight(1f), verticalArrangement = spacing) {
                    together()
                    lab()
                }
            } else {
                puzzles()
                lab()
                together()
            }
        }
    }
}

/** What the hub shows of one puzzle: where it stands, and a way straight into each of its modes. */
private class Table(val open: Boolean, val score: Long, val best: Long, val hint: String, val current: Int, val modes: List<String>, val visit: (Int) -> Unit) {
    /** An open run waits where it was left. Without one, there is the best to beat. */
    val line get() = if (open) "Paused · ${grouped(score)}" else if (best > 0) "Best ${grouped(best)}" else null
}

private fun <M : Enum<M>> modes(all: List<M>) = all.map { ArcadeRun.mode(it.name).replaceFirstChar(Char::titlecase) }

private fun AppGraph.table(game: ActiveGame): Table = when (game) {
    ActiveGame.BLOCK -> with(session) {
        Table(report == null && hud.moves > 0, hud.score, best, "Fit the pieces, clear the lines.", mode.ordinal, modes(GameMode.entries)) {
            visit(GameMode.entries[it])
        }
    }
    ActiveGame.CRYSTAL -> with(crystalSession) {
        Table(report == null && hud.moves > 0, hud.score, best, "Swap the gems, start a chain.", mode.ordinal, modes(CrystalMode.entries)) {
            visit(CrystalMode.entries[it])
        }
    }
    ActiveGame.WORDS -> with(wordSession) {
        Table(report == null && hud.words > 0, hud.score, best, "Find every word on the board.", mode.ordinal, modes(WordMode.entries)) {
            visit(WordMode.entries[it])
        }
    }
}

/** The kid of the house, watching from its own cushion. It sits still, like everything in the hub. */
@Composable
private fun Cheer(kid: KidSummary) {
    val p = palette
    Box(
        Modifier.size(58.dp).clip(CircleShape).background(p.chosen).border(p.borderWidth, p.edge, CircleShape),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Kinling(
            kid.portrait().let { if (kid.isSleeping || kid.stage == Stage.egg) it else it.copy(pose = Pose.wave) },
            Modifier.size(54.dp).semantics { contentDescription = "${kid.name}, cheering" },
            frozen,
            // A bat asleep hangs from the rim.
            above = 4.dp,
        )
    }
}

/** A game that was left in the middle comes before everything else, with one large way back to it. */
@Composable
private fun Resume(graph: AppGraph, game: ActiveGame, settings: AppSettings, wide: Boolean, open: () -> Unit) {
    val p = palette
    val table = graph.table(game)
    // By day a sunny card. At night a slab of amber would outshine everything on the page.
    val ground = if (p.isDark) p.chosen else p.butter
    Paper(color = ground) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                NullBlockTheme(settings, bars = false) { GamePoster(game, settings) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Right where you left it", style = type.labelMedium, color = p.legible(p.quiet, ground))
                    Text("${game.title} ${table.modes[table.current]}", style = type.titleLarge)
                    Text("${grouped(table.score)} points so far", style = type.bodyMedium)
                }
                // Within reach of what it is about, and not a bar across a whole desktop.
                if (wide) Box(Modifier.width(240.dp)) { Continue("Back to the board", onClick = open) }
            }
            if (!wide) Continue("Back to the board", onClick = open)
        }
    }
}

@Composable
private fun Cabinet(graph: AppGraph, game: ActiveGame, settings: AppSettings, open: () -> Unit) {
    val table = graph.table(game)
    Paper {
        Column(
            Modifier.clickable(role = Role.Button, onClickLabel = "Play ${game.title}", onClick = open).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                NullBlockTheme(settings, bars = false) { GamePoster(game, settings) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(game.title, style = type.titleLarge)
                    Text(table.hint, style = type.bodyMedium)
                    table.line?.let { Tag(it, palette.butter, "star") }
                }
            }
            Pills {
                for ((i, mode) in table.modes.withIndex()) Mode(mode, i == table.current) {
                    table.visit(i)
                    open()
                }
            }
        }
    }
}

/** One row across the card, each pill as wide as its name and an equal share of the rest. Too tight for that, they take two. */
@Composable
private fun Pills(content: @Composable () -> Unit) = Layout(content, Modifier.fillMaxWidth()) { pills, room ->
    val gap = 5.dp.roundToPx()
    val names = pills.map { it.maxIntrinsicWidth(Constraints.Infinity) }
    fun spare(row: List<Int>) = room.maxWidth - gap * (row.size - 1) - row.sumOf { names[it] }
    val all = pills.indices.toList()
    val rows = if (spare(all) >= all.size * 14.dp.roundToPx()) listOf(all) else all.chunked((all.size + 1) / 2)
    val placed = rows.map { row ->
        val spare = spare(row).coerceAtLeast(0)
        row.mapIndexed { n, i -> pills[i].measure(Constraints.fixedWidth(names[i] + spare * (n + 1) / row.size - spare * n / row.size)) }
    }
    val high = placed.first().first().height
    layout(room.maxWidth, high * rows.size + gap * (rows.size - 1)) {
        placed.forEachIndexed { line, row ->
            var x = 0
            for (pill in row) {
                pill.placeRelative(x, line * (high + gap))
                x += pill.width + gap
            }
        }
    }
}

@Composable
private fun Mode(name: String, on: Boolean, open: () -> Unit) {
    val p = palette
    val ground = if (on) p.chosen else p.paper
    Box(
        Modifier.height(44.dp)
            .clip(CircleShape)
            .background(ground)
            .border(if (on) 2.dp else 1.dp, if (on) p.primary else p.edge, CircleShape)
            .semantics { selected = on }
            .clickable(role = Role.Button, onClick = open),
        contentAlignment = Alignment.Center,
    ) {
        Text(name, style = type.labelSmall, color = p.legible(p.ink, ground), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Ticket(icon: String, title: String, line: String, color: androidx.compose.ui.graphics.Color, open: () -> Unit) {
    Paper(color = color) {
        Row(
            Modifier.clickable(role = Role.Button, onClick = open).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Doodle(icon, Modifier.size(46.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = type.titleMedium)
                Text(line, style = type.bodyMedium)
            }
            Text("›", style = type.headlineMedium, color = palette.legible(palette.primary, color))
        }
    }
}

private val Game.motif
    get() =
        when (this) {
            Game.peek_a_boo -> "curtain"
            Game.block_tower -> "blocks"
            else -> "wish"
        }

private val Game.length
    get() =
        when (this) {
            Game.peek_a_boo -> "6 peeks"
            Game.block_tower -> "9 blocks"
            else -> "15 seconds"
        }

@Composable
private fun MiniGames(home: Family, kid: KidSummary) {
    val p = palette
    Paper {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Kinling(kid.portrait().awake(), Modifier.size(64.dp), frozen)
                Text(
                    if (kid.stage == Stage.egg) "An egg can cheer along. The coins count all the same."
                    else "Play a round, then tell ${kid.name} all about it.",
                    style = type.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for ((i, game) in listOf(Game.peek_a_boo, Game.block_tower, Game.star_catch).withIndex()) {
                    val ground = listOf(p.lavender, p.sky, p.butter)[i]
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        Modifier.weight(1f)
                            .fillMaxHeight()
                            .clip(shape)
                            .background(ground)
                            .border(p.borderWidth, p.edge, shape)
                            .clickable(enabled = !home.busy, role = Role.Button) {
                                home.error = null
                                home.game = game
                                home.sound(Cue.Drop)
                            }
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Doodle(game.motif, Modifier.size(48.dp))
                        Text(
                            (home.catalog.option(game.name)?.label ?: game.label()).hyphens(),
                            style = type.labelMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).wrapContentHeight(),
                        )
                        val best = home.store.best(game)
                        Text(if (best > 0) "Best $best" else game.length, style = type.labelSmall, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
