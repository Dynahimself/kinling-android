package dev.dyna.kinling.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How the themes are sorted where one is picked. */
enum class ThemeShelf(val title: String, val line: String) {
    ORIGINALS("Kinling Originals", "Straight from the picture book"),
    BRIGHT("Cozy & Bright", "Soft paper for sunny rooms"),
    DARK("Dark Mode", "Lamplight, for late evenings"),
}

/** What the whole house wears: every room, the puzzles and the widget. Names are persisted. */
enum class Theme(val title: String, val shelf: ThemeShelf) {
    STORYBOOK("Storybook", ThemeShelf.ORIGINALS),
    STICKERBOOK("Stickerbook", ThemeShelf.ORIGINALS),
    COTTAGE("Cottage", ThemeShelf.ORIGINALS),
    SAKURA_CREAM("Sakura Cream", ThemeShelf.BRIGHT),
    CATPPUCCIN_LATTE("Latte", ThemeShelf.BRIGHT),
    MATCHA_GARDEN("Matcha Garden", ThemeShelf.BRIGHT),
    OCEAN_BREEZE("Ocean Breeze", ThemeShelf.BRIGHT),
    CATPPUCCIN_MOCHA("Mocha", ThemeShelf.DARK),
    AMOLED_BLACK("AMOLED", ThemeShelf.DARK),
    NORD_SLATE("Nord", ThemeShelf.DARK),
    HIGH_CONTRAST("Contrast", ThemeShelf.DARK),
    SUNSET_ARCADE("Sunset Arcade", ThemeShelf.DARK),
    STARLIGHT_BERRY("Starlight Berry", ThemeShelf.DARK),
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

/** What is printed on the wallpaper. */
enum class Motif {
    Shine,
    Heart,
    Leaf,
    Petal,
    Wave,
    Star,
}

/**
 * What pictures are painted with. By day these are the page's own tints. At night the tints go deep to carry light
 * words, but a moon still has to be yellow and a glass of milk white.
 */
@Immutable
data class Paints(
    val sage: Color,
    val peach: Color,
    val sky: Color,
    val lavender: Color,
    val butter: Color,
    val rose: Color,
    /** Paper, milk and foam inside a picture. */
    val card: Color,
    /** Pupils, smiles and lines drawn over a colour. */
    val pen: Color,
    /** Around a picture that stands straight on a dark page: halfway between the night and the paint, so it shows on both. */
    val rim: Color,
    /** The light in the middle of a room, and what is left of it in the corners. */
    val lamp: Color = Snow,
    val dusk: Color = Snow,
)

/**
 * [paper] is the page and [card] whatever lies on it. The six tints are grounds for words in [ink], in every theme.
 * [deep] is the darkest tone of all: the ink by day, the floor of the night in the dark themes.
 */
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
    val motif: Motif,
    val deep: Color = ink,
    val paints: Paints = Paints(sage, peach, sky, lavender, butter, rose, card, ink, ink),
    /** Under whatever is picked, and under the smaller buttons: the tint that goes with [primary]. */
    val chosen: Color = sage,
) {
    val isDark = paper.luminance() < .5f

    val tints
        get() = listOf(sage, peach, sky, lavender, butter, rose)

    /** Laid over the page behind a sheet. */
    val scrim = deep.copy(alpha = if (isDark) .72f else .41f)

    /** What a sheet of paper throws on the page. By lamplight a shadow is darker than the page, never paler. */
    fun cast(alpha: Float) = if (isDark) deep else edge.copy(alpha)

    /** A colour from outside the theme, such as a coat's, thinned until it can be the ground of a button. */
    fun wash(color: Color): Color {
        if (isDark) return lerp(card, color, .3f)
        for (step in 0..9) lerp(color, card, step / 10f).let { if (contrast(ink, it) >= READS) return it }
        return card
    }

    /**
     * [color] as words on [ground]. A hue that reads stays as it is. One that nearly does moves towards the ink until it
     * reads, so a warning keeps its red. A light ink on a bright fill, or a dark one on a deep fill, turns over altogether.
     */
    fun legible(color: Color, ground: Color): Color {
        if (contrast(color, ground) >= READS) return color
        val end = if (contrast(ink, ground) >= READS) ink else listOf(Snow, deep, ink).maxBy { contrast(it, ground) }
        val below = ground.luminance()
        if (color.luminance() > below != end.luminance() > below) return end
        for (step in 1..9) lerp(color, end, step / 10f).let { if (contrast(it, ground) >= READS) return it }
        return end
    }

    /** Words on a button. */
    val onPrimary = legible(ink, primary)
}

