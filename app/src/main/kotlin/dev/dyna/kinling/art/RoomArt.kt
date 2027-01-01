package dev.dyna.kinling.art

import android.graphics.Canvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.dyna.kinling.net.Room
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import java.time.Duration
import java.time.LocalTime
import kotlinx.coroutines.delay

enum class Daylight {
    Morning,
    Afternoon,
    Evening,
    Night;

    companion object {
        fun at(hour: Int = LocalTime.now().hour) =
            when (hour) {
                in 6..10 -> Morning
                in 11..16 -> Afternoon
                in 17..20 -> Evening
                else -> Night
            }
    }
}

/** A single wake-up at the next lighting change. No frames are requested between changes. */
@Composable
internal fun roomLight(): Daylight {
    val life = LocalLifecycleOwner.current.lifecycle
    return produceState(Daylight.at(), life) {
            life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    val now = LocalTime.now()
                    value = Daylight.at(now.hour)
                    val boundary =
                        when (value) {
                            Daylight.Morning -> 11
                            Daylight.Afternoon -> 17
                            Daylight.Evening -> 21
                            Daylight.Night -> 6
                        }
                    val delta = Duration.between(now, LocalTime.of(boundary, 0))
                    delay((if (delta.isNegative) delta.plusDays(1) else delta).toMillis() + 1)
                }
            }
        }
        .value
}

@Composable
fun Playroom(
    room: Room,
    light: Daylight,
    kid: Portrait,
    modifier: Modifier,
    clock: FloatState? = null,
) {
    val p = palette
    val art = remember(room, light, p) { RoomArt(room, light, p) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            art.draw(drawContext.canvas.nativeCanvas, size.width, size.height)
        }
        Kinling(
            kid,
            Modifier.fillMaxHeight(.88f)
                .fillMaxWidth()
                .padding(top = androidx.compose.ui.unit.Dp(12f)),
            clock,
        )
    }
}

class RoomArt(room: Room, light: Daylight, palette: Palette) {
    private val scene = Scene(room, light, palette)

    fun draw(canvas: Canvas, width: Float, height: Float) {
        scene.c = canvas
        val scale = maxOf(height / 450, width / 940)
        canvas.save()
        canvas.clipRect(0f, 0f, width, height)
        scene.at(width / 2 - 300 * scale, height / 2 - 225 * scale, scale) { scene.paint() }
        canvas.restore()
    }
}

private class Scene(val room: Room, val light: Daylight, p: Palette) : Sketch(p, scene = true) {
    val night = light == Daylight.Night
    val evening = light == Daylight.Evening
    val wood = if (candy) rose else if (botanical) P.caramel else P.toast
    val edge = if (candy) ink else if (botanical) P.crust else tint(P.crust, P.toast, .35f)
    val w = if (candy) 4.8f else 2.7f
    val wall =
        when (room) {
            Room.nursery -> if (botanical) sage else if (candy) lilac else butter
            Room.kitchen -> peach
            Room.bath -> sky
            Room.backyard -> sage
        }
    val skyTop =
        when (light) {
            Daylight.Morning -> sky
            Daylight.Afternoon -> P.dew
            Daylight.Evening -> P.dusk
            Daylight.Night -> P.twilight
        }
    val skyBottom =
        when (light) {
            Daylight.Morning -> butter
            Daylight.Afternoon -> P.icing
            Daylight.Evening -> peach
            Daylight.Night -> P.denim
        }
    val skyWash = wash(skyTop, skyBottom, 10f, 238f)
    val sunlight = wash(if (night) lilac else card, wall, -30f, 300f)
    val floor = wash(if (candy) peach else wood, if (botanical) P.toast else butter, 288f, 490f)
    // A dark theme keeps the same room and turns the lamp on. What lies outside its window is not lit by it.
    private val lamp = p.paints.lamp.toArgb()
    private val dusk = p.paints.dusk.toArgb()
    private val lamplight = if (p.isDark) Lamplight(lamp, dusk, 300f, 205f, 470f) else null
    private val pane = if (night) tint(dusk, P.icing, .8f) else tint(dusk, P.icing, .52f)
    private val panelight = if (p.isDark) Lamplight(pane, pane, 300f, 120f, 200f) else null
    private val warmth = pool(P.lemon, 150, 60f)

