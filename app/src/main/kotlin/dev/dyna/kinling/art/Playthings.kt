package dev.dyna.kinling.art

import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

// Everything a kid can get its paws on. Small things are drawn around their own middle, and [Rig.work] says how far along
// whatever is being done with them is.

/** Wherever it belongs: in paws, in the air, or on the floor. */
internal fun KidPainter.prop() {
    when (r.prop) {
        // They come and go right there, each around the place where it touches it.
        Prop.BLOCKS -> if (r.propSize > .03f) onFloor { at(SpeciesMotion.TOWER, 288f, r.propSize) { at(-SpeciesMotion.TOWER, -288f) { blocks() } } }
        Prop.YARN -> if (r.propSize > .03f) onFloor { at(r.propX, 299f, r.propSize) { yarn() } }
        else -> if (r.propSize > .03f) at(r.propX, neck + r.propY, r.propSize, angle = r.propTurn) { held() }
    }
}

/** What stays where it is when whoever plays with it sits down, or turns over on the way up to its perch. */
private inline fun KidPainter.onFloor(draw: () -> Unit) {
    if (r.roll == 0f) {
        at(0f, -drop) { draw() }
        return
    }
    at(0f, 304f - drop, angle = -r.lean) {
        at(0f, KidPainter.MIDDLE - 304f, angle = -r.roll) { at(0f, r.lift / r.tall - KidPainter.MIDDLE) { draw() } }
    }
}

/** The thing itself. */
internal fun KidPainter.held() {
    when (r.prop) {
        Prop.CONSOLE -> console()
        Prop.BOOK -> book()
        Prop.PAD -> pad()
        Prop.HEART -> heart(0f, 0f, 2.25f, P.coral, border = rim)
        Prop.PEBBLE -> {
            shape("M-18,2 C-20,-12 -6,-16 6,-14 C18,-12 22,0 17,8 C10,16 -15,15 -18,2Z", tint(P.slate, P.dew, .45f), rim, 3f)
            stroke("M-10,-4 Q-6,-9 2,-9", fade(P.icing, 210), 3.4f)
            oval(7f, 4f, 2f, 1.6f, fade(P.slate, 150))
        }
        Prop.BALL -> ball()
        Prop.DUCKY -> ducky()
        Prop.FLUTTER -> flutterby()
        Prop.LEAF -> at(0f, 16f, 1.25f) { leaf(0f, 0f, 1f, 0f, P.lime, P.moss) }
        Prop.BUG -> bug()
        Prop.HONEY -> honey()
        Prop.NONE, Prop.BLOCKS, Prop.YARN -> Unit
        else -> bitten()
    }
}

// -- Screens and paper ------------------------------------------------------------------------

private fun KidPainter.console() {
    // It lights up whoever looks into it.
    oval(0f, -24f, 74f, 62f, P.icing, shader = glow)
    box(-51f, -29f, 102f, 59f, 21f, lilac, rim)
    stroke("M-39,-23 Q-30,-26 -18,-26", fade(P.icing, 190), 4f)
    box(-28f, -22f, 56f, 41f, 7f, P.night, rim, 2.6f)
    c.save()
    c.clipRect(-26f, -20f, 26f, 17f)
    oval(0f, 22f, 44f, 20f, fade(P.lake, 130))
    // A very small hero, a long way from home, and everything in its way.
    val go = r.work * 3 + r.round * 3
    val over = frac(go * 2)
    val hop = hump(over, .28f, .82f)
    for (i in 0..2) {
        val x = 38f - frac(go * .5f + i * .34f) * 78f
        box(x, -15f + 5f * (i % 2), 10f, 3f, 1.5f, fade(P.icing, 120))
    }
    for (i in 0..1) {
        val x = -11f + (1 - over) * 30f - 16f + i * 30f
        box(x, 5f, 7f, 6f, 1f, if (i == 0) P.coral else P.marigold)
    }
    box(-27f, 11f, 54f, 7f, 0f, P.grass)
    val y = 3f - 13f * hop
    box(-16f, y, 8f, 8f, 1.5f, P.lemon)
    box(-11.5f, y + 2f, 2f, 2.4f, 0f, P.eyeliner)
    if (r.work in .84f..0.99f) for (i in -1..1) star(i * 15f + 2f, -6f + abs(i) * 4f, .42f, P.lemon, i * 10f)
    c.restore()
    box(-43f, -3f, 12f, 4f, 1.6f, P.eyeliner)
    box(-39f, -7f, 4f, 12f, 1.6f, P.eyeliner)
    val press = sin(t * 11f) > 0f
    oval(37f, if (press) -1.4f else -2.6f, 4.4f, 4.4f, P.coral, rim, 1.8f)
    oval(43f, 7f, 3.6f, 3.6f, P.lemon, rim, 1.8f)
}