/** What WCAG asks of small text. */
private const val READS = 4.5f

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
        paper = Color(0xFFFFF5E3),
        card = Color(0xFFFFFDF6),
        ink = Color(0xFF492D29),
        quiet = Color(0xFF75574B),
        primary = Color(0xFF39654E),
        edge = Color(0xFFE9CFAB),
        sage = Color(0xFFD1E7C5),
        peach = Color(0xFFFFD2AE),
        sky = Color(0xFFC9E5EC),
        lavender = Color(0xFFE3D9F5),
        butter = Color(0xFFFFE7A4),
        rose = Color(0xFFFFCDCB),
        danger = Color(0xFF912D39),
        borderWidth = 1.25.dp,
        cornerRadius = 26.dp,
        shadowStyle = ShadowStyle.Paper,
        roomStyle = RoomStyle.Linen,
        motif = Motif.Shine,
    )

val Stickerbook =
    Palette(
        Theme.STICKERBOOK,
        paper = Color(0xFFFFF1F7),
        card = Color(0xFFFFFFFF),
        ink = Color(0xFF422D4C),
        quiet = Color(0xFF70516B),
        primary = Color(0xFF873F75),
        edge = Color(0xFF653F68),
        sage = Color(0xFF9FF1D8),
        peach = Color(0xFFFFC09F),
        sky = Color(0xFFB0DEFF),
        lavender = Color(0xFFDBCCFF),
        butter = Color(0xFFFFEF85),
        rose = Color(0xFFFFB7D7),
        danger = Color(0xFF95234F),
        borderWidth = 2.5.dp,
        cornerRadius = 34.dp,
        shadowStyle = ShadowStyle.DieCut,
        roomStyle = RoomStyle.Candy,
        motif = Motif.Heart,
    )

val Cottage =
    Palette(
        Theme.COTTAGE,
        paper = Color(0xFFF6F0D2),
        card = Color(0xFFFFFAE8),
        ink = Color(0xFF35381F),
        quiet = Color(0xFF655839),
        primary = Color(0xFF495E2D),
        edge = Color(0xFFC79F62),
        sage = Color(0xFFCBD999),
        peach = Color(0xFFF6C58F),
        sky = Color(0xFFB7DAD3),
        lavender = Color(0xFFDAD1E8),
        butter = Color(0xFFF8DE89),
        rose = Color(0xFFEFC4B4),
        danger = Color(0xFF8A351F),
        borderWidth = 1.dp,
        cornerRadius = 17.dp,
        shadowStyle = ShadowStyle.Wash,
        roomStyle = RoomStyle.Botanical,
        motif = Motif.Leaf,
    )

/** Blush paper and cherry blossom. */
val Sakura =
    Palette(
        Theme.SAKURA_CREAM,
        paper = Color(0xFFFDEFEB),
        card = Color(0xFFFFFBF9),
        ink = Color(0xFF4A1D31),
        quiet = Color(0xFF77445A),
        primary = Color(0xFFC82F61),
        edge = Color(0xFFEBC0CB),
        sage = Color(0xFFD9EACB),
        peach = Color(0xFFFFD0B8),
        sky = Color(0xFFCDE5F1),
        lavender = Color(0xFFE8D6F3),
        butter = Color(0xFFFFE7AB),
        rose = Color(0xFFFFC4D3),
        danger = Color(0xFFBB232D),
        borderWidth = 1.25.dp,
        cornerRadius = 28.dp,
        shadowStyle = ShadowStyle.Paper,
        roomStyle = RoomStyle.Linen,
        motif = Motif.Petal,
        chosen = Color(0xFFFFC4D3),
    )

