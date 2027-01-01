package dev.dyna.kinling.art

import android.graphics.*
import dev.dyna.kinling.net.Room
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

/** Everything in a room that moves: by itself, with the wind, or because somebody touched it. */
internal class RoomLife(room: Room, light: Daylight, p: Palette, weather: SpaceWeather, decor: RoomDecor = RoomDecor.classic(room)) : Outdoors(room, light, p, weather, decor) {
    private val cloth = Path()
    private val fold = Path()
    private val warmth = pool(P.lemon, 150, 60f)
    private val pleat = tint(fabric, edge, .42f)
    private val beam =
        // Hardly there on the glass, where it would bleach the sky. It gathers on the sill and fades across the floor.
        LinearGradient(0f, 40f, 0f, 440f, intArrayOf(fade(P.icing, 18), fade(P.icing, 30), fade(P.icing, 128), fade(P.lemon, 74), fade(P.lemon, 0)),
            floatArrayOf(0f, .26f, .46f, .64f, 1f), Shader.TileMode.CLAMP)
    private val vapour = LinearGradient(0f, 0f, 0f, -78f, intArrayOf(fade(P.icing, 190), fade(P.icing, if (lit) 150 else 240), fade(P.icing, 0)),
        floatArrayOf(0f, .34f, 1f), Shader.TileMode.CLAMP)
    private val shade = LinearGradient(0f, 0f, 0f, -78f, intArrayOf(fade(P.denim, 90), fade(P.denim, if (lit) 30 else 104), fade(P.denim, 0)),
        floatArrayOf(0f, .34f, 1f), Shader.TileMode.CLAMP)
    private val mote = if (p.isDark) P.lemon else tint(P.marigold, P.lemon, .35f)
    private val flags = intArrayOf(rose, sky, butter)
    private val bulbs = intArrayOf(P.lemon, rose, sky)
    private val sunny = !late && !rainy
    private val turf = if (snowy) tint(P.moss, P.icing, .45f) else P.grass
    private val wings = intArrayOf(lilac, rose)
    // A tree in blossom, in leaf or under snow.
    private val leafy = tint(sage, P.grass, if (lit) .46f else .26f)
    private val crown = if (blossom) tint(P.pink, P.icing, .34f) else if (rainy) tint(leafy, P.moss, .14f) else if (snowy) tint(leafy, P.lake, .12f) else leafy
    private val depths = if (blossom) tint(P.pink, P.berry, .12f) else tint(P.grass, P.moss, if (rainy || snowy) .3f else .12f)
    private val gloss = tint(crown, if (blossom) P.icing else P.lime, .62f)
    private val snowcap = tint(P.icing, P.denim, .06f)
    private val bark = if (blossom) tint(P.berry, P.pink, .34f) else P.moss

    /** The lights that came with the room, in the place they were made for. Any others hang over the window. */
    private val own = decor.lamp == RoomDecor.classic(room).lamp
    private val lamps = Array(LAMPS) { Cutout(-22f, -2f, 22f, 48f) }
    private val pieces = Array(PIECES) { Cutout(-72f, -98f, 76f, 12f) }
    /** Whether the cutouts below are as large as this canvas wants them. */
    var handy = false

    /** Once per size, together with the walls. */
    fun cut(scale: Float) {
        if (!own && decor.lamp != LampStyle.FAIRY_LIGHTS) for (i in lamps.indices) {
            shining()
            lamps[i].cut(this, scale) { lampBody(decor.lamp, i, lit) }
        }
        if (taken) for (i in pieces.indices) {
            inside(CORNER_X, 350f)
            pieces[i].cut(this, scale) { toyPiece(decor.toy, i) }
        }
        shining()
    }

    fun front() {
        when (room) {
            Room.nursery -> nursery()
            Room.kitchen -> kitchen()
            Room.bath -> bath()
            Room.backyard -> backyard()
        }
        shining()
    }

    // -- What the indoors share ---------------------------------------------------------------

    private fun window() {
        sunbeams()
        if (botanical) vines()
        else {
            curtain(-1f)
            curtain(1f)
        }
        if (snowy) for (i in 0..5) {
            // Frost on the sill catches the light.
            val x = if (i < 3) 170f + i * 15f else 400f + (i - 3) * 15f
            shining()
            shine(x, 206f - i % 2 * 5, .34f * (.35f + .65f * abs(sin(t * 1.3f + i * 1.9f))), veil(P.icing, .95f))
        }
        if (!own) {
            // Pinned up over the window: at both ends, and once in the middle.
            val many = if (decor.lamp == LampStyle.FAIRY_LIGHTS) 7 else 3
            swag(114f, 10f, 300f, 20f, 21f, many)
            swag(300f, 20f, 486f, 10f, 21f, many)
            if (decor.lamp != LampStyle.FAIRY_LIGHTS) inside(300f, 20f)
            bloom(300f, 20f, .62f, butter)
            shining()
        }
        gusts()
    }

    // -- What the family put up ---------------------------------------------------------------

    /** A string from one pin to another with [many] lights on it, hanging through by [deep]. The wind has its way with it. */
    private fun swag(x: Float, y: Float, xx: Float, yy: Float, deep: Float, many: Int) {
        val style = decor.lamp
        val shock = if (yard) impulse.energy(RoomProp.TREE) else 0f
        val age = impulse.age(RoomProp.TREE)
        val midX = (x + xx) / 2
        val midY = (y + yy) / 2 + deep * 2 + 2.4f * sin(t * .8f + x) + shock * 8f * sin(age * 13f)
        if (lit) shining() else if (yard) outside(midX, y) else inside(midX, y)
        cloth.rewind()
        cloth.moveTo(x, y)
        cloth.quadTo(midX, midY, xx, yy)
        shape(cloth, 0, fade(ink, 190), if (yard) 2.4f else 2f)
        oval(x, y, 4f, 4f, P.caramel, edge, 1.6f)
        oval(xx, yy, 4f, 4f, P.caramel, edge, 1.6f)
        // All of the glow first, or each of them would fog up the one before it.
        for (pass in (if (lit) 0 else 1)..1) for (i in 0 until many) {
            val k = (i + .5f) / many
            val u = 1 - k
            val px = x * u * u + 2 * midX * u * k + xx * k * k
            val py = y * u * u + 2 * midY * u * k + yy * k * k
            // Neighbours never breathe together.
            val beat = .5f + .5f * sin(t * 1.25f + i * 1.9f + x * .01f)
            val size = if (yard) 1f else .84f
            at(px, py, size, angle = -8f * (wind(px) - .35f) - 4f * sin(t * 1.55f + i * 1.1f) - 24f * shock * sin(age * 8f + i * .7f)) {
                if (pass == 0) lamp(0f, lampHeart(style), (if (style == LampStyle.FAIRY_LIGHTS) .5f else .94f) + .1f * beat + .25f * shock, .66f + .3f * beat)
                else if (style == LampStyle.FAIRY_LIGHTS) bulb(i, beat)
                else {
                    val kind = i % LAMPS
                    if (!handy || !lamps[kind].put(c)) lampBody(style, kind, lit)
                    if (lit) kindle(style, i, beat)
                }
            }
        }
        shining()
    }

    /** A rug by itself, with nobody on it. */
    fun showRug() {
        onShow = true
        now(0f, null)
        floorCover()
    }

    /** A few lamps on a short string around the origin, all of them on. */
    fun showLamps() {
        onShow = true
        now(.6f, null)
        swag(-76f, -26f, 76f, -26f, 14f, if (decor.lamp == LampStyle.FAIRY_LIGHTS) 7 else 3)
    }