    private fun furniture(x: Float, y: Float, b: Float, h: Float, r: Float, col: Int) {
        if (candy) box(x - 5, y - 5, b + 10, h + 10, r + 4, card)
        box(x, y, b, h, r, col, edge, w)
    }

    private fun sky(x: Float, y: Float) {
        box(-190f, -120f, 980f, 460f, 0f, sky, shader = skyWash)
        if (night || evening)
            for (i in 0..42) {
                shine((i * 163 % 626).toFloat(), 7f + i * 67 % 160, .32f + i % 3 * .12f, butter)
            }
        at(x, y) {
            if (night) {
                shape("M10,-26 C-28,-35 -40,24 2,28 Q21,30 29,9 C7,21 -12,-10 10,-26Z", butter)
            } else {
                for (i in 0..11) at(0f, 0f, angle = i * 30f) {
                    dash(0f, -31f, 0f, -36f, P.lemon, 4f)
                }
                oval(0f, 0f, 25f, 25f, if (evening) P.coral else P.lemon, P.icing, 2f)
                if (candy) {
                    both { oval(10f, 0f, 2f, 4f, ink) }
                    stroke("M-4,3 Q0,9 4,3", ink, 2f)
                }
            }
        }
        for (i in -2..3) at(216f + i * 186f, 101f + (i % 2) * 36f, .8f + i * .09f) {
            shape(
                "M-56,0 Q-60,-23 -33,-21 C-26,-56 23,-51 25,-26 Q61,-36 61,0Z",
                fade(P.icing, if (night) 95 else 208),
            )
        }
        shape(
            "M-175,185 Q-30,86 148,180 Q239,109 326,169 Q450,81 535,155 Q656,99 780,134 V300 H-175Z",
            tint(sage, skyTop, .48f),
        )
        shape(
            "M-175,209 Q117,135 265,202 Q377,163 559,189 Q625,160 780,195 V350 H-175Z",
            if (night) P.lake else P.grass,
        )
    }

    private val windowRadius = if (botanical) 98f else if (candy) 48f else 32f
    private val cut =
        android.graphics.Path().apply {
            addRoundRect(
                185f,
                37f,
                415f,
                201f,
                windowRadius - 9,
                windowRadius - 9,
                android.graphics.Path.Direction.CW,
            )
        }

    private fun window() {
        val r = windowRadius
        furniture(174f, 26f, 252f, 186f, r, wood)
        c.save()
        c.clipPath(cut)
        sky(353f, 89f)
        c.restore()
        box(185f, 37f, 230f, 164f, r - 9, 0, edge, w)
        dash(300f, 35f, 300f, 201f, card, 9f)
        dash(186f, 130f, 414f, 130f, card, 8f)
        furniture(162f, 205f, 276f, 15f, 7f, wood)
        if (botanical) {
            for (i in 0..10) at(300f, 128f, angle = i * 16f - 80f) {
                leaf(0f, -112f, .9f, 56f)
                if (i % 2 == 0) daisy(0f, -109f, .66f)
            }
        } else
            at(300f, 0f) {
                both {
                    shape(
                        "M102,21 Q87,77 124,134 L104,201 Q140,217 165,198 Q164,135 146,130 Q186,68 163,21Z",
                        if (candy) rose else sage,
                        edge,
                        w,
                    )
                    stroke(
                        "M126,33 Q115,90 137,130 L129,196 M150,33 Q158,101 137,130 L151,195",
                        fade(edge, 110),
                        3f,
                    )
                    box(115f, 126f, 40f, 13f, 5f, butter, edge, 2f)
                    daisy(124f, 131f, .68f)
                }
            }
    }

