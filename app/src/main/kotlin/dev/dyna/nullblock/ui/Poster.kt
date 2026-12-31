package dev.dyna.nullblock.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.dyna.nullblock.data.AppSettings
import dev.dyna.nullblock.ui.settings.rememberSample
import dev.dyna.nullblock.ui.theme.LocalPalette

// Sixteen cells each, row by row. A block hue or -1 for a bare cell, a gem without any three in line, and four words.
private val BLOCKS = intArrayOf(-1, 5, -1, -1, 2, 5, 5, -1, 2, 2, 5, 6, 3, 3, 0, 6)
private val GEMS = intArrayOf(0, 3, 1, 4, 5, 0, 2, 1, 3, 4, 5, 2, 1, 2, 0, 3)
private const val LETTERS = "STARHOMEPLAYKIND"
private const val FOUND = 2

/**
 * A corner of [game]'s board in the player's own look, painted by the games' own art. A still: it is drawn once,
 * rebuilt only when that look changes, and asks for no frames.
 */
@Composable
fun GamePoster(game: ActiveGame, s: AppSettings, modifier: Modifier = Modifier, side: Dp = 22.dp) {
    val p = LocalPalette.current
    val px = with(LocalDensity.current) { side.toPx() }
    val sample = rememberSample(p, s, px)
    Canvas(modifier.size(side * 4 + 8.dp).clearAndSetSemantics { }) {
        val pad = 4.dp.toPx()
        with(sample) {
            well(pad, pad, 4, 4, pad, 12.dp.toPx())
            when (game) {
                ActiveGame.BLOCK -> {
                    with(floor) {
                        lines(pad, pad, 4, px, 4)
                        for (i in 0..15) if (BLOCKS[i] < 0) slot(pad, pad, i % 4, i / 4, px)
                    }
                    for (i in 0..15) if (BLOCKS[i] >= 0) block(pad, pad, i % 4, i / 4, BLOCKS[i])
                }
                ActiveGame.CRYSTAL -> for (i in 0..15) gem(pad, pad, i % 4, i / 4, GEMS[i])
                ActiveGame.WORDS -> {
                    for (i in 0..15) ground(pad, pad, i % 4, i / 4)
                    val y = pad + (FOUND + .5f) * px
                    drawLine(p.blocks[3], Offset(pad + .5f * px, y), Offset(pad + 3.5f * px, y), px * .8f, StrokeCap.Round, alpha = .34f)
                    with(word.letters) {
                        for (i in 0..15) letter(LETTERS[i], pad + (i % 4 + .5f) * px, pad + (i / 4 + .5f) * px, word.tiles.ink)
                    }
                }
            }
        }
    }
}