    /** What would stand in the corner, or the empty place for it. */
    fun showToy() {
        onShow = true
        now(1.2f, null)
        if (taken) corner()
        else at(CORNER_X, CORNER_Y - 30f) {
            for (i in 0..11) arc(0f, 0f, 50f, 27f, i * 30f, 15f, fade(edge, 200), 3.4f)
            shine(-15f, -5f, .8f, P.marigold)
            shine(15f, 3f, 1.15f, P.marigold)
            shine(-3f, 10f, .6f, P.marigold)
        }
    }

    private fun bulb(i: Int, beat: Float) {
        dash(0f, 0f, 0f, 3f, ink, 3.6f)
        oval(0f, 8.4f, 4.8f, 6.2f, if (lit) bulbs[i % 3] else tint(bulbs[i % 3], card, .2f), fade(edge, if (lit) 130 else 220), 1.3f)
        oval(-1.2f, 6.6f, 1.6f, 2.2f, veil(P.icing, if (lit) .6f + .4f * beat else .85f))
    }

    /** The part of a lamp that is alive. */
    private fun kindle(style: LampStyle, i: Int, beat: Float) {
        if (style != LampStyle.COZY_CANDLES) {
            // Paper and stars glow from within.
            oval(0f, 20f, 7f, 7.6f, veil(P.icing, if (style == LampStyle.STAR_GARLAND) .16f + .2f * beat else .5f + .4f * beat))
            return
        }
        val flicker = .11f * sin(t * 11f + i * 3f) + .07f * sin(t * 17.3f + i * 5f)
        at(0f, 27.5f, 1f - flicker * .4f, 1f + flicker, angle = 6f * sin(t * 2.3f + i)) {
            oval(0f, -4.6f, 3.4f, 5.8f, P.marigold, P.apricot, 1f)
            oval(0f, -3.2f, 1.7f, 3.2f, P.lemon)
        }
    }

    private fun piece(part: Int) {
        if (!handy || !pieces[part].put(c)) toyPiece(decor.toy, part)
    }

    /** What the family put in the corner. It stands nearest to whoever looks in, so it is painted after the kid. */
    fun corner() {
        val prop = decor.toy.prop ?: return
        val joy = impulse.energy(prop)
        val age = impulse.age(prop)
        // One hop, a smaller one, and it stands again.
        val hop = abs(sin(age * 7.4f)) * joy
        inside(CORNER_X, 350f)
        at(CORNER_X, CORNER_Y) {
            oval(1f, 0f, 62f, 8.5f, fade(ink, 44))
            when (decor.toy) {
                RoomToy.CLASSIC -> Unit
                RoomToy.GAME_NOOK -> nook(joy, age, hop)
                RoomToy.ART_EASEL -> {
                    at(0f, 0f, angle = 2.6f * joy * sin(age * 13f)) {
                        piece(0)
                        at(0f, -78f, angle = 5f * joy * sin(age * 11f)) { at(0f, 78f) { piece(1) } }
                    }
                    at(47f, 0f, angle = 11f * joy * sin(age * 16f)) { at(-47f, 0f) { piece(2) } }
                    // The paint is still wet.
                    val u = frac(t / 4.3f) * 3f
                    shining()
                    if (u < 1f) shine(18f, -62f, .46f * sin(u * PI.toFloat()))
                }
                RoomToy.SNACK_TRAY -> {
                    piece(0)
                    at(40f, -13f * hop, angle = 7f * joy * sin(age * 12f)) { at(-40f, 0f) { piece(2) } }
                    at(5f, -38f - 9f * hop, angle = 9f * joy * sin(age * 14f)) { at(-5f, 38f) { piece(1) } }
                    for (i in 0..1) whiff(5f, -60f - 9f * hop, .46f + .24f * joy, frac(t * .2f + i * .5f), i * .4f, -.16f + .2f * (wind(CORNER_X) - .4f))
                }
                RoomToy.TOY_BASKET -> {
                    val peek = .5f + .5f * sin(t * .9f)
                    at(0f, 0f, 1f + .03f * joy * sin(age * 19f), 1f - .05f * joy * sin(age * 19f)) {
                        piece(0)
                        at(0f, 1f - 22f * hop, angle = 5f * joy * sin(age * 9f)) { piece(1) }
                        at(37f, -43f - 6f * peek - 15f * abs(sin(age * 8.6f + .7f)) * joy, angle = 5f * sin(t * 1.3f) + 12f * joy * sin(age * 12f)) {
                            stowaway(t % 4.7f in 4.3f..4.45f || joy > .25f)
                        }
                        piece(2)
                    }
                }
                RoomToy.BEANBAG -> {
                    // Somebody has just got up, or is about to drop into it.
                    val flat = 1f - .2f * joy * cos(age * 10f) + .007f * sin(t * 1.1f)
                    at(0f, 0f, 1f + (1f - flat) * .55f, flat) { piece(0) }
                    at(0f, -19f * hop, angle = 6f * joy * sin(age * 9f)) { piece(1) }
                }
            }
            shining()
        }
        when (decor.toy) {
            RoomToy.SNACK_TRAY -> bursts(prop, 4, 1.2f, .3f) { i, k, _, _ -> whiff(CORNER_X + 5f + (i - 1.5f) * 9f, CORNER_Y - 62f, .8f + .1f * i, k, i * .37f, (i - 1.5f) * .4f) }
            RoomToy.ART_EASEL -> splatter(prop)
            else -> Unit
        }
        sparkles(prop, if (decor.toy == RoomToy.SNACK_TRAY) 5 else 9)
    }

    /** The screen is a lamp of its own, and somebody small marches across it until the end of time. */
    private fun nook(joy: Float, age: Float, hop: Float) {
        val tilt = 2.2f * joy * sin(age * 15f)
        at(-31f, 0f, angle = tilt) { at(31f, 0f) { piece(0) } }
        at(0f, -12f * hop, angle = 6f * joy * sin(age * 12f)) { piece(1) }
        at(-31f, 0f, angle = tilt) {
            shining()
            val flash = joy * abs(sin(age * 9f))
            box(-16.5f, -62.5f, 33f, 23f, 3.5f, tint(tint(P.twilight, P.denim, .34f), P.icing, flash * .6f))
            if (lit) lamp(0f, -51f, .62f + .06f * sin(t * 2.1f), .34f + .3f * flash)
            val step = (t * 2.4f).toInt()
            val x = -14f + abs(step % 12 - 6) * 2.7f
            for (i in PIXELS.indices step 2) {
                spot[i] = x + PIXELS[i] * 2.3f
                spot[i + 1] = -57f + PIXELS[i + 1] * 2.3f + step % 2
            }
            dots(spot, PIXELS.size / 2, if (flash > .3f) P.coral else P.lime, 2.3f)
            box(-7f + 7f * sin(t * 1.3f), -43.6f, 12f, 2.2f, 1f, P.lemon)
            // Lights that run around the sign.
            for (i in 0..2) oval(-15f + i * 15f, -86f, 2.3f, 2.3f, if ((step + i) % 3 == 0) P.icing else P.marigold, edge, 1.1f)
        }
        inside(CORNER_X, 350f)
    }

    /** A few drops that got away. */
    private fun splatter(prop: RoomProp) = bursts(prop, 9, .9f, .1f) { i, k, x, y ->
        val turn = i * .7f - 3.4f
        val far = (34f + 40f * frac(i * .618034f)) * k.pow(.7f)
        val color = when (i % 4) { 0 -> P.coral; 1 -> P.marigold; 2 -> P.denim; else -> P.grass }
        shining()
        val r = (5f - 2.4f * k) * min(1f, (1 - k) * 4) * min(1f, k * 12)
        oval(x + cos(turn) * far, y + sin(turn) * far + 70f * k * k, r, r * 1.15f, color, fade(P.icing, 170), 1.2f)
    }

