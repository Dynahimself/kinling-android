package dev.dyna.kinling

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import dev.dyna.kinling.ui.theme.*
import org.junit.Assert.*
import org.junit.Test

class PaletteTest {
    private fun reads(what: String, text: Color, ground: Color) =
        assertTrue("$what $text on $ground = ${contrast(text, ground)}", contrast(text, ground) >= 4.5f)

    @Test
    fun allTextPairsPassAA() {
        for (theme in Theme.entries) with(theme.palette()) {
            for (ground in listOf(paper, card)) for (text in listOf(ink, quiet, primary, danger)) reads("$theme", text, ground)
            for (ground in tints) {
                reads("$theme", ink, ground)
                for (text in listOf(primary, danger, quiet, Snow)) reads("$theme", legible(text, ground), ground)
            }
            reads("$theme button", onPrimary, primary)
            reads("$theme waiting button", legible(ink, chosen), chosen)
            assertTrue("$theme picks with one of its own tints", chosen in tints)
        }
    }

    /** The level of a need lies where its bar ends, half on the tint and half on the card. */
    @Test
    fun aLowNeedReadsOnBothSidesOfItsBar() {
        for (theme in Theme.entries) with(theme.palette()) {
            for (shade in tints) legible(danger, shade).let {
                reads("$theme low need on its bar", it, shade)
                reads("$theme low need beside its bar", it, card)
            }
        }
    }

    /** A coat's own colour behind its name, and any of the bright paints a picture may lend to a label. */
    @Test
    fun wordsReadOnEveryColourThatIsNotTheThemesOwn() {
        for (theme in Theme.entries) with(theme.palette()) {
            for (coat in Pigment.coat) wash(Color(coat)).let { reads("$theme coat", legible(ink, it), it) }
            for (paint in with(paints) { listOf(sage, peach, sky, lavender, butter, rose, card) }) {
                for (text in listOf(ink, primary, danger, quiet)) reads("$theme paint", legible(text, paint), paint)
            }
        }
    }

    @Test
    fun thirteenThemesOnThreeShelves() {
        assertEquals(listOf(3, 4, 6), ThemeShelf.entries.map { shelf -> Theme.entries.count { it.shelf == shelf } })
        // Stored on every phone out there. Renaming one would undress it.
        assertEquals(listOf("STORYBOOK", "STICKERBOOK", "COTTAGE"), Theme.entries.take(3).map { it.name })
        for (theme in Theme.entries) {
            assertEquals(theme, theme.palette().theme)
            assertEquals("$theme", theme.shelf == ThemeShelf.DARK, theme.palette().isDark)
        }
        assertEquals("no two themes look the same", 13, Theme.entries.map { with(it.palette()) { Triple(paper, primary, butter) } }.toSet().size)
        assertEquals(13, Theme.entries.map { it.title }.toSet().size)
    }

    /** Not one pastel slab: whatever covers a stretch of the page at night stays a night colour. */
    @Test
    fun nothingGlaresInTheDark() {
        for (theme in Theme.entries) with(theme.palette()) {
            if (!isDark) return@with
            for (ground in tints + listOf(paper, card)) assertTrue("$theme $ground glares: ${ground.luminance()}", ground.luminance() < .14f)
            for (coat in Pigment.coat) assertTrue("$theme coat", wash(Color(coat)).luminance() < .2f)
            // Still colours of their own, and still off the page they lie on.
            assertEquals("$theme", 6, tints.toSet().size)
            for (tint in tints) assertTrue("$theme $tint sinks into the card: ${contrast(tint, card)}", contrast(tint, card) >= 1.08f)
            assertTrue("$theme border ${contrast(edge, card)}", contrast(edge, card) >= 1.3f)
            assertTrue("$theme deep", deep.luminance() <= paper.luminance())
            // The page behind a sheet goes dark, not grey.
            assertTrue("$theme scrim", scrim.compositeOver(paper).luminance() <= paper.luminance())
        }
    }

    /** White on yellow is the classic mistake. A bright button takes a dark word, a deep one a light word. */
    @Test
    fun aButtonsWordTurnsWithItsGround() {
        for (theme in Theme.entries) with(theme.palette()) {
            assertEquals("$theme", primary.luminance() < .18f, onPrimary.luminance() > primary.luminance())
            assertEquals("a word that reads is left alone", ink, legible(ink, card))
        }
        with(Theme.HIGH_CONTRAST.palette()) { assertTrue(onPrimary.luminance() < .05f) }
        // A warning stays a warning: it moves towards the ink, it does not become it.
        for (theme in Theme.entries) with(theme.palette()) {
            for (ground in tints) legible(danger, ground).let {
                if (contrast(danger, ground) >= 3.2f) assertTrue("$theme danger lost its red", it.red > it.green)
            }
        }
    }
}
