package dev.dyna.kinling.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp
import dev.dyna.kinling.R

/**
 * Everything but the titles of a book, and every word and number around the puzzles. Both files are Nunito with less air
 * above and below a line, .87 and .30 em, so that a row of a board is no taller than its own line height says.
 */
internal val rounded = FontFamily(Font(R.font.nunito_550), Font(R.font.nunito_800, FontWeight.Bold))
private val serif = FontFamily(Font(R.font.fraunces, FontWeight.Bold))

/** Rooms with candy outlines have round titles, the others are set like a book. */
internal fun lettering(p: Palette): Typography {
    val titles = if (p.roomStyle == RoomStyle.Candy) rounded else serif
    fun type(size: Int, height: Int, family: FontFamily = rounded, bold: Boolean = true) =
        TextStyle(
            fontFamily = family,
            fontSize = size.sp,
            lineHeight = height.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        )
    return Typography(
        displayLarge = type(46, 54, titles),
        headlineLarge = type(32, 39, titles),
        headlineMedium = type(26, 33, titles),
        titleLarge = type(21, 27, titles),
        titleMedium = type(17, 23),
        bodyLarge = type(16, 22, bold = false),
        bodyMedium = type(14, 20, bold = false),
        labelLarge = type(16, 21),
        labelMedium = type(14, 19),
        labelSmall = type(12, 16),
    )
}