    private val spot = FloatArray(PIXELS.size)

    private fun sunbeams() {
        if (!sunny) return
        shining()
        val much = (if (p.isDark) .46f else 1f) * if (snowy) .55f else 1f
        val slow = .5f + .5f * sin(t * .42f)
        shape("M196,40 H296 L118,440 H-62Z", veil(P.icing, much * (.58f + .28f * slow)), shader = beam)
        shape("M318,40 H394 L268,440 H158Z", veil(P.icing, much * (.66f - .28f * slow)), shader = beam)
    }

    /** Dust in the sunbeams. It sinks, and every now and then a grain turns and lights up. */
    private fun motes() {
        if (!sunny) return
        shining()
        for (i in 0..17) {
            val a = frac(i * .618034f)
            val u = frac(i * .7549f + t * (.018f + .014f * a))
            val y = 60f + u * 330f
            val x = 300f - a * 170f - (y - 40f) * .38f + (if (i % 3 == 0) 150f else 0f) + 9 * sin(t * (.5f + .4f * a) + i) + 16 * push()
            val spark = .5f + .5f * sin(t * (.9f + a) + i * 2.3f)
            val r = 1.5f + 1.5f * a + spark
            oval(x, y, r * 2.1f, r * 2.1f, veil(mote, .26f * spark * min(1f, min(u, 1 - u) * 8)))
            oval(x, y, r, r, veil(if (spark > .86f) P.icing else mote, (.5f + .5f * spark) * min(1f, min(u, 1 - u) * 8)))
        }
    }

    private fun push() = impulse.energy(RoomProp.WINDOW)

    /** One curtain, tied halfway. Its free edges fill like a sail, and the hem comes along a little later. */
    private fun curtain(side: Float) {
        val b = wind(300f + side * 150f).coerceAtMost(2.3f)
        val late = wind(300f + side * 150f + 130f).coerceAtMost(2.3f)
        val flap = sin(t * 2.9f + side) * (1.2f + 2.4f * b)
        val tie = -3f - 6f * b + flap * .3f
        val outer = 170f - 17f * late + flap
        val inner = 104f - 33f * late + flap * 1.4f
        val low = 213f - 3f * late
        val high = 212f - 15f * late
        val bulge = 92f - 21f * b + flap * .5f
        inside(300f + side * 134f, 110f)
        at(300f, 0f, side, 1f) {
            cloth.rewind()
            cloth.moveTo(100f, 20f)
            cloth.lineTo(171f, 20f)
            cloth.cubicTo(178f, 62f, 175f - 3f * b, 100f, 154f + tie, 132f)
            cloth.cubicTo(171f - 4f * b, 158f, 176f - 9f * b, 184f, outer, low)
            for (k in 1..4) {
                val x = mix(outer, inner, k / 4f)
                val y = mix(low, high, k / 4f)
                cloth.quadTo(x + (outer - inner) / 8, y - (high - low) / 8 + 9f, x, y)
            }
            cloth.cubicTo(inner - 1f, 190f - 9f * b, 109f - 11f * b, 160f, 121f + tie, 132f)
            cloth.cubicTo(112f - 15f * b, 106f, bulge, 68f, 100f, 20f)
            cloth.close()
            if (candy) shape(cloth, 0, card, w + 7)
            shape(cloth, fabric, edge, w)
            fold.rewind()
            for (k in 1..3) {
                val s = k / 4f
                fold.moveTo(mix(104f, 169f, s), 26f)
                fold.cubicTo(mix(bulge + 5f, 176f, s), 68f, mix(114f - 13f * b, 172f, s), 104f, mix(124f, 151f, s) + tie, 128f)
                fold.moveTo(mix(124f, 151f, s) + tie, 137f)
                fold.cubicTo(mix(112f - 10f * b, 169f, s), 160f, mix(inner + 3f, outer - 3f, s), 184f, mix(inner, outer, s), mix(high, low, s) + 1f)
            }
            shape(fold, 0, veil(pleat, .62f), 2.6f)
            // Light on the edge that faces the window, and a ribbon along the hem.
            fold.rewind()
            fold.moveTo(104f, 27f)
            fold.cubicTo(bulge + 6f, 68f, 117f - 15f * b, 104f, 125f + tie, 127f)
            fold.moveTo(inner + 5f, high - 8f)
            for (k in 1..4) {
                val x = mix(inner, outer, k / 4f)
                val y = mix(high, low, k / 4f) - 8f
                fold.quadTo(x - (outer - inner) / 8, y - (low - high) / 8 + 8f, x - if (k == 4) 4f else 0f, y)
            }
            shape(fold, 0, veil(P.icing, .6f), 2.8f)
            // The ends of the bow hang free.
            at(141f + tie, 139f, angle = 9f + 19f * b + flap * 2) { shape("M-3,0 Q-6,13 -11,24 L-4,22 L0,27 Q2,13 3,0Z", butter, edge, 1.8f) }
            at(144f + tie, 139f, angle = -8f + 11f * b + flap * 1.4f) { shape("M-3,0 Q-1,13 -2,21 L3,18 L8,22 Q6,11 3,0Z", butter, edge, 1.8f) }
            box(116f + tie, 126f, 42f, 13f, 6f, butter, edge, 2f)
            bloom(138f + tie, 132.5f, .68f, angle = flap * 3)
        }
        glaze = null
    }

    /** Around a cottage window there are leaves instead, and long tendrils that swing. */
    private fun vines() {
        for (i in 0..10) {
            val turn = i * 16f - 80f
            val x = 300f + 113f * sin(turn / 57.3f)
            val y = 128f - 113f * cos(turn / 57.3f)
            inside(x, y)
            at(x, y, .9f, angle = turn + (if (i % 2 == 0) 62f else -62f) + 9f * wind(x) * sin(t * 2.2f + i)) {
                shape("M0,1 Q-22,-19 0,-37 Q21,-15 0,1Z", if (i % 3 == 0) P.lime else P.grass, P.moss, 2f)
                stroke("M0,0 Q-3,-20 0,-26", fade(P.moss, 190), 2f)
            }
            if (i % 2 == 0) bloom(x, y, .62f, angle = 8f * wind(x))
        }
        for (i in 0..5) {
            val side = if (i % 2 == 0) -1f else 1f
            val out = 88f + i / 2 * 12f
            val x = 300f + side * out
            val length = 168f - i / 2 * 42f + i % 2 * 12f
            val b = wind(x)
            // Each tip swings later and further than what it hangs from.
            val swing = 20f * (b - .35f) + 7f * sin(t * 1.9f + i * 1.4f) * (.5f + b)
            // From the vine on the arch, wherever that is at this x.
            val y = 128f - sqrt(115f * 115f - out * out)
            inside(x, 120f)
            fold.rewind()
            fold.moveTo(x, y)
            fold.quadTo(x + swing * .1f, y + length * .5f, x + swing, y + length)
            shape(fold, 0, P.moss, 2.4f)
            for (k in 1..5) {
                val s = k / 5.2f
                at(x + swing * s * s + swing * .2f * s * (1 - s), y + length * s, .5f, angle = (if (k % 2 == 0) 108f else -108f) - swing * .8f + 7f * sin(t * 2.6f + k + i)) {
                    shape("M0,1 Q-22,-19 0,-37 Q21,-15 0,1Z", if (k % 2 == 0) P.grass else sage, P.moss, 2.6f)
                }
            }
            bloom(x + swing, y + length, .6f, if (i % 3 == 0) rose else P.icing, swing)
        }
        glaze = null
    }

