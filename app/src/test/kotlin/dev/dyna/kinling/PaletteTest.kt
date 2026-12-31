package dev.dyna.kinling

import dev.dyna.kinling.ui.theme.*
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    @Test
    fun allTextPairsPassAA() {
        for (theme in Theme.entries) with(theme.palette()) {
            fun checkPair(
                text: androidx.compose.ui.graphics.Color,
                bg: androidx.compose.ui.graphics.Color,
            ) {
                assertTrue("$theme $text on $bg = ${contrast(text,bg)}", contrast(text, bg) >= 4.5f)
            }
            for (bg in listOf(paper, card)) {
                for (fg in listOf(ink, quiet, primary, danger)) checkPair(fg, bg)
            }
            for (bg in tints) {
                checkPair(ink, bg)
                for (fg in listOf(primary, danger, quiet, Snow)) checkPair(legible(fg, bg), bg)
            }
            checkPair(Snow, primary)
        }
    }
}