    private fun interior() {
        box(-180f, -100f, 960f, 420f, 0f, wall, shader = sunlight)
        for (i in -5..20) {
            val x = i * 40f
            if (room == Room.bath) {
                dash(x, 0f, x, 300f, card, 3f)
                dash(-180f, x, 780f, x, card, 3f)
            } else {
                if (!candy && !botanical) dash(x, 0f, x, 300f, fade(card, 165), 11f)
                for (j in 0..5) {
                    val y = j * 50f + (i % 2) * 16f
                    when (p.motif) {
                        Motif.Leaf -> leaf(x, y, .42f, if (j % 2 == 0) 44f else -35f, fade(P.moss, 65))
                        Motif.Heart -> heart(x, y, .47f, card)
                        Motif.Star -> star(x + 19, y, .3f, fade(card, 170), i * 23f + j * 40)
                        Motif.Petal ->
                            at(x + 19, y, .62f, angle = i * 67f + j * 41) {
                                shape("M0,9 C-13,-1 -9,-14 -3,-12 L0,-8 L3,-12 C9,-14 13,-1 0,9Z", fade(P.pink, 96))
                            }
                        Motif.Wave ->
                            at(x + 20, y, .8f) { stroke("M-13,2 Q-9,-6 -4,0 Q0,6 5,0 Q9,-6 13,2", fade(P.lake, 70), 2.6f) }
                        Motif.Shine -> shine(x + 19, y, .39f, fade(edge, 56))
                    }
                }
            }
        }
        box(-180f, 249f, 960f, 50f, 0f, if (botanical) wood else card, edge, w)
        for (i in -6..28) dash(i * 30f, 252f, i * 30f, 294f, fade(edge, 90), 2f)
        box(-180f, 291f, 960f, 250f, 0f, wood, shader = floor)
        for (i in 0..5) {
            dash(-180f, 291f + i * 34f, 780f, 291f + i * 34f, fade(edge, 125), 2f)
            for (j in -2..5) {
                val x = j * 163f + (i % 2) * 69f
                dash(x, 293f + i * 34f, x - 9, 324f + i * 34f, fade(edge, 103), 2f)
                dash(x + 16, 301f + i * 34f, x + 70, 301f + i * 34f, fade(card, 110), 3f)
            }
        }
        window()
        if (!night && !candy) shape("M183,220 H410 L190,466 H-120Z", fade(P.icing, 60))
        val rug =
            when (room) {
                Room.bath -> sky
                Room.kitchen -> butter
                else -> if (botanical) sage else rose
            }
        oval(300f, 368f, 223f, 64f, fade(ink, 40))
        for (i in -8..8) {
            val v = kotlin.math.sqrt(1f - i * i / 81f)
            dash(300f + i * 24f, 363f + v * 59, 300f + i * 26f, 367f + v * 63, card, 7f)
        }
        oval(300f, 360f, 223f, 61f, rug, edge, w)
        oval(300f, 360f, 206f, 51f, 0, card, 5f)
        oval(300f, 360f, 193f, 45f, 0, fade(edge, 87), 2f)
    }

    private fun plant(x: Float, y: Float, s: Float) {
        at(x, y, s) {
            for (i in -2..2) {
                leaf(
                    i * 7f,
                    -27f,
                    1.7f - i % 2 * .25f,
                    i * 31f,
                    if (i % 2 == 0) P.grass else sage,
                    P.moss,
                )
                if (botanical) daisy(i * 22f, -78f + i * i * 8f, .68f)
            }
            shape("M-34,-36 H34 L24,0 H-24Z", peach, edge, w)
            box(-38f, -42f, 76f, 13f, 6f, P.coral, edge, w)
            heart(0f, -16f, .71f, P.icing)
        }
    }