    /** Each leaf on a stem of its own, the outer ones looser. */
    private fun plant(x: Float, y: Float, s: Float) {
        val b = wind(x)
        inside(x, y - 40f * s)
        at(x, y, s) {
            for (i in -2..2) {
                at(i * 7f, -27f, 1.7f - i % 2 * .25f, angle = i * 31f + (b - .4f) * 7f + (2.4f + 3f * b) * sin(t * 1.9f + i * 1.1f) + impulse.energy(RoomProp.WINDOW) * 7f * sin(t * 17f + i * 2f)) {
                    shape("M0,1 Q-22,-19 0,-37 Q21,-15 0,1Z", if (i % 2 == 0) P.grass else sage, P.moss, 2.4f)
                    stroke("M0,0 Q-3,-20 0,-26 M-1,-9 L6,-17", fade(P.moss, 190), 2f)
                }
                if (botanical) bloom(i * 22f + b * 2, -78f + i * i * 8f + 1.4f * sin(t * 1.9f + i), .68f)
            }
            shape("M-34,-36 H34 L24,0 H-24Z", peach, edge, w)
            box(-38f, -42f, 76f, 13f, 6f, P.coral, edge, w)
            heart(0f, -16f, .71f, P.icing)
        }
        glaze = null
    }

    private fun lamp(x: Float, y: Float, s: Float, amount: Float = 1f) =
        at(x, y, s) { oval(0f, 0f, 60f, 60f, veil(P.icing, amount), shader = warmth) }

    /**
     * A curl of steam: born at the mouth of whatever is hot, wide and lazy further up, and then it's gone. Two thirds
     * of it is a faint shadow, or white steam would vanish before a white wall.
     */
    private fun steam(x: Float, y: Float, s: Float, u: Float, seed: Float, lean: Float) {
        if (u !in 0f..1f) return
        val amount = min(1f, u * 7f) * min(1f, (1 - u) * 1.7f)
        at(x + lean * u * 26f, y - u * 38f * s, s * (.72f + .5f * u)) {
            shining()
            swoosh(12, 4.6f + 4.2f * u, veil(P.icing, amount), shader = shade) { k -> wisp(k, seed, lean, 1.5f) }
            swoosh(12, 2.8f + 3.2f * u, veil(P.icing, amount), shader = vapour) { k -> wisp(k, seed, lean, 0f) }
            // A second, thinner strand winds around the first.
            swoosh(12, 1.5f + 1.7f * u, veil(P.icing, amount * .8f), shader = vapour) { k -> wisp(k * .82f, seed + .45f, lean, 1f) }
        }
    }

    /** One strand of it, for a small cup in front of a dark floor. */
    private fun whiff(x: Float, y: Float, s: Float, u: Float, seed: Float, lean: Float) =
        at(x + lean * u * 26f, y - u * 38f * s, s * (.72f + .5f * u)) {
            shining()
            swoosh(12, 3.6f + 4f * u, veil(P.icing, min(1f, u * 7f) * min(1f, (1 - u) * 1.7f)), shader = vapour) { k -> wisp(k, seed, lean, 0f) }
        }

    private fun wisp(k: Float, seed: Float, lean: Float, off: Float) {
        penX = sin(k * 6.4f - t * 1.9f + seed * TAU) * (1.5f + 12f * k) + lean * 20f * k * k + off
        penY = -76f * k + off
    }

    /** What the last taps set free. [fly] places and paints number i of it, [k] of the way through its life. */
    private inline fun bursts(prop: RoomProp, count: Int, life: Float, spread: Float, fly: (i: Int, k: Float, x: Float, y: Float) -> Unit) {
        for (b in 0 until RoomImpulse.BURSTS) {
            val age = impulse.burst(b, prop)
            if (age < 0) continue
            for (i in 0 until count) {
                val k = (age - spread * i / count) / (life * (.8f + .35f * frac(i * .7549f)))
                if (k in 0f..1f) fly(i, k, impulse.x(b), impulse.y(b))
            }
        }
    }

    /** The window flies open: a few loops of wind, and the weather comes in for a look around. */
    private fun gusts() {
        bursts(RoomProp.WINDOW, 3, 1.5f, .5f) { i, k, _, y ->
            shining()
            windLine(200f + i * 30f, (y + 10f).coerceIn(60f, 130f) + i * 38f, 300f - i * 30f, 1f, 0f, 3.4f, 1f, k)
        }
        bursts(RoomProp.WINDOW, 16, 2f, .55f) { i, k, x, y ->
            val a = frac(i * .618034f)
            val way = if (i % 2 == 0) 1f else -1f
            val px = mix(x, 300f, .4f) + way * (26f + 60f * a + 200f * (.45f + .55f * a) * k.pow(.75f)) + 16f * sin(k * 9f + i)
            val py = min(y, 130f) + 20f * a + 210f * (.4f + .6f * frac(i * .414f)) * k.pow(1.6f) - 34f * sin(k * PI.toFloat()) * a
            drift(i, px, py, .95f, k)
        }
    }

    /** One of whatever this weather has in the air. */
    private fun drift(i: Int, x: Float, y: Float, s: Float, k: Float) {
        val amount = min(1f, min(k * 9f, (1 - k) * 4f))
        val turn = i * 67f + k * 420f * if (i % 2 == 0) 1 else -1
        val flip = cos(k * 11f + i).let { if (abs(it) < .25f) .25f else it }
        inside(x, y)
        when {
            snowy -> if (i % 3 == 0) oval(x, y, 3.6f * s, 3.6f * s, veil(P.icing, amount)) else flake(x, y, s, turn, amount)
            rainy -> {
                oval(x, y, 3.2f * s, 4.6f * s, veil(tint(P.dew, P.icing, .2f), amount), veil(P.lake, amount * .8f), 1.3f)
                oval(x - 1f, y - 1.6f, 1f * s, 1.4f * s, veil(P.icing, amount))
            }
            blossom && late -> firefly(x, y, s * amount, .5f + .5f * sin(k * 14f + i))
            blossom -> petal(x, y, s * .9f, turn, flip, i, amount)
            else -> if (i % 3 == 2) petal(x, y, s * .8f, turn, flip, i, amount) else greenery(x, y, s * .62f, turn, flip, i, amount)
        }
    }

    /** Stars and hearts jump off what was touched and fall. */
    private fun sparkles(prop: RoomProp, count: Int) {
        bursts(prop, count, .95f, .12f) { i, k, x, y ->
            shining()
            val turn = i * TAU / count + .4f * (i % 3)
            val far = (30f + 54f * frac(i * .618034f)) * (1 - (1 - k) * (1 - k))
            val px = x + cos(turn) * far
            val py = y + sin(turn) * far * .8f + 62f * k * k - 14f * k
            val s = sin(min(1f, k * 1.15f) * PI.toFloat())
            if (i % 4 == 0) heart(px, py, .5f * s, P.coral, i * 23f)
            else if (i % 2 == 0) star(px, py, .5f * s, P.lemon, k * 160f + i * 40, P.marigold)
            else {
                shine(px, py, .8f * s, P.marigold)
                shine(px, py, .5f * s)
            }
        }
    }

    // -- Nursery ------------------------------------------------------------------------------

    private fun nursery() {
        window()
        garland(-1f)
        garland(1f)
        clock()
        if (lit) {
            shining()
            lamp(111f, 158f, 1.55f + .1f * sin(t * 1.1f), .82f + .16f * sin(t * 1.1f))
            star(111f, 158f, 1.65f, P.lemon, 13f + 2f * sin(t * .8f), edge)
        }
        plant(44f, 182f, .83f)
        plant(if (taken) 604f else 585f, 340f, 1.22f)
        motes()
        sparkles(RoomProp.BUNTING, 12)
        sparkles(RoomProp.CLOCK, 8)
    }