/** Milk foam, and the lavender of a clear morning. */
val Latte =
    Palette(
        Theme.CATPPUCCIN_LATTE,
        paper = Color(0xFFEFF1F5),
        card = Color(0xFFFAFBFD),
        ink = Color(0xFF4C4F69),
        quiet = Color(0xFF5C5F77),
        primary = Color(0xFF8839EF),
        edge = Color(0xFFC3C8D5),
        sage = Color(0xFFCDEBC6),
        peach = Color(0xFFFFDCC6),
        sky = Color(0xFFCBE7F8),
        lavender = Color(0xFFE0D3FC),
        butter = Color(0xFFFBE7B8),
        rose = Color(0xFFFAD5EA),
        danger = Color(0xFFC70E36),
        borderWidth = 1.25.dp,
        cornerRadius = 24.dp,
        shadowStyle = ShadowStyle.Paper,
        roomStyle = RoomStyle.Linen,
        motif = Motif.Shine,
        chosen = Color(0xFFE0D3FC),
    )

/** Oat cream and tea leaves. */
val Matcha =
    Palette(
        Theme.MATCHA_GARDEN,
        paper = Color(0xFFF3F1E1),
        card = Color(0xFFFCFBF2),
        ink = Color(0xFF1E3424),
        quiet = Color(0xFF44604A),
        primary = Color(0xFF3A7733),
        edge = Color(0xFFBFCB9F),
        sage = Color(0xFFCADFA5),
        peach = Color(0xFFF6D0A9),
        sky = Color(0xFFC2E0D9),
        lavender = Color(0xFFDCD5EA),
        butter = Color(0xFFF5E29C),
        rose = Color(0xFFF2CAC0),
        danger = Color(0xFFB23425),
        borderWidth = 1.dp,
        cornerRadius = 17.dp,
        shadowStyle = ShadowStyle.Wash,
        roomStyle = RoomStyle.Botanical,
        motif = Motif.Leaf,
    )

/** Sunlit linen and sea glass. */
val Ocean =
    Palette(
        Theme.OCEAN_BREEZE,
        paper = Color(0xFFEFF7F4),
        card = Color(0xFFFCFFFD),
        ink = Color(0xFF0F333E),
        quiet = Color(0xFF3A606B),
        primary = Color(0xFF0C7391),
        edge = Color(0xFFAED2CE),
        sage = Color(0xFFBFE8CE),
        peach = Color(0xFFFFD6BC),
        sky = Color(0xFFB3E2F0),
        lavender = Color(0xFFD4D8F9),
        butter = Color(0xFFFBE8A9),
        rose = Color(0xFFFBCAD4),
        danger = Color(0xFFBF2B43),
        borderWidth = 1.25.dp,
        cornerRadius = 28.dp,
        shadowStyle = ShadowStyle.Paper,
        roomStyle = RoomStyle.Linen,
        motif = Motif.Wave,
        chosen = Color(0xFFB3E2F0),
    )

/** Pastels by lamplight, on a deep blue night. */
val Mocha =
    Palette(
        Theme.CATPPUCCIN_MOCHA,
        paper = Color(0xFF1E1E2E),
        card = Color(0xFF181825),
        ink = Color(0xFFCDD6F4),
        quiet = Color(0xFFA6ADC8),
        primary = Color(0xFFCBA6F7),
        edge = Color(0xFF45475A),
        sage = Color(0xFF3A553A),
        peach = Color(0xFF684935),
        sky = Color(0xFF27545F),
        lavender = Color(0xFF4A4B70),
        butter = Color(0xFF624A2B),
        rose = Color(0xFF65455C),
        danger = Color(0xFFF38BA8),
        borderWidth = 1.25.dp,
        cornerRadius = 26.dp,
        shadowStyle = ShadowStyle.Paper,
        roomStyle = RoomStyle.Linen,
        motif = Motif.Star,
        chosen = Color(0xFF4A4B70),
        deep = Color(0xFF11111B),
        paints =
            Paints(
                sage = Color(0xFFA6E3A1),
                peach = Color(0xFFFAB387),
                sky = Color(0xFF89DCEB),
                lavender = Color(0xFFB9B4FB),
                butter = Color(0xFFF9E2AF),
                rose = Color(0xFFF2B8D9),
                card = Color(0xFFE4E8FA),
                pen = Color(0xFF2B2338),
                rim = Color(0xFF6A6787),
                lamp = Color(0xFFF4D2A8),
                dusk = Color(0xFF3B3A66),
            ),
    )