private const val PAGE = "M0,-27 Q26,-41 54,-33 V23 Q26,16 0,31Z"

private fun KidPainter.book() {
    shape("M0,-25 Q28,-39 60,-32 V30 Q28,23 0,38 Q-28,23 -60,30 V-32 Q-28,-39 0,-25Z", P.coral, rim)
    both { shape(PAGE, P.icing, rim, 2.4f) }
    val now = r.round % 3
    page(-1, now * 2)
    val turn = r.work
    if (turn <= 0f || turn >= 1f) {
        page(1, if (turn >= 1f) (now * 2 + 3) % 6 else now * 2 + 1)
        if (turn >= 1f) page(-1, (now * 2 + 2) % 6)
    } else {
        page(1, (now * 2 + 3) % 6)
        // Up on its edge, and down on the other side.
        val k = cos(PI.toFloat() * turn)
        val up = sin(PI.toFloat() * turn)
        at(0f, 0f, if (abs(k) < .04f) .04f else k, 1f) {
            c.save()
            c.skew(0f, -.34f * up * sign(k))
            shape(PAGE, tint(P.icing, P.milk, up), rim, 2.4f)
            c.restore()
        }
    }
    stroke("M0,-26 V31", fade(P.crust, 110), 2.4f)
    stroke("M-4,-25 Q-14,-31 -24,-33 M4,-25 Q14,-31 24,-33", fade(P.icing, 220), 2f)
}

/** Six pictures, none of which needs any words. */
private fun KidPainter.page(side: Int, which: Int) = at(side * 29f, -7f) {
    when (which) {
        0 -> {
            oval(9f, -11f, 8f, 8f, P.marigold)
            shape("M-20,18 Q-12,-3 0,5 Q9,-5 20,13 V20 Q0,16 -20,24Z", P.grass)
        }
        1 -> {
            heart(0f, -3f, .95f, P.coral)
            stroke("M-15,17 H13 M-15,24 H4", fade(P.slate, 150), 3f)
        }
        2 -> {
            oval(0f, -1f, 20f, 18f, P.twilight)
            star(-6f, -6f, .4f)
            star(8f, 2f, .5f)
            stroke("M-15,23 H13", fade(P.slate, 150), 3f)
        }
        3 -> {
            shape("M-15,2 H15 L9,13 H-9Z", P.caramel, rim, 2f)
            shape("M-1,0 V-20 L13,-2Z", P.icing, rim, 2f)
            stroke("M-19,18 Q-12,13 -6,18 Q0,23 6,18 Q12,13 19,18", P.lake, 3f)
        }
        4 -> {
            daisy(-6f, -6f, .8f, rose)
            stroke("M-6,4 V21 M-6,14 Q4,13 7,6", P.moss, 3f)
        }
        else -> {
            shape("M-15,20 V0 L0,-15 L15,0 V20Z", P.apricot, rim, 2f)
            box(-5f, 6f, 10f, 14f, 3f, P.crust)
        }
    }
}

