package dev.dyna.kinling.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.Badge
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P

val type
    @Composable get() = MaterialTheme.typography

fun Enum<*>.label() = name.lowercase().replace('_', ' ').replaceFirstChar { it.titlecase() }

/** Without [inset] the content reaches the edges of the window and minds the system bars itself. */
@Composable
fun Page(framed: Boolean = true, inset: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val p = palette
    val paper = remember(p) { Sketch(p) }
    // At night the grain is a little dust in the light, and the flowers in the corners step back into the dark.
    val grain = fade(p.ink.toArgb(), if (p.isDark) 11 else 14)
    val ground = p.paper.toArgb()
    fun faint(color: Int) = if (p.isDark) tint(color, ground, .52f) else color
    Box(Modifier.fillMaxSize().background(p.paper)) {
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            with(paper) {
                c = drawContext.canvas.nativeCanvas
                val units = minOf(size.width / 390f, 1.25f * density)
                val h = size.height / units
                val half = size.width / units / 2
                at(0f, 0f, units) {
                    if (!candy) {
                        for (i in 1..1800) {
                            val x = (i * i * 13 + i * 37) % (half * 2)
                            val y = (i * i * 23 + i * 17) % h
                            dash(x, y, x + .68f, y + .1f, grain, .6f)
                        }
                    }
                    if (framed || size.width > size.height)
                        at(half, 0f) {
                            both {
                                at(half, -6f, .75f) {
                                    if (candy) {
                                        star(-28f, 44f, 1.29f, faint(rose), -14f, rim)
                                        heart(-58f, 64f, .86f, faint(sky), 15f, rim)
                                    } else {
                                        stroke("M5,18 Q-34,20 -66,70", faint(P.moss), 2.4f)
                                        for (i in 0..3) {
                                            leaf(
                                                -i * 15f,
                                                18f + i * 10,
                                                .82f,
                                                -70f + i * 14,
                                                faint(if (i % 2 == 0) P.grass else sage),
                                            )
                                            leaf(-i * 15f, 18f + i * 10, .77f, 164f - i * 11, faint(sage))
                                        }
                                        daisy(-26f, 37f, .94f, faint(P.icing))
                                        daisy(-59f, 68f, .48f, faint(rose))
                                    }
                                }
                                at(half, h, .8f, .8f) {
                                    for (i in 0..2) leaf(
                                        -7f * i,
                                        4f,
                                        1.6f - i * .17f,
                                        -11f - i * 29,
                                        faint(sage),
                                    )
                                    daisy(-35f, -14f, 1.05f, faint(peach))
                                }
                            }
                        }
                }
            }
        }
        Box(
            Modifier.fillMaxSize().then(if (inset) Modifier.safeDrawingPadding().imePadding() else Modifier),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

@Composable
fun Paper(
    modifier: Modifier = Modifier,
    color: Color = palette.card,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = palette
    val shape =
        when (p.shadowStyle) {
            ShadowStyle.Wash -> RoundedCornerShape(29.dp, 13.dp, 30.dp, 13.dp)
            else -> RoundedCornerShape(p.cornerRadius)
        }
    val shadow =
        when (p.shadowStyle) {
            ShadowStyle.DieCut -> Modifier.offset(3.dp, 5.dp).background(p.cast(1f), shape)
            ShadowStyle.Paper -> Modifier.offset(y = 5.dp).background(p.cast(.56f), shape)
            ShadowStyle.Wash -> Modifier.rotate(-1.7f).background(p.cast(.45f), shape)
        }
    Box(
        modifier.padding(
            bottom = 5.dp,
            end = if (p.shadowStyle == ShadowStyle.DieCut) 3.dp else 0.dp,
        )
    ) {
        Box(Modifier.matchParentSize().then(shadow))
        Column(
            Modifier.fillMaxWidth()
                .clip(shape)
                .background(color)
                .border(p.borderWidth, p.edge, shape),
            content = content,
        )
    }
}

@Composable
fun Pill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ground: Color = palette.card,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val p = palette
    val color = if (selected) p.primary else ground
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier
            .defaultMinSize(minHeight = 46.dp)
            .clip(shape)
            .background(color)
            .border(
                if (selected) 2.dp else p.borderWidth,
                if (selected) p.primary else p.edge,
                shape,
            )
            .semantics { this.selected = selected }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 8.dp else 13.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = p.legible(p.ink, color),
            style = type.labelMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun Continue(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val p = palette
    val shape = RoundedCornerShape(if (p.roomStyle == RoomStyle.Botanical) 15.dp else 26.dp)
    val bg = if (enabled) p.primary else p.chosen
    Box(
        Modifier.fillMaxWidth()
            .heightIn(min = 53.dp)
            .clip(shape)
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = type.titleMedium,
            color = p.legible(p.ink, bg),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun Field(
    label: String,
    value: String,
    hint: String,
    enabled: Boolean = true,
    keyboard: KeyboardType = KeyboardType.Text,
    multiline: Boolean = false,
    change: (String) -> Unit,
) {
    val p = palette
    val protected = keyboard == KeyboardType.Password
    var reveal by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = type.labelLarge)
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 51.dp)
                .clip(shape)
                .background(p.paper)
                .border(p.borderWidth, p.edge, shape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value,
                change,
                Modifier.weight(1f)
                    .semantics { contentDescription = label }
                    .padding(vertical = 12.dp),
                enabled = enabled,
                singleLine = !multiline,
                maxLines = if (multiline) 6 else 1,
                keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                visualTransformation =
                    if (protected && !reveal) PasswordVisualTransformation()
                    else VisualTransformation.None,
                cursorBrush = SolidColor(p.primary),
                textStyle = type.bodyLarge.copy(color = p.ink),
                decorationBox = { input ->
                    Box {
                        if (value.isEmpty()) Text(hint, style = type.bodyLarge, color = p.quiet)
                        input()
                    }
                },
            )
            if (protected)
                Text(
                    if (reveal) "Hide" else "Show",
                    style = type.labelMedium,
                    color = p.primary,
                    modifier =
                        Modifier.clickable(role = Role.Button) { reveal = !reveal }
                            .padding(top = 14.dp, bottom = 14.dp, start = 8.dp),
                )
        }
    }
}