/** True black, and only the lights left on. */
val Amoled =
    Palette(
        Theme.AMOLED_BLACK,
        paper = Color(0xFF000000),
        card = Color(0xFF08080D),
        ink = Color(0xFFF1F1FA),
        quiet = Color(0xFFABABC0),
        primary = Color(0xFFBE7BFF),
        edge = Color(0xFF34344A),
        sage = Color(0xFF1C4624),
        peach = Color(0xFF5C3218),
        sky = Color(0xFF1C3F63),
        lavender = Color(0xFF3E3666),
        butter = Color(0xFF52380C),
        rose = Color(0xFF5B2E49),
        danger = Color(0xFFFF5C7A),
        borderWidth = 1.dp,
        cornerRadius = 26.dp,
        shadowStyle = ShadowStyle.Paper,
        roomStyle = RoomStyle.Linen,
        motif = Motif.Star,
        chosen = Color(0xFF3E3666),
        deep = Color(0xFF000000),
        paints =
            Paints(
                sage = Color(0xFF7FE39A),
                peach = Color(0xFFFFA56B),
                sky = Color(0xFF74BCFF),
                lavender = Color(0xFFB99CFF),
                butter = Color(0xFFFFD665),
                rose = Color(0xFFFF8FCF),
                card = Color(0xFFF1F1FA),
                pen = Color(0xFF1C1826),
                rim = Color(0xFF66647E),
                lamp = Color(0xFFEBC79C),
                dusk = Color(0xFF252338),
            ),
    )

/** A cabin in the snow, with the stove going. */
val Nord =
    Palette(
        Theme.NORD_SLATE,
        paper = Color(0xFF2E3440),
        card = Color(0xFF272C37),
        ink = Color(0xFFECEFF4),
        quiet = Color(0xFFC2CAD8),
        primary = Color(0xFF88C0D0),
        edge = Color(0xFF4C566A),
        sage = Color(0xFF4E5D45),
        peach = Color(0xFF6D5148),
        sky = Color(0xFF3C5D69),
        lavender = Color(0xFF5F5470),
        butter = Color(0xFF6B563D),
        rose = Color(0xFF6D5055),
        danger = Color(0xFFEE959D),
        borderWidth = 1.dp,
        cornerRadius = 17.dp,
        shadowStyle = ShadowStyle.Wash,
        roomStyle = RoomStyle.Botanical,
        motif = Motif.Shine,
        chosen = Color(0xFF3C5D69),
        deep = Color(0xFF1F242D),
        paints =
            Paints(
                sage = Color(0xFFA9C795),
                peach = Color(0xFFDDA184),
                sky = Color(0xFF93C9D8),
                lavender = Color(0xFFBCA2C6),
                butter = Color(0xFFEDD196),
                rose = Color(0xFFDBA0A8),
                card = Color(0xFFE8ECF2),
                pen = Color(0xFF2A2C38),
                rim = Color(0xFF7C879D),
                lamp = Color(0xFFF2D7B4),
                dusk = Color(0xFF46516B),
            ),
    )

/** Black, white and the brightest yellow there is. */
val Stark =
    Palette(
        Theme.HIGH_CONTRAST,
        paper = Color(0xFF000000),
        card = Color(0xFF0C0C0C),
        ink = Color(0xFFFFFFFF),
        quiet = Color(0xFFE2E2E2),
        primary = Color(0xFFFFE600),
        edge = Color(0xFF6E6E6E),
        sage = Color(0xFF1F5421),
        peach = Color(0xFF6A3A10),
        sky = Color(0xFF1F4875),
        lavender = Color(0xFF503C72),
        butter = Color(0xFF5A4500),
        rose = Color(0xFF68345A),
        danger = Color(0xFFFF7B7B),
        borderWidth = 2.dp,
        cornerRadius = 22.dp,
        shadowStyle = ShadowStyle.Paper,
        roomStyle = RoomStyle.Candy,
        motif = Motif.Star,
        chosen = Color(0xFF5A4500),
        deep = Color(0xFF000000),
        paints =
            Paints(
                sage = Color(0xFF6CFF7A),
                peach = Color(0xFFFFA748),
                sky = Color(0xFF69E4FF),
                lavender = Color(0xFFC7A6FF),
                butter = Color(0xFFFFEE58),
                rose = Color(0xFFFF92DA),
                card = Color(0xFFFFFFFF),
                pen = Color(0xFF0C0C0C),
                rim = Color(0xFF8A8A8A),
                lamp = Color(0xFFFFE9BC),
                dusk = Color(0xFF34343C),
            ),
    )