private fun KidPainter.pad() {
    at(2f, 3f) { box(-47f, -33f, 94f, 69f, 7f, P.caramel, rim) }
    box(-47f, -35f, 92f, 67f, 5f, P.icing, rim, 2.6f)
    for (i in -3..3) dash(i * 12.5f, -39f, i * 12.5f, -31f, P.slate, 3f)
    val k = r.work
    // The sun, its rays, a stem, and a flower on it.
    if (k > 0f) arc(-14f, -4f, 9f, 9f, 0f, 360f * (k / .34f).coerceAtMost(1f), P.marigold, 5f)
    if (k > .34f) {
        val rays = (((k - .34f) / .22f) * 8).toInt().coerceAtMost(8)
        for (i in 0 until rays) {
            val a = i * TAU / 8
            dash(-14f + 14f * cos(a), -4f + 14f * sin(a), -14f + 19f * cos(a), -4f + 19f * sin(a), P.apricot, 3.6f)
        }
    }
    if (k > .56f) dash(17f, 18f, 17f, mix(18f, 0f, ((k - .56f) / .22f).coerceAtMost(1f)), P.grass, 4.4f)
    if (k > .78f) arc(17f, -7f, 8f, 8f, 0f, 360f * ((k - .78f) / .22f).coerceAtMost(1f), P.coral, 5f)
    if (k >= 1f) return
    val crayon = if (k < .34f) P.marigold else if (k < .56f) P.apricot else if (k < .78f) P.grass else P.coral
    at(SpeciesMotion.crayonX(k), SpeciesMotion.crayonY(k), angle = -70f + 5f * sin(t * 17f)) {
        shape("M0,0 L-4.6,9 H4.6Z", crayon, rim, 2f)
        box(-5.6f, 9f, 11.2f, 32f, 3f, crayon, rim, 2.4f)
        box(-5.6f, 14f, 11.2f, 6f, 0f, fade(P.icing, 170))
    }
}

// -- Toys -------------------------------------------------------------------------------------

private fun KidPainter.ball() {
    oval(0f, 0f, 25f, 25f, P.icing, rim)
    c.save()
    c.clipPath(outline("M-24,0 A24,24 0 1,0 24,0 A24,24 0 1,0 -24,0Z"))
    shape("M-4,-28 Q-16,0 -6,28 H-30 V-28Z", P.coral)
    shape("M6,-28 Q18,0 8,28 H32 V-28Z", P.lake)
    c.restore()
    oval(1f, -14f, 6f, 5f, P.lemon, rim, 2f)
    oval(0f, 0f, 25f, 25f, 0, rim)
    stroke("M-15,-8 Q-12,-15 -6,-18", fade(P.icing, 220), 4f)
}

/** Drawn from where it lies on the floor, so that all of it, thread and all, is as large as [Rig.propSize] says. */
private fun KidPainter.yarn() {
    val x = r.propX
    // The loose end remembers where it has been.
    joint.rewind()
    joint.moveTo(0f, 0f)
    joint.quadTo(-.6f * x, 15f, -34f - x, 1f)
    joint.quadTo(-72f - x, -11f, -92f - x, 4f)
    stroke(joint, rim, 6.4f)
    stroke(joint, P.coral, 3f)
    at(0f, -20f) {
        at(0f, 0f, angle = r.propTurn) {
            oval(0f, 0f, 25f, 25f, P.coral, rim)
            stroke("M-20,-9 Q0,-22 20,-8 M-23,2 Q0,-12 23,4 M-19,13 Q-2,0 16,16", P.berry, 3f)
            stroke("M-9,-21 Q-18,2 -5,22 M5,-23 Q14,0 7,23", fade(P.icing, 150), 2.8f)
        }
        stroke("M-16,-9 Q-12,-16 -5,-18", fade(P.icing, 200), 3.6f)
    }
}

private const val BLOCK = 31f