@Composable
fun BadgeArt(badge: Badge, modifier: Modifier = Modifier, tint: Color? = null) {
    val p = palette
    val brush = remember(p) { Sketch(p) }
    Canvas(modifier.semantics { contentDescription = badge.label() }) {
        with(brush) {
            c = drawContext.canvas.nativeCanvas
            at(size.width / 2, size.height / 2, size.minDimension / 44f) {
                when (badge) {
                    Badge.star -> star(0f, 0f, 1f, tint?.toArgb() ?: P.lemon, -9f, rim)
                    Badge.heart -> heart(0f, 0f, 1.23f, tint?.toArgb() ?: P.coral, -8f, rim)
                    Badge.leaf -> leaf(-9f, 14f, .94f, 35f, P.grass, rim)
                    Badge.moon ->
                        shape("M4,-18 Q-3,6 18,5 C6,30 -25,13 -14,-8 Q-9,-18 4,-18Z", butter, rim)
                    Badge.sun -> daisy(0f, 0f, 1f)
                    Badge.cloud ->
                        shape(
                            "M-15,10 Q-26,2 -15,-6 Q-9,-20 5,-9 Q18,-11 17,0 Q26,13 -15,10Z",
                            card,
                            rim,
                        )
                }
            }
        }
    }
}

/** Things a kid makes, says and looks forward to. False if [tag] isn't one of them. */
internal fun Sketch.keepsake(tag: String?): Boolean {
    when (tag) {
        "keepsake_saved", "keepsake" -> {
            star(-7f, -12f, .62f, P.lemon, -14f, rim)
            heart(9f, -11f, .66f, P.coral, 12f, rim)
            box(-18f, -3f, 36f, 22f, 4f, P.toast, rim, 2.5f)
            box(-21f, -8f, 42f, 9f, 3f, rose, rim, 2.5f)
            box(-4f, -7f, 8f, 25f, 1f, P.berry)
            heart(0f, 8f, .5f, card)
        }
        "drawing", "crayon", "paint" -> {
            box(-21f, -17f, 32f, 35f, 3f, card, rim, 2.5f)
            oval(-12f, -9f, 4f, 4f, P.marigold)
            stroke("M-17,11 Q-5,5 7,11", P.grass, 4f)
            both { oval(6f, -4f, 3.6f, 3.6f, P.moss) }
            oval(0f, 2f, 9f, 6.5f, P.moss)
            stroke("M-4,2 Q0,6 4,2", card, 1.8f)
            at(16f, 3f, angle = 22f) {
                shape("M-4,-11 L0,-20 L4,-11Z", P.coral, rim, 2f)
                box(-4.5f, -11f, 9f, 28f, 2f, P.coral, rim, 2.3f)
                dash(-3f, -4f, 3f, -4f, card, 2f)
            }
        }
        "craft", "crane" -> {
            shape("M-24,-9 L-3,4 L-5,13Z", sky, rim, 2.2f)
            shape("M23,-7 L15,-15 L3,5 L8,13Z", sky, rim, 2.2f)
            shape("M-10,-21 L10,8 L-6,12Z", rose, rim, 2.4f)
            shape("M4,-21 L11,9 L-5,11Z", P.pink, rim, 2.4f)
            shape("M-9,7 H12 L1,20Z", butter, rim, 2.4f)
        }
        "treasure" -> {
            shape("M-20,-4 L-11,-15 H11 L20,-4 L0,19Z", P.dew, rim, 2.6f)
            shape("M-8,-4 L0,-15 L8,-4 L0,18Z", sky)
            stroke("M-19,-4 H19 M-8,-4 L0,18 L8,-4 L0,-14Z", rim, 1.6f)
            shine(16f, -15f, .58f, P.marigold)
            shine(-18f, 11f, .42f, P.marigold)
        }
        "story", "book" -> {
            shape("M0,-11 Q-11,-18 -22,-13 V12 Q-10,8 0,15Z", card, rim, 2.5f)
            shape("M0,-11 Q11,-18 22,-13 V12 Q10,8 0,15Z", butter, rim, 2.5f)
            stroke("M-17,-6 Q-11,-8 -5,-4 M-17,1 Q-11,-1 -5,3", P.caramel, 2.2f)
            star(11f, -1f, .5f, P.marigold, 8f)
        }
        "hands", "curtain" -> {
            both { oval(13f, -13f, 5.5f, 5.5f, P.toast, rim, 2.4f) }
            oval(0f, 1f, 18f, 17f, P.milk, rim, 2.6f)
            oval(7f, -3f, 3f, 4.4f, rim)
            oval(8f, -4.6f, 1.1f, 1.4f, card)
            oval(13f, 4f, 3f, 2f, P.pink)
            stroke("M-3,7 Q1,12 5,7", rim, 2.2f)
            at(-9f, 0f, angle = 14f) {
                box(-8f, -9f, 16f, 25f, 8f, P.toast, rim, 2.4f)
                stroke("M-3,-7 V-3 M3,-7 V-3", rim, 1.8f)
            }
            at(16f, 15f, angle = -24f) {
                box(-7f, -7f, 14f, 15f, 7f, P.toast, rim, 2.4f)
                stroke("M-2,-5 V-2 M3,-5 V-2", rim, 1.6f)
            }
        }
        "song", "music", "hum" -> {
            shape("M-9,-13 L15,-19 V-11 L-9,-5Z", P.dusk, rim, 2.2f)
            stroke("M-9,-10 V12 M15,-16 V6", rim, 3.2f)
            oval(-14f, 13f, 6.5f, 5.4f, P.berry, rim, 2.3f)
            oval(10f, 7f, 6.5f, 5.4f, P.berry, rim, 2.3f)
            shine(-19f, -10f, .44f, P.marigold)
        }
        "inside_joke" -> {
            oval(0f, 1f, 19f, 18f, P.lemon, rim, 2.6f)
            stroke("M-13,-3 L-8,-7 L-4,-2 M13,-3 L8,-7 L4,-2", rim, 2.5f)
            shape("M-9,3 H9 Q7,14 0,14 Q-7,14 -9,3Z", P.berry, rim, 2.2f)
            oval(0f, 11f, 4f, 2f, P.pink)
            both { oval(18f, 3f, 3f, 4.4f, P.dew, rim, 1.6f) }
        }
        "promise", "promise_made" -> {
            shape("M-2,1 L-14,14 L-13,21 L-7,18 L1,5Z", P.pink, rim, 2.2f)
            shape("M2,1 L14,14 L13,21 L7,18 L-1,5Z", P.pink, rim, 2.2f)
            both { shape("M1,-3 C7,-20 25,-18 22,-4 C20,8 7,6 1,-1Z", P.coral, rim, 2.5f) }
            box(-6f, -8f, 12f, 12f, 5f, P.lemon, rim, 2.4f)
        }
        "kept", "promise_updated" -> {
            both { shape("M3,6 L15,18 L9,18 L7,23 L-1,10Z", sky, rim, 2.2f) }
            oval(0f, -4f, 17f, 17f, P.lemon, rim, 2.6f)
            oval(0f, -4f, 12f, 12f, card)
            stroke("M-6,-4 L-1,1 L7,-9", P.moss, 4.6f)
        }
        "plan" -> {
            box(-19f, -14f, 38f, 33f, 5f, card, rim, 2.5f)
            box(-18f, -13f, 36f, 10f, 4f, P.coral)
            dash(-18f, -3f, 18f, -3f, rim, 2f)
            both { dash(9f, -19f, 9f, -10f, rim, 3.4f) }
            heart(1f, 9f, .58f, P.berry)
            both { oval(12f, 3f, 1.8f, 1.8f, P.caramel) }
        }
        "wish" -> {
            stroke("M-3,1 L-20,14", P.dusk, 4.4f)
            stroke("M3,8 L-9,20", P.lake, 4.4f)
            stroke("M-7,-6 L-21,2", P.pink, 4.4f)
            star(8f, -6f, .94f, P.lemon, 14f, rim)
        }
        "question", "question_queued" -> {
            shape("M-12,-20 H12 Q21,-20 21,-11 V4 Q21,12 12,12 H0 L-11,21 L-10,12 H-12 Q-21,12 -21,4 V-11 Q-21,-20 -12,-20Z", sky, rim, 2.6f)
            stroke("M-6,-9 C-6,-17 8,-16 6,-8 C5,-4 0,-5 0,0", rim, 3.8f)
            oval(0f, 6.5f, 2.4f, 2.4f, rim)
        }
        "kid_word_coined", "word", "letters" -> {
            at(-2f, 1f, angle = -5f) {
                box(-17f, -16f, 33f, 34f, 7f, butter, rim, 2.6f)
                stroke("M-9,11 L-1,-9 L7,11 M-6,4 H4", P.berry, 4.2f)
            }
            star(16f, -14f, .55f, P.coral, 14f, rim)
        }
        else -> return false
    }
    return true
}

@Composable
fun Feedback(error: String?) {
    if (error != null)
        Text(
            error,
            color = palette.danger,
            style = type.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
}

@Composable
fun ScrollPage(width: Dp = 452.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.widthIn(max = width)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
fun BackLink(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = palette.primary,
        style = type.labelLarge,
        modifier =
            Modifier.clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

/** "Peek-a-Boo" may break after a hyphen, not inside the Boo. */
internal fun String.hyphens() = replace("-", "-\u200b")

/** [items] side by side in equal cells. Where large print leaves a cell less than [least], they fold into a second row. */
@Composable
internal fun <T> Cells(items: List<T>, least: Dp, cell: @Composable (T, Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val need = least * LocalDensity.current.fontScale
        var across = items.size
        while (across > 1 && maxWidth / across < need) across = (across + 1) / 2
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (row in items.chunked(across)) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (item in row) cell(item, Modifier.weight(1f).fillMaxHeight())
                if (row.size < across) Spacer(Modifier.weight((across - row.size).toFloat()))
            }
        }
    }
}
