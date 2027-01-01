package dev.dyna.kinling.art

import android.graphics.*
import dev.dyna.kinling.net.Room
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

/**
 * One piece of something that hangs, hops or rocks, painted once at the size it has on screen and carried about from then
 * on. It may have as many stitches as it likes, a frame only ever pays for one picture. The box is in the piece's own units.
 */
internal class Cutout(private val left: Float, private val top: Float, private val right: Float, private val bottom: Float) {
    private var image: Bitmap? = null
    private var fine = 1f

    /** [scale] is how many pixels a unit takes. A few more than that, or it would blur when it's tilted. */
    fun cut(scene: RoomPaint, scale: Float, paint: () -> Unit) {
        fine = scale * FINE
        val sheet = Bitmap.createBitmap(ceil((right - left) * fine).toInt().coerceAtLeast(1), ceil((bottom - top) * fine).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        scene.c = Canvas(sheet).apply {
            scale(fine, fine)
            translate(-left, -top)
        }
        paint()
        image = sheet
    }

    /** False if there is nothing to put down yet, and whoever asked has to paint it. */
    fun put(canvas: Canvas): Boolean {
        val sheet = image ?: return false
        canvas.save()
        canvas.translate(left, top)
        canvas.scale(1 / fine, 1 / fine)
        canvas.drawBitmap(sheet, 0f, 0f, smooth)
        canvas.restore()
        return true
    }

    private companion object {
        const val FINE = 1.5f
        val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }
}

/** How heavy the outline of something small is. */
private val RoomPaint.fine get() = if (candy) 3.4f else 2.3f

/** An outlined piece. Stickers get their white edge as well. */
private fun RoomPaint.solid(d: String, color: Int, weight: Float = fine) {
    if (candy) shape(d, 0, card, weight + 5)
    shape(d, color, edge, weight)
}

private fun RoomPaint.block(x: Float, y: Float, b: Float, h: Float, r: Float, color: Int, weight: Float = fine) {
    if (candy) box(x, y, b, h, r, 0, card, weight + 5)
    box(x, y, b, h, r, color, edge, weight)
}

// -- On the floor -----------------------------------------------------------------------------

/** What the room's floor is covered with by default, and the strong thread that goes with it. */
private val RoomPaint.yarn
    get() = when (room) {
        Room.bath -> sky
        Room.kitchen -> butter
        Room.backyard -> peach
        Room.nursery -> if (botanical) sage else rose
    }
private val RoomPaint.warp
    get() = when (room) {
        Room.bath -> P.lake
        Room.kitchen -> P.marigold
        Room.backyard -> P.coral
        Room.nursery -> if (botanical) P.grass else P.coral
    }

private const val RUNNER = "M132,324 H468 Q480,324 484,333 L512,392 Q515,404 500,404 H100 Q85,404 88,392 L116,333 Q120,324 132,324Z"
private const val MAT = "M150,322 H450 Q478,322 488,342 L502,374 Q510,404 476,404 H124 Q90,404 98,374 L112,342 Q122,322 150,322Z"
private const val TUFTS = 48
private const val BLANKET = "M159,300 H442 L502,396 H92Z"

/** Another rug than the one that came with the room, in the shape that suits it. */
internal fun RoomPaint.rug(style: RugStyle) {
    val cut = when (room) {
        Room.nursery -> Path().apply { addOval(77f, 299f, 523f, 421f, Path.Direction.CW) }
        Room.kitchen -> outline(RUNNER)
        Room.bath -> outline(MAT)
        Room.backyard -> outline(BLANKET)
    }
    val night = tint(tint(P.twilight, lilac, .2f), P.icing, .06f)
    val hem = when (style) {
        RugStyle.STARLIGHT -> tint(butter, P.marigold, .3f)
        RugStyle.PATCHWORK -> tint(yarn, warp, .3f)
        else -> tint(yarn, warp, .42f)
    }
    at(0f, 7f) { shape(cut, fade(ink, 40)) }
    when (room) {
        // A fringe all round, threads at both ends of a runner, and tufts around a mat.
        Room.nursery -> for (i in -8..8) {
            val v = sqrt(1f - i * i / 81f)
            dash(300f + i * 24f, 363f + v * 57, 300f + i * 26f, 368f + v * 64, if (style == RugStyle.STARLIGHT) hem else card, 7f)
        }
        Room.kitchen -> for (i in 0..8) {
            val y = 330f + i * 8.6f
            val out = 300f - (113f + (y - 324f) * .36f)
            for (side in -1..1 step 2) dash(300f + side * (300f - out + 66f), y, 300f + side * (300f - out + 80f), y + 2.5f, if (style == RugStyle.STARLIGHT) hem else card, 4.6f)
        }
        Room.bath -> {
            val rim = PathMeasure(cut, true)
            val place = FloatArray(2)
            for (i in 0 until TUFTS) {
                rim.getPosTan(rim.length * i / TUFTS, place, null)
                oval(place[0], place[1], 11f, 8f, hem, edge, w * .8f)
            }
        }
        Room.backyard -> Unit
    }
    shape(cut, if (style == RugStyle.STARLIGHT) night else card, edge, w * 1.6f)
    c.save()
    c.clipPath(cut)
    when (style) {
        RugStyle.STARLIGHT -> starlight(night)
        RugStyle.PATCHWORK -> patchwork()
        else -> gingham()
    }
    c.restore()
    shape(cut, 0, hem, 11f)
    shape(cut, 0, edge, w)
    // A running stitch just inside the hem.
    at(300f, 360f, .945f, .9f) { at(-300f, -360f) { c.drawPath(cut, stitch(fade(if (style == RugStyle.STARLIGHT) P.lemon else warp, 210), 2.6f)) } }
}

private val dashes = DashPathEffect(floatArrayOf(7f, 7f), 0f)

private fun stitch(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    style = Paint.Style.STROKE
    strokeWidth = width
    strokeCap = Paint.Cap.ROUND
    pathEffect = dashes
}

private const val FAR = 292f
private const val NEAR = 424f

/** Half as wide as the floor is where somebody stands who looks at it from the door: wider towards the front. */
private fun half(y: Float) = 150f + (y - FAR) * .72f

/** Lines on the floor get further apart as they come closer. */
private fun row(k: Float) = FAR + (NEAR - FAR) * (.72f * k + .28f * k * k)

private fun tile(u: Float, uu: Float, v: Float, vv: Float) = Path().apply {
    val top = row(v)
    val low = row(vv)
    moveTo(300f + u * half(top), top)
    lineTo(300f + uu * half(top), top)
    lineTo(300f + uu * half(low), low)
    lineTo(300f + u * half(low), low)
    close()
}

/** Stripes both ways in thin paint, so they're twice as strong wherever they cross. */
private fun RoomPaint.gingham() {
    val thread = fade(tint(yarn, warp, .55f), 150)
    val columns = 9
    for (i in -columns..columns step 2) shape(tile((i - .5f) / columns, (i + .5f) / columns, -.2f, 1.2f), thread)
    val rows = 9
    for (i in 0..rows step 2) shape(tile(-1.3f, 1.3f, i / rows.toFloat(), (i + 1) / rows.toFloat()), thread)
}

private fun RoomPaint.starlight(night: Int) {
    oval(300f, 356f, 250f, 62f, tint(night, P.denim, .26f))
    oval(300f, 356f, 176f, 42f, tint(night, P.denim, .42f))
    // The Milky Way, woven in.
    for (i in 0..44) {
        val u = i / 44f
        oval(96f + u * 408f, 384f - u * 52f + 9f * sin(i * 2.4f), 1.2f + i % 3 * .7f, .9f + i % 3 * .4f, fade(P.icing, 130 + i % 4 * 30))
    }
    at(160f, 352f, 1.25f, .66f) {
        shape("M8,-22 C-22,-28 -34,18 -2,24 Q18,26 25,8 C6,17 -10,-8 8,-22Z", butter, tint(P.marigold, P.crust, .2f), 1.8f)
    }
    val spots = floatArrayOf(118f, 380f, .62f, 214f, 330f, .6f, 208f, 388f, .8f, 262f, 312f, .5f, 300f, 398f, .66f, 348f, 322f, .6f, 404f, 340f, .86f, 392f, 390f, .74f, 452f, 364f, .66f, 470f, 392f, .5f, 128f, 330f, .44f)
    for (i in spots.indices step 3) at(spots[i], spots[i + 1], 1.25f * spots[i + 2], .8f * spots[i + 2]) {
        if (i % 2 == 0) star(0f, 0f, 1f, butter, i * 31f)
        else shine(0f, 0f, 1.1f, P.icing)
    }
}

private fun RoomPaint.patchwork() {
    val cloths = intArrayOf(rose, butter, sky, sage, lilac, peach)
    val columns = 7
    for (j in 0..3) for (i in -columns..columns step 2) {
        // Every other row starts half a patch later, as bricks do.
        val shift = if (j % 2 == 0) 0f else 1f
        val left = (i - 1 + shift) / columns
        val right = (i + 1 + shift) / columns
        val cloth = cloths[(i + columns + j * 5) / 2 % 6]
        shape(tile(left, right, j / 4f, (j + 1) / 4f), tint(cloth, card, .1f), fade(edge, 120), 1.6f)
        val y = (row(j / 4f) + row((j + 1) / 4f)) / 2
        val x = 300f + (left + right) / 2 * half(y)
        at(x, y, 1.05f, .62f) {
            when ((i + columns + j * 3) / 2 % 4) {
                0 -> heart(0f, 2f, .74f, P.coral)
                1 -> star(0f, 0f, .66f, P.marigold)
                2 -> for (k in 0..4) oval((k % 3 - 1) * 12f + k / 3 * 6f, k / 3 * 14f - 7f, 3f, 3f, card)
                else -> bloom(0f, 0f, .66f)
            }
        }
    }
    val thread = stitch(fade(card, 235), 2.2f)
    for (j in 1..3) c.drawLine(40f, row(j / 4f) + 3.5f, 560f, row(j / 4f) + 3.5f, thread)
}

// -- On a string ------------------------------------------------------------------------------

/** How many different ones of a [LampStyle] take turns on a string. */
internal const val LAMPS = 2

/** One lamp without its light, hanging from the origin. Bulbs are so small that they are painted on the spot. */
internal fun RoomPaint.lampBody(style: LampStyle, kind: Int, on: Boolean) {
    val dull = if (on) 0f else .16f
    dash(0f, 0f, 0f, 7f, fade(ink, 190), 2f)
    when (style) {
        LampStyle.FAIRY_LIGHTS -> Unit
        LampStyle.PAPER_LANTERNS -> {
            if (kind == 0) {
                oval(0f, 20f, 15f, 14f, tint(butter, card, dull), edge, 2f)
                stroke("M-5,7.5 Q-12,20 -5,32.5 M5,7.5 Q12,20 5,32.5 M0,6 V34", fade(edge, 110), 1.5f)
            } else {
                shape("M-9,7 H9 Q15.5,20 9,34 H-9 Q-15.5,20 -9,7Z", tint(rose, card, dull), edge, 2f)
                stroke("M-11.5,15 H11.5 M-12.5,20.5 H12.5 M-11.5,26 H11.5", fade(edge, 110), 1.5f)
            }
            stroke("M-7,14 Q-9,19 -7,24", veil(P.icing, .8f), 2.4f)
            box(-6.5f, 4f, 13f, 4f, 2f, P.caramel, edge, 1.4f)
            box(-5.5f, if (kind == 0) 32f else 33f, 11f, 3.8f, 1.9f, P.caramel, edge, 1.4f)
            dash(0f, 37.5f, 0f, 43f, P.coral, 2.4f)
        }
        LampStyle.STAR_GARLAND -> {
            val color = tint(if (kind == 0) P.lemon else rose, card, dull)
            val size = if (kind == 0) 1.12f else .86f
            at(0f, 7f + 15f * size, size, angle = if (kind == 0) 0f else 180f) {
                // A plump star with straight legs, so it still is one when it's smaller than a fingernail.
                shape(STAR, color, edge, 2.1f / size)
                stroke("M-5,-5 L-1.5,-9.5", veil(P.icing, .9f), 2.6f)
            }
            if (kind == 0) at(0f, 25f) {
                both { oval(4f, -1.4f, 1.3f, 1.8f, ink) }
                stroke("M-2.4,2 Q0,4.6 2.4,2", ink, 1.5f)
            }
        }
        LampStyle.COZY_CANDLES -> {
            stroke("M-9,15 Q-10,5 0,5 Q10,5 9,15", edge, 1.8f)
            box(-11.5f, 15f, 23f, 27f, 7f, veil(tint(P.dew, P.icing, .4f), if (on) .5f else .7f), edge, 2f)
            box(-6f, 29f, 12f, 11f, 2.5f, if (kind == 0) P.milk else rose, fade(edge, 170), 1.3f)
            dash(0f, 29f, 0f, 26.5f, ink, 1.5f)
            box(-10f, 12.5f, 20f, 5f, 2.5f, if (kind == 0) P.toast else P.coral, edge, 1.5f)
            stroke("M-7.5,21 V33", veil(P.icing, .9f), 2.2f)
        }
    }
}

private const val STAR = "M0,-16 L4.6,-6.4 L15.2,-5 L7.4,2.4 L9.4,13 L0,7.8 L-9.4,13 L-7.4,2.4 L-15.2,-5 L-4.6,-6.4Z"

/** Where the light of a lamp comes from, below the string. */
internal fun lampHeart(style: LampStyle) = when (style) {
    LampStyle.FAIRY_LIGHTS -> 6f
    LampStyle.COZY_CANDLES -> 24f
    else -> 20f
}

// -- In the corner ----------------------------------------------------------------------------

/** Whatever stands in the corner comes in up to this many pieces, and each of them can move by itself. */
internal const val PIECES = 3

/** Piece [part] of [toy], standing on the origin. The first one is furthest from whoever looks at it. */
internal fun RoomPaint.toyPiece(toy: RoomToy, part: Int) {
    when (toy) {
        RoomToy.CLASSIC -> Unit
        RoomToy.GAME_NOOK -> if (part == 0) arcade() else if (part == 1) handheld()
        RoomToy.ART_EASEL -> if (part == 0) easel() else if (part == 1) painting() else brushes()
        RoomToy.SNACK_TRAY -> if (part == 0) tray() else if (part == 1) cup() else biscuits()
        RoomToy.TOY_BASKET -> if (part == 0) basketBack() else if (part == 1) treasures() else basket()
        RoomToy.BEANBAG -> if (part == 0) beanbag() else if (part == 1) pillow()
    }
}

/** A cabinet no taller than a toddler, and a cushion to sit on with a stack of cartridges next to it. */
private fun RoomPaint.arcade() {
    block(-56f, -78f, 50f, 78f, 8f, lilac)
    box(-52f, -6f, 42f, 6f, 2f, fade(edge, 90))
    block(-59f, -86f, 56f, 16f, 7f, P.coral)
    heart(-46f, -78f, .34f, P.icing)
    star(-31f, -78.5f, .36f, P.lemon)
    heart(-16f, -78f, .34f, P.icing)
    box(-51f, -66f, 40f, 30f, 6f, P.plum, edge, 2f)
    solid("M-57,-33 H-5 L-1,-22 Q0,-19 -3,-19 H-59 Q-62,-19 -61,-22Z", butter)
    dash(-46f, -26f, -48f, -35f, edge, 3.4f)
    oval(-48.5f, -37f, 4.6f, 4.6f, P.coral, edge, 1.8f)
    oval(-27f, -26.5f, 3.6f, 2.9f, P.grass, edge, 1.5f)
    oval(-16f, -26.5f, 3.6f, 2.9f, P.denim, edge, 1.5f)
    box(-39f, -14f, 16f, 11f, 3f, P.plum, edge, 1.6f)
    box(-33f, -11f, 4f, 5f, 1.5f, P.lemon)
    // The cushion, a little sat upon.
    solid("M5,-15 Q0,-20 6,-20 Q26,-25 45,-20 Q51,-20 47,-15 Q51,-8 48,-2 Q50,3 43,1 Q26,4 8,1 Q1,3 4,-2 Q1,-8 5,-15Z", sage)
    stroke("M10,-15 Q26,-19 42,-15", veil(P.icing, .75f), 2.6f)
    // Three cartridges, none of them put back in its box.
    for (i in 0..2) at(56f + i % 2 * 2f, -5f - i * 9.4f, angle = i * 4f - 4f) {
        block(-10f, -4.4f, 20f, 9f, 2.4f, if (i == 0) P.slate else if (i == 1) sky else rose, 1.8f)
        box(-5.6f, -2f, 11f, 4f, 1.4f, if (i == 1) P.lemon else P.icing)
    }
}

private fun RoomPaint.handheld() = at(25f, -29f, angle = -9f) {
    block(-19f, -11.5f, 38f, 23f, 7f, rose)
    box(-9f, -8f, 18f, 15f, 3f, P.twilight, edge, 1.5f)
    oval(-3.5f, -2f, 2f, 2f, P.lemon)
    box(-6f, 2.5f, 12f, 2.4f, 1f, P.grass)
    dash(-14f, -2.6f, -14f, 2.6f, ink, 2.4f)
    dash(-16.6f, 0f, -11.4f, 0f, ink, 2.4f)
    oval(13f, 2.4f, 1.9f, 1.9f, P.coral)
    oval(15f, -2.6f, 1.9f, 1.9f, P.lemon)
}

private fun RoomPaint.easel() {
    // The leg at the back first.
    dash(-2f, -74f, 9f, -7f, edge, 6.6f)
    dash(-2f, -74f, 9f, -7f, tint(wood, P.crust, .2f), 2.8f)
    for (side in -1..1 step 2) {
        if (candy) dash(-4f + side * 6f, -80f, -4f + side * 31f, -2f, card, 12f)
        dash(-4f + side * 6f, -80f, -4f + side * 31f, -2f, edge, 7.6f)
        dash(-4f + side * 6f, -80f, -4f + side * 31f, -2f, wood, 3.6f)
    }
    // A palette that somebody put down for a moment.
    solid("M-60,-7 Q-60,-14 -46,-14 Q-30,-14 -29,-7 Q-29,-3 -36,-3 Q-41,-3 -42,0 Q-60,2 -60,-7Z", P.toast, 2f)
    for (i in 0..3) oval(-53f + i * 6.4f, -8.4f - (i % 2) * 2, 2.5f, 1.8f, intArrayOf(P.coral, P.lemon, P.grass, P.denim)[i])
}

private fun RoomPaint.painting() {
    block(-36f, -75f, 64f, 50f, 4f, P.milk)
    c.save()
    c.clipRect(-31f, -70f, 23f, -30f)
    box(-31f, -70f, 54f, 40f, 0f, sky)
    oval(8f, -59f, 6.5f, 6.5f, P.lemon)
    oval(-22f, -58f, 7f, 3.4f, P.icing)
    oval(-16f, -60f, 6f, 4f, P.icing)
    shape("M-31,-43 Q-16,-55 0,-44 Q12,-52 23,-46 V-30 H-31Z", P.lime)
    shape("M-31,-36 Q-10,-46 23,-35 V-30 H-31Z", P.grass)
    // Somebody it likes, as well as it can paint them.
    heart(-7f, -47f, .62f, P.coral)
    for (i in 0..2) oval(-24f + i * 17f, -35f + i % 2 * 2f, 2.2f, 2.2f, if (i == 1) P.lemon else P.pink)
    c.restore()
    block(-41f, -28f, 74f, 6f, 3f, wood, 2f)
    block(-10f, -84f, 12f, 12f, 3f, wood, 2f)
}

private fun RoomPaint.brushes() = at(47f, 0f) {
    for (i in 0..2) at((i - 1) * 4f, -17f, angle = (i - 1) * 17f) {
        dash(0f, 0f, 0f, -19f, edge, 4.2f)
        dash(0f, 0f, 0f, -19f, P.caramel, 2f)
        shape("M-3.6,-18 Q-4.6,-26 0,-31 Q4.6,-26 3.6,-18Z", intArrayOf(P.coral, P.marigold, P.denim)[i], edge, 1.5f)
    }
    block(-11f, -21f, 22f, 21f, 5f, butter, 2f)
    box(-10f, -15f, 20f, 5f, 0f, rose)
    stroke("M-7,-9 V-4", veil(P.icing, .9f), 2.2f)
}

/** A breakfast table with short legs. */
private fun RoomPaint.tray() {
    for (side in -1..1 step 2) {
        dash(side * 43f, -27f, side * 49f, -3f, edge, 9f)
        dash(side * 43f, -27f, side * 49f, -3f, wood, 4.6f)
    }
    block(-58f, -36f, 116f, 12f, 6f, wood)
    // A cloth over the edge, cut with the wavy scissors.
    shape("M-27,-35 H27 V-20 Q22.5,-13 18,-20 Q13.5,-13 9,-20 Q4.5,-13 0,-20 Q-4.5,-13 -9,-20 Q-13.5,-13 -18,-20 Q-22.5,-13 -27,-20Z", rose, edge, 2f)
    for (i in 0..2) heart(-17f + i * 17f, -27f, .3f, P.icing)
    // The pot.
    stroke("M-20,-50 Q-8,-50 -11,-64", edge, 8f)
    stroke("M-20,-50 Q-8,-50 -11,-64", sky, 4f)
    stroke("M-49,-62 Q-62,-60 -57,-50 Q-54,-44 -46,-45", edge, 4.6f)
    solid("M-51,-52 Q-51,-69 -34,-69 Q-17,-69 -17,-52 Q-17,-37 -27,-37 H-41 Q-51,-37 -51,-52Z", sky)
    solid("M-45,-66 Q-34,-76 -23,-66 Q-34,-62 -45,-66Z", butter, 2f)
    oval(-34f, -74.5f, 3.6f, 3.4f, P.coral, edge, 1.6f)
    bloom(-34f, -51f, .5f)
    stroke("M-46,-55 Q-45,-62 -40,-64", veil(P.icing, .85f), 2.8f)
    oval(6f, -37f, 17f, 3.6f, P.milk, edge, 1.8f)
    oval(40f, -37f, 16f, 3.6f, sage, edge, 1.8f)
}

private fun RoomPaint.cup() {
    stroke("M14,-54 Q25,-55 23,-48 Q21,-42 13,-43", edge, 4.4f)
    solid("M-7,-57 H17 Q17,-38 9,-38 H1 Q-7,-38 -7,-57Z", butter)
    oval(5f, -57f, 12f, 3.2f, P.crust, edge, 1.8f)
    heart(4f, -48.5f, .36f, P.coral)
}

private fun RoomPaint.biscuits() {
    for (i in 0..2) at(40f + (i % 2) * 3f - 1f, -41f - i * 6.4f, angle = i * 5f - 5f) {
        block(-12f, -3.6f, 24f, 7.4f, 3.6f, P.toast, 1.8f)
        for (k in 0..2) oval(-6f + k * 6f + i, -.4f + k % 2, 1.3f, 1.1f, P.crust)
    }
    at(40f, -64f, .6f, angle = 12f) {
        shape("M0,-5 C-8,-20 -26,-5 0,13 C26,-5 8,-20 0,-5Z", P.caramel, edge, 3f)
        shape("M0,-3 C-5,-13 -17,-4 0,8 C17,-4 5,-13 0,-3Z", P.pink)
    }
}

private fun RoomPaint.basketBack() {
    oval(0f, -38f, 46f, 9f, tint(P.crust, ink, .25f), edge, fine)
}

private fun RoomPaint.treasures() {
    at(20f, -58f, angle = 14f) {
        block(-14f, -14f, 28f, 28f, 6f, sky)
        star(0f, 0f, .72f, P.lemon)
    }
    // Yarn, with the end of it already on its way somewhere.
    if (candy) oval(-22f, -53f, 20f, 20f, 0, card, fine + 5)
    oval(-22f, -53f, 20f, 20f, rose, edge, fine)
    stroke("M-36,-62 Q-22,-58 -10,-68 M-41,-54 Q-22,-48 -4,-60 M-39,-45 Q-20,-38 -3,-50 M-30,-71 Q-26,-54 -32,-37", tint(rose, P.berry, .42f), 2.2f)
}

/** The duck looks over the rim. It is the one piece that can't keep still. */
internal fun RoomPaint.stowaway(blink: Boolean) {
    oval(0f, 0f, 14f, 13f, P.lemon, edge, fine)
    shape("M12,-2 Q21,-3 22,1 Q18,6 11,4Z", P.apricot, edge, 1.7f)
    if (blink) stroke("M1.6,-3.4 Q4,-1.6 6.4,-3.4", ink, 1.8f)
    else {
        oval(4f, -4f, 2.3f, 2.9f, ink)
        oval(4.8f, -5f, .9f, 1.1f, P.icing)
    }
    oval(2f, 3f, 2.9f, 1.8f, P.pink)
    dash(-2f, -12.5f, -4f, -17f, edge, 1.9f)
    dash(0f, -12.8f, 2f, -17f, edge, 1.9f)
}

private fun RoomPaint.basket() {
    val rows = intArrayOf(P.toast, tint(P.toast, P.caramel, .5f))
    if (candy) shape(BASKET, 0, card, fine + 5)
    shape(BASKET, P.toast, edge, fine)
    c.save()
    c.clipPath(outline(BASKET))
    // Over one and under the next.
    for (j in 0..3) for (i in -5..5) {
        val y = -35f + j * 9.6f
        oval(i * 10f + j % 2 * 5f, y + 4f, 6f, 4.6f, rows[(i + 6 + j) % 2], fade(P.crust, 150), 1.3f)
    }
    c.restore()
    shape(BASKET, 0, edge, fine)
    stroke("M-47,-38 Q0,-24 47,-38", edge, 9.6f)
    stroke("M-47,-38 Q0,-24 47,-38", P.caramel, 5.4f)
    stroke("M-40,-35.5 L-36,-32 M-28,-33 L-24,-29.6 M-15,-31 L-11,-27.8 M-2,-30.6 L2,-27.6 M11,-31.6 L15,-28.6 M24,-33.6 L28,-30.8 M36,-36 L40,-33.4", fade(P.crust, 190), 1.7f)
    at(0f, -18f) {
        both { shape("M0,0 Q10,-11 17,-6 Q20,0 16,5 Q9,9 0,0Z", P.coral, edge, 1.9f) }
        oval(0f, 0f, 4.4f, 4.4f, butter, edge, 1.8f)
    }
}

private const val BASKET = "M-45,-37 Q0,-23 45,-37 L38,-6 Q36,0 29,1 Q0,4 -29,1 Q-36,0 -38,-6Z"
private const val BAG = "M-57,-12 C-63,-32 -53,-52 -39,-66 C-28,-77 -8,-76 2,-61 C10,-49 24,-44 39,-39 C57,-33 64,-19 56,-8 C50,5 -50,5 -57,-12Z"

/** High at the back and low in front, the way it looks when somebody has just got up. */
private fun RoomPaint.beanbag() {
    val cloth = tint(lilac, P.denim, .18f)
    val shade = fade(P.twilight, 56)
    // The tuft it was sewn shut with.
    solid("M-30,-69 Q-39,-82 -29,-83 Q-24,-90 -18,-83 Q-8,-83 -16,-70Z", tint(cloth, P.icing, .3f), 2f)
    solid(BAG, cloth, max(fine, w))
    c.save()
    c.clipPath(outline(BAG))
    // Everything that leans on the floor is in its own shade, and the seat is lighter than what's under it.
    shape("M-64,-8 C-30,8 30,8 64,-10 V10 H-64Z", shade)
    shape("M-8,-66 C2,-40 24,-36 62,-34 C50,-20 14,-16 -6,-30 C-20,-40 -20,-58 -8,-66Z", fade(P.icing, 84))
    c.restore()
    stroke("M-23,-72 C-52,-46 -49,-20 -39,-4 M-23,-72 C-24,-40 -16,-26 2,-21 C12,-16 15,-8 15,-.5", fade(P.twilight, 120), 2f)
    c.drawPath(outline("M-27,-64 C-46,-42 -43,-18 -34,-4 M-19,-62 C-19,-40 -12,-31 5,-26 C16,-21 20,-10 20,-2"), stitch(fade(P.icing, 220), 1.8f))
    at(-16f, -17f, .98f, angle = -8f) {
        shape(STAR, P.lemon, edge, 2.1f)
        c.drawPath(outline("M0,-10.5 L3,-4 L10,-3 L4.8,1.8 L6.2,8.6 L0,5 L-6.2,8.6 L-4.8,1.8 L-10,-3 L-3,-4Z"), stitch(P.marigold, 1.5f))
    }
    star(-46f, -36f, .32f, P.icing, 12f)
    star(36f, -15f, .3f, P.icing, 50f)
    star(-34f, -55f, .26f, P.icing, 30f)
    stroke("M-50,-38 Q-48,-50 -39,-58", veil(P.icing, .7f), 3.6f)
}

/** One that is small enough to hug. */
private fun RoomPaint.pillow() = at(33f, -45f, angle = -13f) {
    solid("M-15,-13 Q0,-10 15,-13 Q12,0 15,12 Q0,9 -15,12 Q-12,0 -15,-13Z", P.pink, 2f)
    heart(0f, 0f, .5f, P.icing)
}