private fun KidPainter.block(x: Float, y: Float, turn: Float, which: Int) = at(x, y, angle = turn) {
    box(-BLOCK / 2, -BLOCK / 2, BLOCK, BLOCK, 6f, if (which == 0) butter else if (which == 1) sky else rose, rim, 3f)
    box(-9.5f, -9.5f, 19f, 19f, 4f, fade(P.icing, 130))
    when (which) {
        0 -> heart(0f, 1f, .52f, P.coral)
        1 -> star(0f, 0f, .52f, P.marigold)
        else -> leaf(0f, 8f, .42f, 0f, P.grass)
    }
}

/** One on two. Then none on any, and back where they came from, or there'd be nothing to do next time. */
private fun KidPainter.blocks() {
    val u = r.work
    val tower = SpeciesMotion.TOWER
    val fall = ease((u - .72f) / .14f)
    val bounce = abs(sin(PI.toFloat() * ((u - .72f) / .2f).coerceIn(0f, 1f) * 2)) * (1 - ((u - .72f) / .22f).coerceIn(0f, 1f))
    val home = ease((u - .93f) / .07f)
    val hop = 16f * hump(u, .93f, 1f)
    val away = fall * (1 - home)
    val wobble = 2.6f * sin(u * 90f) * hump(u, .46f, .73f)
    // Floor, first floor, and the one that was too many.
    block(tower - 7f * away, 288f - 4f * bounce - .4f * hop, -11f * away, 0)
    block(tower + 27f * away + .5f * wobble, mix(257f, 288f, fall * (1 - home)) - 17f * bounce - hop, 90f * fall * (1 - home) + wobble, 1)
    val x = SpeciesMotion.blockX(u)
    val y = SpeciesMotion.blockY(u)
    block(
        if (u < .72f) x + wobble else mix(mix(tower, 50f, fall), 46f, home),
        (if (u < .72f) y else mix(SpeciesMotion.blockY(.7f), 288f, fall * fall)) - 28f * bounce - .6f * hop,
        if (u < .72f) 7f * hump(u, .1f, .44f) + 1.6f * wobble else mix(-180f * fall, -180f, home),
        2,
    )
}

private fun KidPainter.ducky() {
    val squash = r.work
    at(0f, 20f, 1f + .15f * squash, 1f - .2f * squash) { at(0f, -20f) {
        shape("M-30,-1 Q-31,-10 -23,-9 Q-14,1 -2,-3 Q-12,-24 4,-32 Q22,-37 26,-20 Q28,-9 20,-3 Q34,5 27,18 Q20,25 0,24 Q-27,24 -30,-1Z", P.lemon, rim)
        shape("M-10,6 Q0,0 9,6 Q7,17 -3,16 Q-11,14 -10,6Z", P.marigold)
        shape("M24,-22 Q35,-23 37,-17 Q33,-12 24,-14Z", P.apricot, rim, 2.4f)
        oval(14f, -21f, 3f, 3.6f, P.eyeliner)
        oval(13f, -22.5f, 1.2f, 1.2f, P.icing)
        stroke("M2,-22 Q4,-28 9,-29", fade(P.icing, 220), 3f)
    } }
    if (squash > .1f) stroke("M44,-22 L52,-26 M45,-15 H54 M43,-8 L51,-4", fade(P.marigold, 220), 3.2f)
}

private fun KidPainter.flutterby() {
    val beat = .28f + .72f * abs(sin(t * 11f))
    for (side in -1..1 step 2) at(0f, 0f, side * beat, 1f) {
        shape("M2,-1 C6,-25 28,-27 29,-12 C29,-3 15,1 2,1Z", P.lilac, rim, 2.6f)
        shape("M2,1 C14,1 24,6 21,15 C17,23 5,15 2,3Z", P.pink, rim, 2.6f)
        oval(19f, -13f, 4.4f, 4f, P.icing)
    }
    dash(0f, -7f, 0f, 9f, P.plum, 5f)
    stroke("M-1,-8 Q-4,-15 -8,-16 M1,-8 Q4,-15 8,-16", P.plum, 2f)
}

