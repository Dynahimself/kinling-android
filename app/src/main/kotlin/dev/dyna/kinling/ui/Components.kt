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

@Composable
fun Page(framed: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val p = palette
    val paper = remember(p) { Sketch(p) }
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
                            dash(x, y, x + .68f, y + .1f, fade(ink, 14), .6f)
                        }
                    }
                    if (framed || size.width > size.height)
                        at(half, 0f) {
                            both {
                                at(half, -6f, .75f) {
                                    if (candy) {
                                        star(-28f, 44f, 1.29f, rose, -14f, ink)
                                        heart(-58f, 64f, .86f, sky, 15f, ink)
                                    } else {
                                        stroke("M5,18 Q-34,20 -66,70", P.moss, 2.4f)
                                        for (i in 0..3) {
                                            leaf(
                                                -i * 15f,
                                                18f + i * 10,
                                                .82f,
                                                -70f + i * 14,
                                                if (i % 2 == 0) P.grass else sage,
                                            )
                                            leaf(-i * 15f, 18f + i * 10, .77f, 164f - i * 11, sage)
                                        }
                                        daisy(-26f, 37f, .94f)
                                        daisy(-59f, 68f, .48f, rose)
                                    }
                                }
                                at(half, h, .8f, .8f) {
                                    for (i in 0..2) leaf(
                                        -7f * i,
                                        4f,
                                        1.6f - i * .17f,
                                        -11f - i * 29,
                                        sage,
                                    )
                                    daisy(-35f, -14f, 1.05f, peach)
                                }
                            }
                        }
                }
            }
        }
        Box(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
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
            ShadowStyle.DieCut -> Modifier.offset(3.dp, 5.dp).background(p.edge, shape)
            ShadowStyle.Paper -> Modifier.offset(y = 5.dp).background(p.edge.copy(.56f), shape)
            ShadowStyle.Wash -> Modifier.rotate(-1.7f).background(p.edge.copy(.45f), shape)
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
    val shape = RoundedCornerShape(if (p.theme == Theme.COTTAGE) 15.dp else 26.dp)
    val bg = if (enabled) p.primary else p.sage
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