    private fun nursery() {
        stroke("M-40,0 Q80,127 184,2 M416,2 Q526,127 650,0", edge, 3f)
        at(300f, 0f) {
            both {
                for (i in 0..4) at(
                    141f + i * 37,
                    64f - (i - 2) * (i - 2) * 7,
                    angle = 30f - i * 17,
                ) {
                    shape(
                        "M-17,0 H17 L0,34Z",
                        when (i % 3) {
                            0 -> rose
                            1 -> sky
                            else -> butter
                        },
                        edge,
                        2f,
                    )
                    shine(0f, 10f, .51f)
                }
            }
        }
        furniture(-18f, 182f, 168f, 126f, 15f, wood)
        box(-6f, 197f, 143f, 94f, 8f, edge)
        for (i in 0..5) at(10f + i * 21f, 281f, .95f, angle = if (i == 4) 8f else 0f) {
            val h = 54f + i * 17 % 23
            box(
                0f,
                -h,
                20f,
                h,
                5f,
                when (i % 3) {
                    0 -> rose
                    1 -> sky
                    else -> sage
                },
                ink,
                2f,
            )
            dash(4f, -12f, 16f, -12f, card, 3f)
            shine(10f, -h + 16f, .5f)
        }
        plant(44f, 182f, .83f)
        star(111f, 158f, 1.65f, P.lemon, 13f, edge)
        furniture(454f, 235f, 192f, 77f, 24f, card)
        furniture(461f, 189f, 144f, 82f, 32f, lilac)
        at(515f, 220f, angle = -15f) {
            box(-39f, -30f, 78f, 62f, 17f, butter, edge, w)
            heart(0f, 0f, 1.54f, P.coral)
        }
        box(439f, 252f, 185f, 31f, 12f, sage, edge, w)
        for (i in 0..5) dash(459f + i * 23, 256f, 459f + i * 23, 278f, card, 4f)
        plant(585f, 340f, 1.22f)
        for (i in 0..2) at(89f + i * 39, 337f - i % 2 * 12, angle = i * 12f - 13) {
            box(
                -22f,
                -22f,
                44f,
                44f,
                8f,
                when (i) {
                    0 -> sky
                    1 -> butter
                    else -> rose
                },
                edge,
                w,
            )
            if (i == 1) star(0f, 0f, .85f, P.marigold) else heart(0f, 0f, .89f, card)
        }
        at(495f, 347f) {
            oval(0f, 0f, 28f, 28f, peach, edge, w)
            stroke("M-12,-24 Q-23,0 12,24 M10,-25 Q0,0 25,9", card, 6f)
        }
    }

    private fun kitchen() {
        at(300f, 0f) {
            both {
                furniture(132f, 186f, 300f, 125f, 9f, sage)
                furniture(121f, 176f, 307f, 19f, 6f, wood)
                for (i in 0..2) {
                    box(145f + 92 * i, 207f, 80f, 93f, 8f, sage, edge, w)
                    oval(162f + 92 * i, 226f, 6f, 6f, P.toast, edge, 2f)
                }
                furniture(139f, 69f, 214f, 12f, 4f, wood)
                for (i in 0..3) {
                    box(162f + i * 47, 24f, 32f, 44f, 10f, if (i % 2 == 0) sky else rose, edge, w)
                    box(160f + i * 47, 20f, 36f, 11f, 4f, butter, edge, 2f)
                    heart(178f + i * 47, 48f, .64f, card)
                }
            }
        }
        for (i in 0..2) {
            oval(61f + i * 32, 142f, 21f, 19f, if (i == 2) P.lemon else P.coral, edge, w)
            leaf(61f + i * 32, 127f, .59f, 39f)
        }
        shape("M25,144 H158 Q141,184 97,175 Q44,177 25,144Z", sky, edge, w)
        stroke("M526,134 Q589,103 566,151 Q556,165 536,148 M475,129 L445,108 L472,153", edge, 15f)
        oval(510f, 144f, 49f, 32f, rose, edge, w)
        oval(509f, 117f, 29f, 9f, butter, edge, w)
        oval(509f, 106f, 8f, 8f, wood, edge, 2f)
        daisy(510f, 145f, .86f)
        plant(112f, 342f, 1.09f)
    }