// -- Snacks -----------------------------------------------------------------------------------

/** Food with the top missing, as far down as [Rig.work] says. What is left at the end is what nobody eats. */
private fun KidPainter.bitten() {
    val bites = (r.work * 4 + .01f).toInt().coerceIn(0, 4)
    val high = r.prop.high
    val line = mix(-high, high * .72f, bites / 4f)
    // Whatever nobody eats. Only a little of it sticks out, or it would be up its owner's nose with every bite.
    c.save()
    c.clipRect(-40f, line - 11f, 40f, 60f)
    when (r.prop) {
        Prop.APPLE -> if (bites > 1) {
            shape("M-7,-17 Q0,-12 7,-17 Q2,0 7,17 Q0,20 -7,17 Q-2,0 -7,-17Z", P.milk, rim, 2.6f)
            oval(0f, 1f, 1.8f, 3f, P.crust)
            dash(0f, -16f, 2f, -24f, P.crust, 3f)
        }
        Prop.FISH -> if (bites > 0) {
            dash(0f, -26f, 0f, 20f, P.icing, 4f)
            for (i in 0..3) dash(-8f + i, -16f + i * 9f, 8f - i, -16f + i * 9f, P.icing, 3f)
        }
        else -> Unit
    }
    c.restore()
    c.save()
    if (bites > 0) bite(line)
    when (r.prop) {
        Prop.BAMBOO -> {
            leaf(5f, -6f, .84f, 64f, P.grass, P.moss)
            leaf(-5f, 14f, .72f, -60f, P.lime, P.moss)
            box(-8f, -46f, 16f, 30f, 5f, P.lime, rim, 3f)
            box(-8f, -17f, 16f, 30f, 5f, P.lime, rim, 3f)
            box(-8f, 12f, 16f, 30f, 5f, P.lime, rim, 3f)
            stroke("M-3,-40 V-24 M-3,-11 V5 M-3,18 V34", fade(P.icing, 190), 3f)
        }
        Prop.APPLE -> {
            shape("M0,-14 C-10,-23 -25,-14 -23,2 C-21,18 -9,24 0,19 C9,24 21,18 23,2 C25,-14 10,-23 0,-14Z", P.coral, rim)
            stroke("M-14,-3 Q-13,-11 -7,-12", fade(P.icing, 210), 4f)
            dash(0f, -14f, 2f, -24f, P.crust, 3.4f)
            leaf(3f, -19f, .4f, 62f, P.grass, P.moss)
        }
        Prop.BERRY, Prop.SUNBERRY -> {
            val sun = r.prop == Prop.SUNBERRY
            val skin = if (sun) P.marigold else P.berry
            oval(0f, 2f, 21f, 21f, skin, rim)
            if (sun) stroke("M-8,-16 Q-15,2 -7,20 M8,-16 Q15,2 7,20 M0,-18 V22", fade(P.lemon, 200), 3f)
            else for (i in 0..5) oval(-10f + i % 3 * 10f, -4f + i / 3 * 11f, 1.7f, 2.2f, fade(P.icing, 170))
            stroke("M-13,-3 Q-11,-10 -5,-13", fade(P.icing, 210), 3.6f)
            for (i in -1..1) leaf(0f, -16f, .36f, i * 62f, P.grass, P.moss)
        }
        Prop.CARROT -> {
            // Point first, and the salad last.
            for (i in -1..1) leaf(0f, 20f, .62f, 180f + i * 34f, P.grass, P.moss)
            shape("M0,-42 Q7,-40 10,-18 Q17,8 12,20 Q0,29 -12,20 Q-17,8 -10,-18 Q-7,-40 0,-42Z", P.apricot, rim)
            stroke("M-8,-12 H0 M3,-1 H11 M-12,9 H-3", P.rust, 2.8f)
        }
        Prop.FISH -> {
            shape("M0,18 L-15,37 Q0,30 15,37Z", P.lake, rim)
            shape("M0,-38 C17,-25 19,4 0,24 C-19,4 -17,-25 0,-38Z", tint(P.lake, P.dew, .5f), rim)
            oval(-5f, -22f, 2.6f, 3f, P.eyeliner)
            stroke("M-8,-8 Q0,-3 8,-8 M-8,2 Q0,7 8,2", fade(P.slate, 180), 2.6f)
        }
        else -> {
            shape("M-9,-12 C-25,-16 -19,-35 -6,-28 Q0,-24 6,-28 C19,-35 25,-16 9,-12 V12 C25,16 19,35 6,28 Q0,24 -6,28 C-19,35 -25,16 -9,12Z", P.toast, rim)
            for (i in 0..2) oval(-2f + i % 2 * 5f, -9f + i * 9f, 2f, 2f, fade(P.crust, 170))
        }
    }
    c.restore()
}