/** The last light over the boardwalk. */
val Sunset =
    Palette(
        Theme.SUNSET_ARCADE,
        paper = Color(0xFF2A1530),
        card = Color(0xFF221028),
        ink = Color(0xFFFFF0E6),
        quiet = Color(0xFFDCBCC8),
        primary = Color(0xFFFF8A66),
        edge = Color(0xFF5B3766),
        sage = Color(0xFF3C572F),
        peach = Color(0xFF70452B),
        sky = Color(0xFF1C5760),
        lavender = Color(0xFF53487A),
        butter = Color(0xFF694A22),
        rose = Color(0xFF72405B),
        danger = Color(0xFFFF7C93),
        borderWidth = 1.5.dp,
        cornerRadius = 30.dp,
        shadowStyle = ShadowStyle.Paper,
        roomStyle = RoomStyle.Candy,
        motif = Motif.Heart,
        chosen = Color(0xFF70452B),
        deep = Color(0xFF190A1F),
        paints =
            Paints(
                sage = Color(0xFFA6E37F),
                peach = Color(0xFFFFA974),
                sky = Color(0xFF72D9E6),
                lavender = Color(0xFFBCA6FF),
                butter = Color(0xFFFFD062),
                rose = Color(0xFFFF90C2),
                card = Color(0xFFFFF0E6),
                pen = Color(0xFF2C1232),
                rim = Color(0xFF81608B),
                lamp = Color(0xFFFFD0A0),
                dusk = Color(0xFF5A2F66),
            ),
    )

/** A berry-dark night with every star out. */
val Starlight =
    Palette(
        Theme.STARLIGHT_BERRY,
        paper = Color(0xFF1D1545),
        card = Color(0xFF181039),
        ink = Color(0xFFF6F0FF),
        quiet = Color(0xFFC0B6E4),
        primary = Color(0xFFFF9AC6),
        edge = Color(0xFF463A85),
        sage = Color(0xFF255739),
        peach = Color(0xFF70432F),
        sky = Color(0xFF285079),
        lavender = Color(0xFF4F4680),
        butter = Color(0xFF66491F),
        rose = Color(0xFF723D59),
        danger = Color(0xFFFF8AA5),
        borderWidth = 1.5.dp,
        cornerRadius = 30.dp,
        shadowStyle = ShadowStyle.Paper,
        roomStyle = RoomStyle.Candy,
        motif = Motif.Star,
        chosen = Color(0xFF723D59),
        deep = Color(0xFF100A2B),
        paints =
            Paints(
                sage = Color(0xFF8FEBB4),
                peach = Color(0xFFFFB991),
                sky = Color(0xFF85C4FF),
                lavender = Color(0xFFB7A3FF),
                butter = Color(0xFFFFDF86),
                rose = Color(0xFFFFA0CC),
                card = Color(0xFFF6F0FF),
                pen = Color(0xFF1D1340),
                rim = Color(0xFF75699F),
                lamp = Color(0xFFFFD2B8),
                dusk = Color(0xFF3A2F7C),
            ),
    )

fun Theme.palette() =
    when (this) {
        Theme.STORYBOOK -> Storybook
        Theme.STICKERBOOK -> Stickerbook
        Theme.COTTAGE -> Cottage
        Theme.SAKURA_CREAM -> Sakura
        Theme.CATPPUCCIN_LATTE -> Latte
        Theme.MATCHA_GARDEN -> Matcha
        Theme.OCEAN_BREEZE -> Ocean
        Theme.CATPPUCCIN_MOCHA -> Mocha
        Theme.AMOLED_BLACK -> Amoled
        Theme.NORD_SLATE -> Nord
        Theme.HIGH_CONTRAST -> Stark
        Theme.SUNSET_ARCADE -> Sunset
        Theme.STARLIGHT_BERRY -> Starlight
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
