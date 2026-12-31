package dev.dyna.kinling.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Theme {
    STORYBOOK,
    STICKERBOOK,
    COTTAGE,
}

enum class ShadowStyle {
    Paper,
    DieCut,
    Wash,
}

enum class RoomStyle {
    Linen,
    Candy,
    Botanical,
}

@Immutable
data class Palette(
    val theme: Theme,
    val paper: Color,
    val card: Color,
    val ink: Color,
    val quiet: Color,
    val primary: Color,
    val edge: Color,
    val sage: Color,
    val peach: Color,
    val sky: Color,
    val lavender: Color,
    val butter: Color,
    val rose: Color,
    val danger: Color,
    val borderWidth: Dp,
    val cornerRadius: Dp,
    val shadowStyle: ShadowStyle,
    val roomStyle: RoomStyle,
) {
    val tints
        get() = listOf(sage, peach, sky, lavender, butter, rose)

    fun legible(ink: Color, ground: Color): Color =
        when {
            contrast(ink, ground) >= 4.5f -> ink
            contrast(this.ink, ground) >= 4.5f -> this.ink
            else -> Snow
        }
}

fun contrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
}

val Snow = Color(0xFFFFFFFF)
val Clear = Color.Transparent
val Storybook =
    Palette(
        Theme.STORYBOOK,
        Color(0xFFFFF5E3),
        Color(0xFFFFFDF6),
        Color(0xFF492D29),
        Color(0xFF75574B),
        Color(0xFF39654E),
        Color(0xFFE9CFAB),
        Color(0xFFD1E7C5),
        Color(0xFFFFD2AE),
        Color(0xFFC9E5EC),
        Color(0xFFE3D9F5),
        Color(0xFFFFE7A4),
        Color(0xFFFFCDCB),
        Color(0xFF912D39),
        1.25.dp,
        26.dp,
        ShadowStyle.Paper,
        RoomStyle.Linen,
    )
val Stickerbook =
    Palette(
        Theme.STICKERBOOK,
        Color(0xFFFFF1F7),
        Color(0xFFFFFFFF),
        Color(0xFF422D4C),
        Color(0xFF70516B),
        Color(0xFF873F75),
        Color(0xFF653F68),
        Color(0xFF9FF1D8),
        Color(0xFFFFC09F),
        Color(0xFFB0DEFF),
        Color(0xFFDBCCFF),
        Color(0xFFFFEF85),
        Color(0xFFFFB7D7),
        Color(0xFF95234F),
        2.5.dp,
        34.dp,
        ShadowStyle.DieCut,
        RoomStyle.Candy,
    )
val Cottage =
    Palette(
        Theme.COTTAGE,
        Color(0xFFF6F0D2),
        Color(0xFFFFFAE8),
        Color(0xFF35381F),
        Color(0xFF655839),
        Color(0xFF495E2D),
        Color(0xFFC79F62),
        Color(0xFFCBD999),
        Color(0xFFF6C58F),
        Color(0xFFB7DAD3),
        Color(0xFFDAD1E8),
        Color(0xFFF8DE89),
        Color(0xFFEFC4B4),
        Color(0xFF8A351F),
        1.dp,
        17.dp,
        ShadowStyle.Wash,
        RoomStyle.Botanical,
    )

fun Theme.palette() =
    when (this) {
        Theme.STORYBOOK -> Storybook
        Theme.STICKERBOOK -> Stickerbook
        Theme.COTTAGE -> Cottage
    }

// Pigments shared by the Android Canvas and offscreen renderer.
object Pigment {
    val icing = 0xFFFFFEF9.toInt()
    val milk = 0xFFFFF0D5.toInt()
    val caramel = 0xFFCC8856.toInt()
    val crust = 0xFF8F5137.toInt()
    val toast = 0xFFEEAF6F.toInt()
    val apricot = 0xFFF78D47.toInt()
    val rust = 0xFFBC4D34.toInt()
    val vermilion = 0xFFE66838.toInt()
    val plum = 0xFF5D4051.toInt()
    val graphite = 0xFF493B46.toInt()
    val eyeliner = 0xFF38232D.toInt()
    val umber = 0xFF63382E.toInt()
    val berry = 0xFFC45266.toInt()
    val pink = 0xFFFA91A0.toInt()
    val coral = 0xFFEC8070.toInt()
    val marigold = 0xFFF5AC36.toInt()
    val lemon = 0xFFFFE67D.toInt()
    val moss = 0xFF59804C.toInt()
    val grass = 0xFF95BE68.toInt()
    val lime = 0xFFCAE681.toInt()
    val lake = 0xFF5094A6.toInt()
    val dew = 0xFF91D3E2.toInt()
    val slate = 0xFF516480.toInt()
    val denim = 0xFF83A6C6.toInt()
    val dusk = 0xFFAF85B4.toInt()
    val twilight = 0xFF4E4C84.toInt()
    val night = 0xFF383761.toInt()
    val lilac = 0xFFCDB9F0.toInt()
    val coat =
        intArrayOf(
            milk,
            0xFFFFE7B9.toInt(),
            0xFFD28454.toInt(),
            0xFFF59BB5.toInt(),
            0xFF98C6ED.toInt(),
            0xFFACCE83.toInt(),
        )
    val trim = intArrayOf(umber, caramel, crust, 0xFF98455E.toInt(), slate, moss)
}