/** Cuts away everything above [y], with a few teeth in the edge. */
private fun KidPainter.bite(y: Float) {
    c.translate(0f, y)
    c.clipOutPath(outline("M-60,-90 H60 V-3 Q20,-3 18,-4 Q12,7 5,0 Q-2,9 -9,0 Q-15,6 -20,-4 Q-24,-3 -60,-3Z"))
    c.translate(0f, -y)
}

private fun KidPainter.bug() {
    val beat = sin(t * 46f)
    for (side in -1..1 step 2) at(side * 2f, -3f, side.toFloat(), 1f, side * (-16f + 15f * beat)) {
        shape("M0,0 Q6,-17 17,-15 Q23,-5 0,2Z", fade(P.icing, 215), rim, 2f)
    }
    oval(0f, 2f, 9.5f, 8f, P.marigold, rim, 2.6f)
    oval(4.5f, -2.5f, 1.7f, 2f, P.eyeliner)
    oval(-4.5f, -2.5f, 1.7f, 2f, P.eyeliner)
    stroke("M-3,2 Q0,5 3,2", P.eyeliner, 1.8f)
}

private fun KidPainter.honey() {
    shape("M-21,-16 C-36,-2 -31,26 -17,27 H17 C31,26 36,-2 21,-16Z", P.marigold, rim)
    box(-23f, -25f, 46f, 12f, 6f, P.toast, rim)
    shape("M-14,-18 H15 Q17,-5 10,-5 Q7,-5 7,-10 Q5,2 0,2 Q-5,2 -5,-9 Q-8,-5 -11,-9Z", P.lemon)
    heart(0f, 12f, .68f, P.coral)
    stroke("M-22,2 Q-23,-6 -18,-10", fade(P.icing, 190), 4f)
}

// -- Underneath -------------------------------------------------------------------------------