    private fun bath() {
        furniture(15f, 103f, 146f, 24f, 7f, wood)
        for (i in 0..2) {
            val x = 34f + i * 43
            box(
                x,
                57f,
                30f,
                46f,
                9f,
                when (i) {
                    0 -> rose
                    1 -> butter
                    else -> sage
                },
                edge,
                w,
            )
            box(x + 6, 48f, 18f, 10f, 3f, card, edge, 2f)
            heart(x + 15, 78f, .63f, card)
        }
        stroke("M483,224 V113 Q485,65 533,88", edge, 16f)
        stroke("M483,224 V113 Q485,65 533,88", P.denim, 10f)
        at(543f, 99f, angle = -29f) {
            shape("M-32,0 Q0,-44 32,0Z", sky, edge, w)
            for (i in -2..2) dash(i * 11f, 10f, i * 15f, 35f, card, 5f)
        }
        shape("M-35,226 H635 L586,306 Q560,326 40,308Z", card, edge, w)
        for (i in 0..21) oval(i * 30f, 212f, 29f, 18f + i * 7 % 17, card)
        furniture(-34f, 221f, 682f, 27f, 12f, sky)
        for (i in 0..16) bubble((i * 157 % 616).toFloat(), 125f + i * 31 % 170, .6f + i % 4 * .22f)
        oval(103f, 323f, 46f, 24f, P.lemon, edge, w)
        oval(127f, 296f, 27f, 25f, P.lemon, edge, w)
        oval(150f, 300f, 16f, 7f, P.apricot, edge, 2f)
        oval(134f, 290f, 4f, 5f, ink)
        oval(93f, 321f, 22f, 12f, P.marigold)
        plant(509f, 344f, .8f)
    }

    private fun backyard() {
        sky(363f, 65f)
        box(-180f, 250f, 960f, 300f, 0f, sage)
        for (i in -5..20) {
            val x = 40f * i
            shapeFence(x)
        }
        dash(-180f, 235f, 780f, 235f, wood, 11f)
        at(300f, 0f) {
            both {
                box(193f, 38f, 55f, 270f, 16f, wood, edge, w)
                stroke("M215,201 Q216,89 123,71", wood, 27f)
                for (i in 0..7) {
                    oval(
                        160f + i * 31,
                        14f + i * 49 % 72,
                        73f,
                        57f,
                        if (i % 2 == 1) P.grass else sage,
                        P.moss,
                        2f,
                    )
                    if (i % 2 == 1)
                        oval(148f + i * 25, 69f + i * 13 % 44, 10f, 11f, P.coral, edge, 2f)
                }
            }
        }
        oval(300f, 354f, 241f, 58f, fade(P.grass, 120))
        shape("M159,300 H442 L502,396 H92Z", peach, edge, w)
        for (i in 0..6) dash(
            151f - i * 8,
            306f + i * 14,
            448f + i * 8,
            306f + i * 14,
            fade(card, 138),
            7f,
        )
        for (i in 0..40) {
            val x = (i * 93 % 727) - 54f
            val y = 258f + i * 67 % 198
            if (x < 135 || x > 470 || y > 408) {
                leaf(x, y, .6f, -35f)
                daisy(x + 8, y - 10, .5f + i % 3 * .21f, if (i % 3 == 0) rose else card)
            }
        }
    }

    private fun dim(light: Lamplight) {
        if (room == Room.backyard) {
            light.fall(c, -180f, -100f, 780f, 560f)
            return
        }
        c.save()
        c.clipOutPath(cut)
        light.fall(c, -180f, -100f, 780f, 560f)
        c.restore()
        c.save()
        c.clipPath(cut)
        panelight?.fall(c, 185f, 37f, 415f, 201f)
        c.restore()
    }

    private fun shining(x: Float, y: Float, s: Float) = at(x, y, s) { oval(0f, 0f, 60f, 60f, P.icing, shader = warmth) }