    /** Pennants on a string, and after dark the fairy lights between them. */
    private fun garland(side: Float) {
        val jolt = impulse.energy(RoomProp.BUNTING)
        val bob = 2f * sin(t * .9f + side) + 9f * impulse.shake(RoomProp.BUNTING, 15f)
        val dip = 124f + bob
        inside(300f + side * 250f, 40f)
        cloth.rewind()
        cloth.moveTo(300f + side * 352f, -4f)
        cloth.quadTo(300f + side * 262f, dip, 300f + side * 172f, 2f)
        shape(cloth, 0, edge, 3f)
        for (i in 0..4) {
            val k = .14f + i * .175f
            val u = 1 - k
            val x = 300f + side * (352f * u * u + 524f * u * k + 172f * k * k)
            val y = -4f * u * u + 2 * dip * u * k + 2f * k * k
            val b = wind(x)
            val lean = (b - .3f) * .34f + .11f * sin(t * (2.6f + jolt) + i * 1.3f) * (.5f + b) + jolt * .7f * sin(t * 19f + i * 1.9f)
            inside(x, y)
            at(x, y, angle = side * (k - .5f) * 52f) {
                // Sewn to the string along the top, so only the tip can go.
                c.skew(-lean, 0f)
                shape("M-17,0 H17 L0,34Z", flags[i % 3], edge, if (candy) 3f else 2f)
                shine(0f, 11f, .51f)
            }
        }
        if (!lit || !own) return
        shining()
        for (i in 1..6) {
            val k = i / 7f - .03f
            val u = 1 - k
            val x = 300f + side * (352f * u * u + 524f * u * k + 172f * k * k)
            val y = -4f * u * u + 2 * dip * u * k + 2f * k * k + 6f
            // Neighbours never breathe together.
            val beat = .5f + .5f * sin(t * 1.5f + i * 2.1f + side)
            lamp(x, y, .44f + .12f * beat + .3f * jolt, .55f + .45f * beat)
            oval(x, y, 4.6f, 5.8f, bulbs[i % 3], fade(edge, 120), 1f)
            oval(x - 1f, y - 1.6f, 1.6f, 2f, veil(P.icing, .6f + .4f * beat))
        }
    }

    private fun clock() {
        val push = impulse.energy(RoomProp.CLOCK)
        val line = if (candy) 3.4f else 2f
        val beat = sin(t * PI.toFloat() * .9f)
        inside(CLOCK_X, CLOCK_Y)
        at(CLOCK_X, CLOCK_Y) {
            // Out from under the house, and back with every second.
            at(0f, 29f, angle = (11f + 15f * push) * beat) {
                dash(0f, 2f, 0f, 20f, edge, line + 1.2f)
                dash(0f, 2f, 0f, 20f, P.marigold, 1.6f)
                oval(0f, 24f, 7.4f, 7.4f, P.marigold, edge, line)
                heart(0f, 24f, .32f, P.icing)
            }
            val hour = when (light) { Daylight.Morning -> 245f; Daylight.Afternoon -> 75f; Daylight.Evening -> 215f; Daylight.Night -> 290f }
            at(0f, 14f, angle = hour + push * 40) { dash(0f, 1f, 0f, -5.6f, edge, 3f) }
            at(0f, 14f, angle = t * 6f + push * 360) { dash(0f, 2f, 0f, -9f, edge, 2f) }
            oval(0f, 14f, 1.9f, 1.9f, P.coral)
            val age = impulse.age(RoomProp.CLOCK)
            val out = ease(age / .13f) * (1 - ease((age - 1.5f) / .22f))
            // Two bows, one for each half of its name.
            if (out > .01f) at(0f, -7f, out, angle = -14f * max(0f, sin(age * 8.4f))) { cuckoo(age) }
            else box(-5f, -12f, 10f, 9f, 4f, P.toast, edge, 1.6f)
        }
        shining()
    }

    private fun cuckoo(age: Float) {
        shape("M7,-1 L17,-3 L16,4 L7,4Z", sky, edge, 1.7f)
        oval(0f, 0f, 10f, 9.4f, P.lemon, edge, 1.9f)
        val open = max(0f, sin(age * 8.4f)) * 3f
        shape("M-9,-2 L-17,-1 L-9,2Z", P.apricot, edge, 1.5f)
        if (open > .5f) at(0f, open) { shape("M-9,0 L-15,1 L-9,3Z", P.apricot, edge, 1.5f) }
        oval(-4f, -2.6f, 1.5f, 1.9f, ink)
        oval(1f, 2f, 2.3f, 1.5f, P.pink)
        stroke("M-1,-9 Q0,-14 4,-13 M1,-9 Q4,-12 7,-10", edge, 1.8f)
    }

    // -- Kitchen ------------------------------------------------------------------------------

    private fun kitchen() {
        window()
        if (own) for (side in -1..1 step 2) {
            // Under each shelf, over the fruit and the teapot, and as far along it as a wide window shows.
            val x = 300f + side * 224f
            if (lit) {
                // What all of them together do for the wall.
                val breath = .8f + .2f * sin(t * .8f + side * .85f)
                shining()
                at(x, 88f, 1.85f + .12f * breath, 1.1f) { oval(0f, 0f, 60f, 60f, veil(P.icing, .7f * breath), shader = warmth) }
            }
            swag(x - 48f, 82f, x + 48f, 82f, 5f, 5)
            swag(x - 48f + side * 96f, 82f, x + 48f + side * 96f, 82f, 5f, 5)
        }
        glints()
        kettle()
        plant(112f, 342f, 1.09f)
        motes()
        sparkles(RoomProp.KETTLE, 7)
    }

    /** One jar or fruit after the other catches the light. */
    private fun glints() {
        shining()
        for (i in 0..1) {
            val beat = t * .46f + i * .5f
            val u = frac(beat)
            val turn = (floor(beat).toInt() * 7 + i * 5) % 11
            val s = sin(u * PI.toFloat()).pow(3)
            val x = if (turn < 8) 300f + (if (turn < 4) -1 else 1) * (193f + turn % 4 * 44f) else 25f + (turn - 8) * 32f
            val y = if (turn < 8) 33f else 134f
            at(x, y, 1f, angle = u * 70f) {
                shine(0f, 0f, .92f * s, veil(P.marigold, .5f))
                shine(0f, 0f, .74f * s)
            }
        }
    }

    private fun kettle() {
        val joy = impulse.energy(RoomProp.KETTLE)
        val age = impulse.age(RoomProp.KETTLE)
        inside(510f, 150f)
        // A small flame under it, and now and then the lid can't hold the steam.
        box(478f, 167f, 64f, 9f, 4f, if (candy) ink else P.slate, edge, 2f)
        for (i in 0..2) flame(492f + i * 17f, 175f, .46f + .2f * joy, i + 1f)
        inside(510f, 130f)
        if (candy) stroke(SPOUT, card, 20f)
        stroke(SPOUT, edge, 15f)
        stroke(SPOUT, if (candy) rose else wood, 15f - w * 2)
        oval(510f, 141f, 49f, 31f, rose, edge, w)
        stroke("M470,138 Q474,122 489,116", fade(P.icing, 170), 5f)
        oval(509f, 117f, 29f, 9f, if (candy) ink else P.umber, edge, w)
        bloom(510f, 146f, .86f)
        val u = frac(t / 2.9f)
        val puff = if (u < .3f) abs(sin(u / .3f * TAU)) * (1 - u / .3f) else 0f
        val hop = 2.6f * puff + 21f * abs(sin(age * 8.2f)) * joy
        at(509f, 113f - hop, angle = 7f * puff * sin(t * 31f) + 24f * joy * sin(age * 12f)) {
            shape("M-29,3 Q-25,-9 0,-10 Q25,-9 29,3 Q0,12 -29,3Z", butter, edge, w)
            oval(0f, -11f, 7.5f, 7f, wood, edge, 2f)
            stroke("M-17,-3 Q-11,-6 -4,-6.5", veil(P.icing, .8f), 2.6f)
        }
        val lean = -.5f - .5f * wind(440f)
        for (i in 0..3) steam(442f, 103f, .84f + .55f * joy, frac(t * .21f + i * .25f), i * .29f, lean)
        if (hop > 1.2f) for (side in -1..1) if (side != 0) steam(509f + side * 30f, 112f, .42f + .3f * joy, frac(t * .9f + side * .2f), side * .3f, side * .8f)
        bursts(RoomProp.KETTLE, 7, 1.5f, .5f) { i, k, _, _ ->
            val side = if (i % 2 == 0) -1f else 1f
            if (i < 3) steam(442f, 101f, 1.15f + .1f * i, k, i * .37f, -1f + i * .5f)
            else steam(509f + side * (8f + i * 3f), 104f, 1f + .07f * i, k, i * .41f, side * (.3f + i * .1f))
        }
        shining()
    }