internal fun KidPainter.ground() {
    val k = r.grounded.coerceIn(0f, 1f)
    if (k <= .02f) return
    when (r.ground) {
        Ground.CUSHION -> at(0f, 302f, k) {
            val wide = if (upright) .78f else 1f
            at(0f, 0f, wide, 1f) {
                shape("M-152,-6 Q-160,-19 -140,-17 Q0,-31 140,-17 Q160,-19 152,-6 Q160,11 142,11 Q0,22 -142,11 Q-160,11 -152,-6Z", rose, rim)
                stroke("M-138,-4 Q0,11 138,-4", fade(P.icing, 130), 4f)
            }
        }
        Ground.LILY -> at(0f, 304f, k) {
            shape("M12,-15 C70,-19 122,-12 122,1 C122,17 60,21 0,21 C-70,21 -124,15 -124,0 C-124,-13 -70,-18 -16,-16 L-6,-3Z", P.grass, rim)
            stroke("M-4,2 L-92,2 M-2,4 L-44,15 M2,4 L46,14 M6,1 L96,2", fade(P.moss, 120), 3f)
            at(104f, -7f, .9f) { daisy(0f, 0f, .9f, P.pink) }
        }
        Ground.RIPPLES -> at(0f, 302f, k) {
            oval(8f, 0f, 156f, 20f, fade(P.lake, 150), fade(P.lake, 220), 3f)
            oval(8f, -3f, 142f, 14f, fade(P.dew, 190))
            for (i in 0..1) {
                val u = frac(t * .32f + i * .5f)
                oval(8f, -2f, 96f + 48f * u, 8f + 7f * u, 0, veil(P.icing, .8f * hump(u, -.15f, 1f)), 3.4f)
            }
        }
        Ground.PERCH -> at(0f, 0f, 1f, 1f) {
            val top = rope
            // Let down from above for whoever needs it.
            val y = mix(top - 12f, 304f - 2 * (304f - KidPainter.MIDDLE) - SpeciesMotion.HANG + 5f, ease(k))
            for (i in -1..1 step 2) {
                dash(i * 62f, top, i * 62f, y, rim, 6.4f)
                dash(i * 62f, top, i * 62f, y, P.toast, 2.6f)
            }
            box(-82f, y - 7f, 164f, 14f, 7f, P.caramel, rim)
            stroke("M-54,-1 Q-30,-4 -8,0 M22,2 Q40,-2 58,1", 0f, y, fade(P.crust, 150), 2.2f)
            for (i in -1..1 step 2) box(i * 62f - 6f, y - 9f, 12f, 18f, 5f, P.toast, rim, 2.6f)
            leaf(76f, y - 5f, .5f, 44f, P.grass, P.moss)
        }
        Ground.NONE -> Unit
    }
}

// -- In the air -------------------------------------------------------------------------------