    /** Small warm lights, drawn after the dark so that they really are the brightest things in the room. */
    private fun lamps() {
        when (room) {
            Room.nursery -> {
                for (i in 1..7) {
                    // Along the string that holds the pennants.
                    val t = i / 8f
                    val x = -40f * (1 - t) * (1 - t) + 160f * t * (1 - t) + 184f * t * t
                    val y = 254f * t * (1 - t) + 2f * t * t
                    for (side in 0..1) bulb(if (side == 0) x else 600f - x, y, i)
                }
                shining(111f, 158f, 1.7f)
                star(111f, 158f, 1.65f, P.lemon, 13f, edge)
            }
            Room.kitchen -> for (side in 0..1) {
                // Under each shelf, over the fruit and the teapot.
                val x = if (side == 0) 76f else 524f
                box(x - 48f, 81f, 96f, 5f, 2.5f, butter)
                at(x, 86f, 1.9f, 1.25f) { oval(0f, 0f, 60f, 60f, P.icing, shader = warmth) }
            }
            Room.bath -> {
                for (i in 0..2) candle(34f + i * 43 + 15f, 48f, .8f + i % 2 * .25f)
            }
            Room.backyard -> {
                stroke("M96,58 Q300,112 504,58", fade(ink, 170), 2.4f)
                for (i in 0..4) {
                    val t = .1f + i * .2f
                    val x = 96f + 408f * t
                    val y = 58f + 108f * t * (1 - t)
                    shining(x, y + 14f, .9f)
                    box(x - 9f, y + 3f, 18f, 21f, 8f, if (i % 2 == 0) butter else rose, edge, 1.6f)
                    dash(x - 6f, y + 13.5f, x + 6f, y + 13.5f, fade(edge, 120), 1.4f)
                }
            }
        }
    }

    private fun bulb(x: Float, y: Float, i: Int) {
        shining(x, y + 6f, .42f)
        oval(x, y + 6f, 4.4f, 5.6f, if (i % 3 == 0) rose else if (i % 3 == 1) butter else sky)
    }

    private fun candle(x: Float, y: Float, s: Float) {
        shining(x, y - 12f, 1.05f * s)
        at(x, y, s) {
            box(-6f, -13f, 12f, 14f, 3f, P.milk, edge, 1.8f)
            shape("M0,-28 Q7,-19 0,-14 Q-7,-19 0,-28Z", P.marigold)
            shape("M0,-23 Q3,-18 0,-15 Q-3,-18 0,-23Z", P.lemon)
        }
    }

    private fun shapeFence(x: Float) {
        at(x, 197f) { shape("M0,67 V0 L15,-16 L30,0 V67Z", card, edge, 2f) }
    }

    fun paint() {
        if (room == Room.backyard) backyard()
        else {
            interior()
            when (room) {
                Room.nursery -> nursery()
                Room.kitchen -> kitchen()
                Room.bath -> bath()
                else -> Unit
            }
        }
        if (botanical)
            for (i in 0..36) {
                val x = i * 163 % 604f
                val y = i * 111 % 452f
                oval(x, y, 58f, 39f, fade(if (i % 2 == 0) P.lemon else P.lake, 10))
            }
        if (!candy)
            for (i in 0..1000) {
                val x = (i * i * 23 + i * 23) % 959 - 180f
                val y = (i * i * 47 + i * 37) % 457f
                dash(x, y, x + 1, y + .15f, fade(ink, 20), 1.3f)
            }
        if (lamplight != null) {
            dim(lamplight)
            lamps()
        } else if (night || evening)
            box(-180f, -90f, 960f, 630f, 0f, if (night) fade(P.night, 77) else fade(P.apricot, 34))
        if (night && room == Room.backyard) {
            for (i in 0..13) {
                val x = 42f + i * 163 % 520
                val y = 120f + i * 109 % 216
                oval(x, y, 10f, 10f, fade(P.lemon, 40))
                oval(x, y, 3f, 3f, P.lemon)
            }
        }
    }
}