    // -- Bath ---------------------------------------------------------------------------------

    private fun bath() {
        window()
        water()
        showers()
        val lean = .5f * wind(300f) - .1f
        for (i in 0..4) {
            val x = if (i < 2) 190f - i * 38f else 412f + (i - 2) * 82f
            steam(x, 200f - i % 2 * 6, .92f + i % 3 * .2f, frac(t * .135f + i * .381f), i * .31f, lean)
        }
        if (lit && own) for (i in 0..2) candle(BOTTLES + i * 42 + 15f, 48f, .84f + i % 2 * .26f, i * 1.7f)
        // It stands where the toy would.
        if (!taken) plant(509f, 344f, .8f)
        for (i in 0..12) {
            val a = frac(i * .618034f + .07f)
            val life = frac(i * .7549f + t * (.075f + .035f * frac(i * .414f)))
            // Most of them rise beside the kid, where they can be seen.
            val x = if (i % 2 == 0) 14f + a * 180f else 404f + a * 190f
            drifting(x, 204f, 196f + 40f * a, .46f + .62f * frac(i * .5698f), life, i)
        }
        bursts(RoomProp.TUB, 15, 2f, .7f) { i, k, x, y -> froth(i, k, x, y, 1f) }
        bursts(RoomProp.DUCK, 7, 1.5f, .4f) { i, k, x, y -> froth(i, k, x, y, .72f) }
        sparkles(RoomProp.DUCK, 5)
    }

    private fun froth(i: Int, k: Float, x: Float, y: Float, s: Float) {
        val a = frac(i * .618034f + .3f)
        drifting(x + (a - .5f) * 150f * (.35f + .65f * k), min(y, 206f), 120f + 90f * a, s * (.5f + .75f * frac(i * .7549f)), k, i)
    }

    /** From the foam up to the ceiling, and there it pops. */
    private fun drifting(x: Float, y: Float, reach: Float, s: Float, life: Float, i: Int) {
        val px = x + (7f + 9f * life) * sin(life * 11f + i * 1.7f) + 12f * (wind(x) - .4f) * life
        val py = y - reach * life
        inside(px, py)
        if (life < .94f) {
            val size = s * ease(life * 9f)
            val squash = 1f + .055f * sin(t * 3.4f + i)
            at(px, py, size * squash, size / squash) {
                oval(0f, 0f, 14f, 14f, fade(P.dew, 74), fade(P.lake, 120), 3.6f)
                oval(0f, 0f, 14f, 14f, 0, P.icing, 2f)
                stroke("M-9,-3 Q-7,-10 -1,-10", P.icing, 3.5f)
                stroke("M3,10 Q8,9 10,3", rose, 3f)
            }
        } else {
            val k = (life - .94f) / .06f
            shining()
            at(px, py, s * (1 + .5f * k)) { stroke(POP, veil(P.icing, 1 - k), 3.2f) }
        }
        shining()
    }

    private fun water() {
        val splash = impulse.energy(RoomProp.TUB)
        c.save()
        // All of it floats behind the near rim.
        c.clipRect(-60f, 60f, 660f, 222f)
        for (i in 0..8) {
            val x = -10f + frac(i * .618034f + t * (.012f + .006f * (i % 3))) * 620f
            val beat = .5f + .5f * sin(t * (1.5f + i % 3 * .4f) + i * 1.9f)
            val half = 7f + 12f * beat
            inside(x, 212f)
            dash(x - half, 208.5f + i % 3 * 3.4f, x + half, 208.5f + i % 3 * 3.4f, veil(P.icing, .35f + .6f * beat), 2f + beat * .8f)
        }
        duck()
        for (i in 0..17) {
            val x = -14f + i * 37f
            // Less of it around the duck, and a patch of open water on the other side.
            val near = if (abs(x - DUCK_X) < 64f) .36f else if (x in 430f..520f) .46f else 1f
            val up = 2f * sin(t * 1.15f + x * .022f) + splash * 6f * sin(t * 12f + i)
            val ry = (19f + i * 7 % 17) * near + up
            inside(x, 212f)
            oval(x, 222f - ry * .28f, 29f, ry, fade(P.denim, 84))
            oval(x, 223f - ry * .26f, 27.4f, ry - 1.4f, card)
            if (near == 1f) arc(x - 2f, 222f - ry * .2f, 19f, ry * .66f, 205f, 62f, veil(P.icing, .9f), 3f)
        }
        c.restore()
        shining()
    }

    private fun duck() {
        val glee = impulse.energy(RoomProp.DUCK)
        val age = impulse.age(RoomProp.DUCK)
        // Hops twice before it remembers that it is made of rubber.
        val hop = 46f * abs(sin(age * 6.2f)) * glee
        val y = 197f + 2.6f * sin(t * 1.5f) - hop
        inside(DUCK_X, 190f)
        for (i in 0..1) {
            val u = frac(t * .34f + i * .5f)
            val r = 36f + 34f * u
            arc(DUCK_X, 212f, r, r * .17f, 0f, 360f, veil(P.icing, (1 - u) * .8f), 2.2f)
        }
        at(DUCK_X, y, .94f, angle = 5f * sin(t * 1.15f + .8f) + 17f * glee * sin(age * 12.4f)) {
            val squeeze = 1f + .14f * glee * sin(age * 21f)
            at(0f, 14f, squeeze, 1 / squeeze) {
                shape("M-48,-24 Q-38,-12 -22,-18 H20 C42,-20 46,10 18,14 H-20 C-44,14 -56,-4 -48,-24Z", P.lemon, edge, w)
                shape("M-24,-8 Q-4,-20 10,-6 Q4,10 -12,7 Q-22,4 -24,-8Z", P.marigold)
                oval(20f, -35f, 25f, 23f, P.lemon, edge, w)
                shape("M42,-38 Q58,-38 59,-31 Q52,-24 41,-28Z", P.apricot, edge, 2f)
                if (glee > .2f) stroke("M22,-41 Q27,-46 32,-41", ink, 3f)
                else oval(27f, -41f, 3.6f, 4.6f * if (t % 4.1f in 3.7f..3.84f) .15f else 1f, ink)
                if (glee <= .2f) oval(28f, -42.5f, 1.3f, 1.6f, P.icing)
                oval(23f, -30f, 5f, 3f, P.pink)
                stroke("M5,-46 Q9,-54 18,-54", veil(P.icing, .85f), 3.6f)
                stroke("M18,-57 Q17,-65 24,-65 M21,-57 Q24,-63 29,-61", edge, 2.2f)
            }
        }
    }