/** Everything that says how it's going. Dust stays behind whoever made it, the rest is in front. */
internal fun KidPainter.fizz(behind: Boolean) {
    val k = r.fizzes.coerceIn(0f, 1f)
    if (k <= .03f || r.fizz == Fizz.NONE || behind != (r.fizz == Fizz.DUST)) return
    // It stays with a head that turns over, all the way there and back.
    val over = r.over
    val low = r.form != Form.UPRIGHT
    val face = if (kid.stage == Stage.egg) 156f else if (low) 226f else mix(traits.chin + drop, 2 * KidPainter.MIDDLE - traits.chin, over)
    val near = r.near
    val side = if (low) -48f * near else 0f
    when (r.fizz) {
        Fizz.PIXELS -> for (i in 0..5) {
            val u = frac(t * .55f + i * .37f)
            val x = (if (i % 2 == 0) 1f else -1f) * (74f + 19f * (i / 2) + 9f * u) * near
            val s = (7f + 3f * (i % 3)) * k * hump(u, -.1f, 1.05f)
            val y = mix(neck + drop + 30f, 150f, over) - 76f * u
            if (s > 2.4f) box(x - s, y - s, 2 * s, 2 * s, 1.4f, if (i % 3 == 0) P.lemon else if (i % 3 == 1) P.dew else P.pink, rim, 2f)
        }
        Fizz.NOTES -> for (i in 0..2) {
            val u = frac(t * .24f + i / 3f)
            val s = k * .95f * min(1f, 5 * u) * min(1f, 4 * (1 - u))
            val way = if (i % 2 == 0) 1f else -1f
            note(side + near * way * (104f + 13f * sin(t * 1.9f + i * 2f)), face + 6f - 104f * u, s, 13f * sin(t * 2.3f + i), i)
        }
        Fizz.CRUMBS -> for (i in 0..4) {
            val u = frac(t * 1.5f + i * .21f)
            val s = (2f + i % 3) * k * (1 - .5f * u)
            oval((i - 2) * (7f + 11f * u), face + (1 - 2 * over) * 46f * traits.scale + 74f * u * u, s, s * .8f, if (r.prop == Prop.BAMBOO) P.grass else if (r.prop == Prop.CARROT) P.apricot else P.toast, fade(rim, 130), 1.2f)
        }
        Fizz.DUST -> for (i in 0..6) {
            val u = frac(t * .9f + i * .31f)
            val way = (i - 3) / 3f
            val s = (18f + 6f * (i % 3)) * k * (.5f + .65f * u)
            val color = if (i % 3 == 0) P.pink else if (i % 3 == 1) P.lilac else butter
            val y = 296f + r.lift - (14f + 9f * (i % 2)) * u - s * .4f
            val x = near * way * (80f + 32f * u)
            val thin = (1 - u * u) * k
            oval(x - s * .6f, y + s * .2f, s * .8f, s * .66f, veil(color, .8f * thin))
            oval(x + s * .6f, y + s * .15f, s * .9f, s * .7f, veil(color, .8f * thin))
            oval(x, y - s * .25f, s, s * .84f, veil(tint(color, P.icing, .35f), .92f * thin))
        }
        Fizz.HEARTS -> for (i in 0..2) {
            val u = frac(t * .42f + i / 3f)
            val way = if (i % 2 == 0) 1f else -1f
            val s = k * (.72f + .2f * i) * min(1f, 5 * u) * min(1f, 4 * (1 - u))
            if (s > .04f) heart(side + near * way * (98f + 9f * sin(t * 2f + i)), face + 12f - 88f * u, s, if (i == 1) P.pink else P.coral, way * 14f)
        }
        Fizz.STARS -> for (i in 0..3) {
            val a = t * 2.6f + i * TAU / 4
            val s = k * (.68f + .2f * sin(a))
            star(side + near * 108f * cos(a), face - 88f * traits.scale + 13f * sin(a), s, P.lemon, 24f * cos(a), P.marigold)
        }
        Fizz.DROPS -> for (i in 0..5) {
            val u = frac(t * .95f + i * .29f)
            val way = (i - 2.5f) / 2.5f
            val s = (.7f + .25f * (i % 2)) * k * (1 - .3f * u)
            at(near * way * (74f + 58f * u), 262f - 92f * sin(PI.toFloat() * u) + 20f * u, s, angle = way * 30f * (1 - 2 * u)) {
                shape("M0,-12 Q10,1 7,7 Q0,14 -7,7 Q-10,1 0,-12Z", P.dew, P.lake, 2f)
            }
        }
        Fizz.SNORES -> when {
            r.form == Form.RECLINE -> zeds(18f, 178f, k)
            low -> zeds(if (animal == Species.bunny || animal == Species.bear) 52f else 46f, 184f, k)
            else -> zeds(mix(104f, 88f, over), mix(traits.chin + drop - 12f, 206f, over), k * mix(1f, .9f, over))
        }
        Fizz.SPARKS -> for (i in 0..4) {
            val u = frac(t * .8f + i * .23f)
            val a = i * 1.26f + .5f
            shine(side + near * 122f * cos(a), face - 8f + 74f * sin(a), k * (.5f + .3f * (i % 2)) * hump(u, 0f, 1f) * 1.4f, if (i % 2 == 0) P.marigold else P.icing)
        }
        Fizz.NONE -> Unit
    }
}

private fun KidPainter.note(x: Float, y: Float, s: Float, turn: Float, which: Int) {
    if (s <= .04f) return
    val color = if (p.isDark) (if (which == 1) P.pink else P.dew) else if (which == 1) P.berry else P.denim
    at(x, y, s, angle = turn) {
        oval(-4f, 11f, 6.5f, 5f, color)
        if (which == 1) {
            stroke("M2,10 V-13 Q11,-11 12,-2", color, 3.6f)
        } else {
            oval(13f, 8f, 6.5f, 5f, color)
            stroke("M2,10 V-12 L19,-15 V7 M2,-7 L19,-10", color, 3.6f)
        }
    }
}