    /** What is left in the shower head, one drop after the other. */
    private fun showers() {
        inside(530f, 150f)
        val tone = tint(P.dew, P.lake, if (p.isDark) .1f else .5f)
        for (i in 0..8) {
            val u = frac(i * .618034f + t * (.72f + .12f * (i % 3)))
            val from = 522f + i % 5 * 11f
            val top = 124f - i % 5 * 6f
            val y = top + (206f - top) * u * u
            if (u < .93f) at(from - 7f * u, y, .8f + .3f * (i % 2)) {
                shape("M0,-8 Q4.6,0 3.4,3.4 Q0,7 -3.4,3.4 Q-4.6,0 0,-8Z", veil(tone, .95f), veil(P.icing, .85f), 1.3f)
            }
            else arc(from - 7f, 210f, 6f + 90f * (u - .93f), 2.4f, 0f, 360f, veil(P.icing, (1 - u) * 13f), 1.8f)
        }
    }

    private fun flame(x: Float, y: Float, s: Float, seed: Float) {
        val flicker = .1f * sin(t * 11f + seed * 3) + .07f * sin(t * 17.3f + seed * 5)
        shining()
        at(x, y, s * (1 - flicker * .4f), s * (1 + flicker), angle = 5f * sin(t * 2.3f + seed) + 7f * (wind(x) - .4f)) {
            shape("M0,-28 Q11,-13 7,-4 Q0,3 -7,-4 Q-11,-13 0,-28Z", P.marigold, P.apricot, 1.4f)
            shape("M0,-17 Q5.5,-9 3.4,-3 Q0,0 -3.4,-3 Q-5.5,-9 0,-17Z", P.lemon)
            oval(0f, -4f, 2f, 2.6f, P.icing)
        }
    }

    private fun candle(x: Float, y: Float, s: Float, seed: Float) {
        val flicker = .5f + .25f * sin(t * 9.1f + seed * 2) + .25f * sin(t * 14.7f + seed * 4)
        shining()
        lamp(x, y - 18f * s, (1.02f + .1f * flicker) * s, .78f + .22f * flicker)
        at(x, y, s) {
            box(-6.5f, -13f, 13f, 15f, 3f, P.milk, edge, 1.8f)
            stroke("M-6,-9 Q-3,-5 -2,-10 Q0,-6 3,-10", P.icing, 2.4f)
        }
        flame(x, y - 12f * s, .78f * s, seed)
    }

    // -- Backyard -----------------------------------------------------------------------------

    private fun backyard() {
        if (!snowy) for (i in 0..3) {
            // The wind combs the grass, a stroke at a time.
            val u = frac(t * .07f * (.6f + .5f * wind(300f)) + i * .27f)
            val x = -140f + u * 800f
            val y = 272f + i * 37 % 120
            inside(x, y)
            swoosh(10, 7f, veil(P.lime, sin(u * PI.toFloat()) * .5f)) { k ->
                penX = x + k * 130f
                penY = y - 8f * sin(k * PI.toFloat()) + 3f * sin(t + k * 4)
            }
        }
        meadow()
        canopy(-1f)
        canopy(1f)
        if (!own) swag(96f, 56f, 504f, 56f, 62f, if (decor.lamp == LampStyle.FAIRY_LIGHTS) 13 else if (decor.lamp == LampStyle.STAR_GARLAND) 7 else 5)
        else if (lit) lanterns()
        if (!late) butterfly()
        weatherInTheYard()
        if (late) {
            val many = blossom
            fireflies(if (many) 16 else 7, 20f, if (many) 110f else 150f, 560f, if (many) 300f else 230f, 1f, .2f)
        }
        showerOfLeaves()
    }

    private fun meadow() {
        for (i in 0..40) {
            val x = (i * 93 % 727) - 54f
            val y = 258f + i * 67 % 198
            // Not behind the kid, and not through the blanket, which gets wider towards the front.
            if (y <= 408 && x in min(135f, 150f - (y - 300f) * .7f)..max(470f, 452f + (y - 300f) * .63f) || snowy && i % 2 == 1) continue
            // Nor behind something that is taller than it.
            if (taken && abs(x - CORNER_X) < 56 && y in 320f..405f) continue
            val b = wind(x)
            // The wave rolls across the yard, and a stem bends from its foot.
            val bend = 19f * (b - .3f) + 5f * sin(t * 1.8f - x * .016f)
            inside(x, y)
            at(x, y) {
                c.skew(-bend / 60f, 0f)
                stroke(if (i % 4 < 2) TUFT else TUFT_LOW, turf, 3f)
            }
            // Only the tips look out.
            if (snowy) {
                oval(x, y + 1.5f, 15f, 6f, fade(P.denim, 84))
                oval(x - 1f, y, 14f, 6f, P.icing)
            }
            if (snowy && i % 3 != 0) continue
            at(x + 8, y + 2, .62f + i % 3 * .2f, angle = bend * .8f) {
                dash(0f, 0f, 0f, -17f, P.moss, 2.4f)
                shape("M0,-3 Q9,-11 14,-6 Q8,0 0,-3Z", turf)
                bloom(0f, -20f, .84f, if (snowy) P.dew else if (i % 3 == 0) rose else card, bend * .5f)
            }
        }
    }

    /** Leaves in the back and leaves in front, and each ball of them has its own idea of the wind. */
    private fun canopy(side: Float) {
        val shock = impulse.energy(RoomProp.TREE)
        val age = impulse.age(RoomProp.TREE)
        for (i in 0 until BLOBS.size / 4) {
            val u = BLOBS[i * 4]
            val y = BLOBS[i * 4 + 1]
            val back = i < BACK
            val x = 300f + side * u
            val dx = 7f * (wind(x) - .4f) + 2.2f * sin(t * 1.25f + i * 1.3f + side) + shock * 7f * sin(age * 21f + i)
            val dy = 1.8f * sin(t * 1.05f + i * 1.9f) + shock * 4f * sin(age * 17f + i * 2)
            val rx = BLOBS[i * 4 + 2]
            val ry = BLOBS[i * 4 + 3]
            inside(x, y)
            at(x + dx, y + dy, rx / 60f, ry / 60f, angle = side * i * 13f + 2.4f * (wind(x) - .4f) + shock * 3f * sin(age * 15f + i)) {
                shape(BALL, if (back) depths else crown, bark, if (candy) 3f else 1.8f)
            }
            if (!back || snowy) at(x + dx * 1.15f, y + dy, rx / 60f, ry / 60f) {
                // Light on top, and leaves that overlap like the tiles of a roof.
                if (snowy) shape("M-50,-16 C-54,-44 -26,-62 2,-60 C30,-61 55,-42 50,-14 Q43,-3 34,-12 Q24,3 12,-9 Q0,5 -12,-10 Q-24,2 -33,-11 Q-43,-4 -50,-16Z",
                    if (back) tint(snowcap, P.denim, .24f) else snowcap, fade(P.denim, 110), 1.3f)
                else stroke("M-38,-20 Q-31,-29 -22,-26 M-16,-39 Q-7,-46 2,-40 M12,-43 Q22,-44 27,-35", veil(gloss, .9f), 4.4f)
                if (!back) stroke("M-35,10 Q-27,20 -18,11 M-8,-6 Q1,5 11,-5 M17,16 Q27,25 36,13 M-10,31 Q0,41 11,31", veil(depths, .8f), 3.4f)
            }
        }
        for (i in 0..8) {
            val x = 300f + side * (166f + i * 27f)
            val y = 64f + i * 37 % 49
            val b = wind(x)
            val sway = 7f * (b - .4f) + shock * 8f * sin(age * 19f + i * 2)
            inside(x, y)
            if (blossom) bloom(x + sway, y, .74f + i % 3 * .12f, if (i % 2 == 0) P.icing else tint(P.pink, P.icing, .5f), sway * 3)
            else if (i % 3 == 1) {
                // Apples, or red berries with a cap of snow.
                at(x + sway * .7f, y, angle = -sway * 1.5f) {
                    dash(0f, -13f, 0f, -6f, P.moss, 2.4f)
                    oval(0f, 2f, 9.5f, 10f, P.coral, edge, 2f)
                    oval(-3.4f, -1f, 2.2f, 3f, fade(P.icing, 190))
                    if (snowy) oval(0f, -6f, 8f, 3.6f, P.icing)
                }
            } else at(x + sway, y, .62f, angle = side * 30f + i * 53 % 90 - 45f + 15f * b * sin(t * 2.7f + i * 1.7f)) {
                shape("M0,17 Q-19,0 0,-18 Q19,2 0,17Z", if (i % 2 == 0) crown else depths, bark, 2.6f)
                stroke("M0,14 Q-2,0 0,-9", veil(bark, .8f), 2.2f)
            }
        }
        shining()
    }

    private fun lanterns() {
        val shock = impulse.energy(RoomProp.TREE)
        val age = impulse.age(RoomProp.TREE)
        val dip = 116f + 3f * sin(t * .8f) + shock * 8f * sin(age * 13f)
        shining()
        cloth.rewind()
        cloth.moveTo(96f, 56f)
        cloth.quadTo(300f, dip, 504f, 56f)
        shape(cloth, 0, fade(ink, 190), 2.4f)
        for (x in 0..1) oval(96f + x * 408f, 56f, 4f, 4f, P.caramel, edge, 1.6f)
        for (i in 0..4) {
            val k = .1f + i * .2f
            val x = 96f + 408f * k
            val y = 56f * (1 - 2 * k * (1 - k)) + 2 * dip * k * (1 - k)
            val beat = .5f + .5f * sin(t * 1.25f + i * 1.8f)
            at(x, y, angle = -9f * (wind(x) - .35f) - 5f * sin(t * 1.55f + i * 1.1f) - 24f * shock * sin(age * 8f + i * .7f)) {
                lamp(0f, 19f, 1.02f + .1f * beat + .25f * shock, .74f + .26f * beat)
                dash(0f, 0f, 0f, 6f, fade(ink, 190), 2f)
                if (i % 2 == 0) {
                    oval(0f, 19f, 14f, 13f, butter, edge, 2f)
                    stroke("M-5,7 Q-11,19 -5,31 M5,7 Q11,19 5,31 M0,6 V32", fade(edge, 100), 1.5f)
                } else {
                    shape("M-8,7 H8 Q14,19 8,32 H-8 Q-14,19 -8,7Z", rose, edge, 2f)
                    stroke("M-10,15 H10 M-11,20 H11 M-10,25 H10", fade(edge, 100), 1.5f)
                }
                oval(0f, 20f, 6f, 7f, veil(P.icing, .5f + .4f * beat))
                box(-6f, 4f, 12f, 4f, 2f, P.caramel, edge, 1.4f)
                box(-5f, 31f, 10f, 3.6f, 1.8f, P.caramel, edge, 1.4f)
                dash(0f, 35f, 0f, 41f, P.coral, 2.4f)
            }
        }
    }

    /** Loops around the garden on a fine day. When it rains or snows it sits on a trunk and waits. */
    private fun butterfly() {
        val shelter = rainy || snowy
        val u = t * .36f + 2.5f
        val x = if (shelter) 82f else 300f + 192f * sin(u)
        val y = if (shelter) 176f else 196f + 48f * sin(u * 2f + .5f) + 9f * sin(t * 4.1f)
        val dx = cos(u)
        val beat = if (shelter) .72f + .26f * sin(t * 1.1f) else .2f + .8f * abs(sin(t * 7.4f))
        inside(x, y)
        at(x, y, if (shelter) .86f else 1.08f, angle = if (shelter) -16f else 24f * dx + 7f * sin(t * 4.1f)) {
            both {
                at(0f, 0f, beat, 1f) {
                    shape("M1,1 C6,-25 31,-27 29,-9 C28,1 12,4 1,1Z", wings[0], edge, 2f)
                    shape("M1,2 C14,1 25,8 19,18 C13,25 3,13 1,2Z", wings[1], edge, 2f)
                    oval(19f, -11f, 4f, 4f, P.icing)
                    oval(12f, 10f, 2.6f, 2.6f, P.lemon)
                }
            }
            box(-2.4f, -8f, 4.8f, 19f, 2.4f, P.plum)
            stroke("M-1,-8 Q-4,-16 -8,-17 M1,-8 Q4,-16 8,-17", P.plum, 1.7f)
        }
        shining()
    }

    private fun showerOfLeaves() {
        bursts(RoomProp.TREE, 20, 2.1f, .5f) { i, k, x, y ->
            val a = frac(i * .618034f)
            val side = if (x < 300f) -1f else 1f
            val from = if (abs(x - 300f) < 90f) x + (a - .5f) * 150f else 300f + side * (105f + 190f * a)
            val px = from + 26f * sin(k * 7f + i) + 40f * k
            val py = min(y, 96f) + 20f * frac(i * .414f) + 290f * k.pow(1.25f) * (.55f + .45f * frac(i * .7549f))
            // After dark the tree lets go of its lights.
            if (late && i % 2 == 0) firefly(px, py - 110f * k, 1.1f * min(1f, min(k * 8, (1 - k) * 3)), .5f + .5f * sin(k * 17f + i))
            else drift(i, px, py, 1.1f, k)
        }
        if (late) sparkles(RoomProp.TREE, 9)
    }

    private companion object {
        const val DUCK_X = 96f
        /** Whoever lives in the little arcade, pixel by pixel. */
        val PIXELS = floatArrayOf(1f, 0f, 4f, 0f, 1f, 1f, 2f, 1f, 3f, 1f, 4f, 1f, 0f, 2f, 2f, 2f, 3f, 2f, 5f, 2f, 0f, 3f, 1f, 3f, 2f, 3f, 3f, 3f, 4f, 3f, 5f, 3f, 1f, 4f, 4f, 4f)
        const val SPOUT = "M526,134 Q589,103 566,151 Q556,165 536,148 M475,129 L445,108 L472,153"
        const val POP = "M0,-12 V-18 M0,12 V18 M12,0 H18 M-12,0 H-18 M8.5,-8.5 L12.7,-12.7 M-8.5,-8.5 L-12.7,-12.7 M8.5,8.5 L12.7,12.7 M-8.5,8.5 L-12.7,12.7"
        const val TUFT = "M0,1 Q-3,-11 -10,-17 M0,1 Q-1,-13 1,-23 M0,1 Q4,-9 11,-15"
        const val TUFT_LOW = "M0,1 Q-4,-7 -9,-11 M0,1 Q0,-9 3,-15 M0,1 Q5,-6 9,-9"
        /** From the middle of the yard outwards: place, height, and how wide and high. The first ones are behind. */
        val BLOBS = floatArrayOf(
            160f, 28f, 66f, 54f, 212f, 76f, 64f, 46f, 268f, 90f, 66f, 44f, 336f, 80f, 74f, 52f, 404f, 72f, 72f, 56f,
            176f, 42f, 62f, 46f, 238f, 22f, 72f, 56f, 300f, 44f, 70f, 52f, 364f, 18f, 78f, 60f, 432f, 44f, 74f, 60f,
        )
        const val BACK = 5
        /** A ball of leaves, with a bump for every bunch of them. */
        val BALL =
            Path().apply {
                moveTo(55f, 0f)
                for (i in 1..11) {
                    val end = i * TAU / 11
                    val half = end - TAU / 22
                    quadTo(73f * cos(half), 73f * sin(half), 55f * cos(end), 55f * sin(end))
                }
                close()
            }
    }
}
