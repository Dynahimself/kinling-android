package dev.dyna.kinling.art

import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

// -- bat --------------------------------------------------------------------------------------

/** The right one. Whoever draws the left one mirrors it. */
internal fun KidPainter.batEar(ear: Float) {
    at(62f, -38f, .96f, .93f, 21f + ear) {
        shape(
            "M-44,10 C-60,-22 -44,-84 -4,-90 C10,-92 22,-87 27,-77 Q42,-74 42,-59 Q56,-51 52,-36 Q61,-23 51,-11 Q55,4 36,20Z",
            face,
            rim,
            shader = traits.fur,
        )
        if (!away) {
            shape(
                "M-28,4 C-41,-22 -29,-66 -3,-73 C8,-75 17,-67 21,-57 Q33,-51 31,-39 Q41,-29 34,-17 Q36,-3 24,10Z",
                traits.lining,
            )
            // Soft ridges, the way real bat ears fold.
            stroke("M-25,-20 Q2,-29 29,-17 M-23,-37 Q2,-46 25,-35 M-15,-54 Q2,-61 15,-53", traits.crease, 3.2f)
        }
        stroke("M-42,-20 Q-42,-66 -12,-78", fade(P.icing, 110), 4.4f)
        if (!away) shape("M-29,8 Q-26,-11 -16,-8 L-11,-19 Q-3,-13 1,-2 L9,-10 Q15,0 13,11Z", traits.mask)
    }
}

/** Membranes sit behind the arms: folded like a little cape, or thrown wide and beating. */
internal fun KidPainter.wings() {
    both {
        if (r.spread > .35f) {
            val wide = .5f + .5f * r.spread
            at(24f, 28f, wide * (1 - .0022f * abs(r.flap)), .6f + .4f * r.spread, if (r.flap < 0f) .55f * r.flap else r.flap) {
                shape(
                    "M-4,-10 Q22,-46 54,-80 Q62,-92 71,-82 Q110,-70 134,-22 Q114,-25 106,-5 Q88,-14 76,11 Q58,4 45,30 Q24,24 4,46Z",
                    traits.membrane,
                    rim,
                )
                stroke("M66,-76 Q92,-44 105,-8 M63,-74 Q74,-32 75,8 M59,-70 Q51,-22 44,26", fade(dark, 125), 3f)
                stroke("M4,-10 Q26,-42 54,-72", fade(P.icing, 105), 3.6f)
            }
        } else
            at(30f, 9f, angle = -34f * r.spread + .1f * r.flap + 1.2f * r.breath) {
                shape(
                    "M-6,-8 Q30,-16 45,8 Q60,32 56,66 Q46,57 39,70 Q30,60 21,73 Q9,60 -8,68Z",
                    traits.membrane,
                    rim,
                )
                stroke("M26,2 Q42,28 39,64 M13,4 Q24,34 21,67", fade(dark, 125), 2.8f)
                stroke("M34,-1 Q48,16 50,42", fade(P.icing, 90), 3.2f)
            }
    }
}

/**
 * The same wings as a blanket, one over the other and up to the nose. Eyes stay out, however long the body below them is.
 * On the way out of it they are drawn aside like curtains, to where [wings] has them folded.
 */
internal fun KidPainter.cape() {
    val open = 1 - r.wrap.coerceIn(0f, 1f)
    val aside = ease((.8f - r.wrap) / .3f)
    // A scarf shows between chin and wings as long as nobody is hiding.
    val low = if (gear == Accessory.cozy_scarf) abs(r.roll) / 180f else 0f
    val top = mix(min(21f * traits.scale, 20f * long), 1f, low.coerceIn(0f, 1f))
    val tall = (106f * long + top) / 126f
    at(0f, neck + 106f * (long - tall), 1f + .014f * r.breath, tall * (1f + .012f * r.breath)) {
        for (side in -1..1 step 2) at(side * (17f * open + 28f * aside), -4f * open, side * (1 - .4f * aside), 1 - .2f * aside, -side * 17f * open * (1 - aside)) {
            shape(
                "M-18,-15 Q30,-27 62,-6 Q82,26 71,68 Q66,84 52,95 Q45,84 34,93 Q24,103 10,106 Q6,93 -8,96 Q-19,91 -24,78 Q-6,38 -18,-15Z",
                traits.membrane,
                rim,
            )
            stroke("M57,-4 Q66,40 51,89 M50,-6 Q46,44 11,100 M42,-8 Q20,40 -18,76", fade(dark, 125), 3f)
            stroke("M30,-14 Q52,-9 60,4 Q70,26 68,46", fade(P.icing, 100), 3.6f)
            // The thumb that holds it shut.
            at(-13f, 12f) { shape("M-7,-2 Q-9,-12 0,-12 Q9,-11 7,0 Q0,7 -7,-2Z", limb, rim, 2.4f) }
        }
    }
}

internal fun KidPainter.batFace() {
    // A pale heart of fur, like a fruit bat's.
    shape(
        "M0,-22 C-14,-46 -72,-44 -78,-2 C-82,30 -58,70 0,72 C58,70 82,30 78,-2 C72,-44 14,-46 0,-22Z",
        traits.mask,
        shader = traits.glow,
    )
}

/** Only the tips are inked, so it grows out of the crown. */
internal fun KidPainter.batTuft() {
    val tuft = "M-14,-73 Q-17,-86 -8,-90 Q-5,-84 -1,-82 Q0,-94 9,-97 Q9,-86 13,-83 Q18,-86 22,-84 Q18,-78 15,-72"
    shape("M-14,-73 Q-17,-86 -8,-90 Q-5,-84 -1,-82 Q0,-94 9,-97 Q9,-86 13,-83 Q18,-86 22,-84 Q18,-78 15,-72 Q9,-60 1,-54 Q-9,-61 -14,-73Z", face)
    stroke(tuft, rim, line)
}

// -- chinchilla -------------------------------------------------------------------------------

internal fun KidPainter.chinchillaEar(ear: Float) {
    at(73f, -50f, angle = 24f + ear) {
        oval(0f, 0f, 43f, 48f, face, rim, shader = traits.fur)
        if (!away) {
            oval(-2f, 3f, 30.5f, 35f, traits.lining)
            oval(-4f, 10f, 19f, 22f, fade(P.pink, 95))
        }
        stroke("M-29,-16 Q-22,-38 1,-41", fade(P.icing, 170), 5f)
        if (!away) shape("M-32,28 Q-35,9 -23,13 Q-21,0 -10,9 Q-2,0 3,13 Q13,10 12,27 Q-8,40 -32,28Z", P.icing)
    }
}

/** A cloud that happens to be a tail. */
internal fun KidPainter.cloudTail() {
    shape(
        "M18,80 Q30,98 53,94 Q67,108 88,98 Q109,101 119,83 Q138,76 136,56 Q150,41 139,24 Q143,4 124,-5 Q114,-22 94,-16 Q74,-21 66,-4 Q51,4 57,22 Q59,38 76,37 Q86,50 73,58 Q50,64 34,58Z",
        face,
        rim,
        shader = traits.fur,
    )
    stroke("M79,19 Q79,1 97,5 Q117,10 117,34 Q117,58 95,71 Q69,83 40,77", fade(P.icing, 165), 11f)
    stroke("M122,6 Q133,16 129,29 M127,52 Q126,66 115,72 M107,85 Q97,92 87,88 M64,90 Q56,93 48,89", fade(dark, 120), 3.8f)
}

internal fun KidPainter.chinchillaFace() {
    // Cheek ruffs first, then the smudge a real one has between its ears.
    both {
        shape(
            "M108,36 Q92,38 94,23 Q80,24 82,9 Q62,8 52,25 Q36,32 34,50 Q38,66 62,64 Q72,71 80,61 Q95,62 95,48 Q108,47 108,36Z",
            P.icing,
            shader = traits.fleece,
        )
        stroke("M95,26 Q91,31 94,36 M84,44 Q80,49 84,54", fade(dark, 70), 2.6f)
    }
    shape("M-24,-82 Q-13,-46 0,-31 Q13,-46 24,-82Z", dark, shader = traits.smudge)
}

/** Grows out of the crown, so only its outer edge is inked. */
internal fun KidPainter.chinchillaTuft() {
    val tuft = "M-29,-66 Q-41,-76 -31,-84 Q-33,-97 -18,-95 Q-12,-108 1,-99 Q13,-108 18,-95 Q33,-97 30,-84 Q40,-76 29,-66"
    shape(tuft, face, shader = traits.fluff)
    stroke(tuft, rim, line)
    stroke("M-15,-83 Q-11,-91 -4,-88 M7,-91 Q14,-91 15,-84", fade(P.icing, 215), 3.4f)
}

/** Everything about a chinchilla is one size fluffier, chest included. */
internal fun KidPainter.ruff() {
    shape(
        "M-41,12 Q-47,27 -35,32 Q-37,45 -23,45 Q-17,57 -6,52 Q0,59 6,52 Q17,57 23,45 Q37,45 35,32 Q47,27 41,12 Q0,2 -41,12Z",
        P.icing,
    )
    stroke("M-35,32 Q-37,45 -23,45 Q-17,57 -6,52 Q0,59 6,52 Q17,57 23,45 Q37,45 35,32", fade(dark, 105), 2.4f)
    stroke("M-13,37 Q-8,42 -3,38 M13,37 Q8,42 3,38", fade(dark, 80), 2.4f)
}

// -- snake ------------------------------------------------------------------------------------

/** Where a stage's coils lie. Older snakes sit taller, on slimmer loops. */
internal class Coils(stage: Stage) {
    val lowY = 274f
    val lowX = if (stage == Stage.big_kid) 87f else 84f
    val low = if (stage == Stage.toddler) 43f else 40f
    val highY = if (stage == Stage.toddler) 247f else 250f
    val highX = if (stage == Stage.toddler) 56f else 53f
    val high = if (stage == Stage.toddler) 38f else 34f
    private val top = (if (stage == Stage.big_kid) 128f else if (stage == Stage.little_kid) 145f else 146f) + 38f
    /** Leans a little and flares where it meets the coil, so a neck never looks like a post. */
    val torso =
        if (stage == Stage.big_kid) ribbon(0f, top, 29f, 3f, top + 26f, 26f, 1f, highY - 22f, 30f, -2f, highY, 45f)
        // A toddler's head rests right on its coil, so there's no neck to flare.
        else if (stage == Stage.toddler) ribbon(0f, top, 26f, 0f, highY, 26f)
        else ribbon(0f, top, 31f, 1f, highY - 26f, 30f, 0f, highY, 44f)
    val scutes = ribbon(0f, top, 21f, 0f, highY - 18f, 22f, 0f, highY, 29f)
}

// Where a tail lies when it has nothing to do, when it is happy, and when it is a hand: x, y and half its width.
private val REST = floatArrayOf(66f, 288f, 16f, 108f, 291f, 15f, 137f, 275f, 12.5f, 139f, 248f, 9.6f, 122f, 236f, 7.4f, 108f, 244f, 5.8f, 109f, 257f, 4f)
private val UP = floatArrayOf(66f, 288f, 16f, 110f, 286f, 15f, 132f, 256f, 13.5f, 126f, 222f, 12f, 117f, 194f, 10f, 129f, 169f, 7.5f, 147f, 172f, 4f)
private val BABY_REST = floatArrayOf(52f, 284f, 14f, 94f, 290f, 12.5f, 112f, 285f, 11f, 121f, 268f, 9f, 116f, 252f, 7.2f, 103f, 250f, 5.6f, 97f, 261f, 3.8f)
private val BABY_UP = floatArrayOf(52f, 284f, 14f, 98f, 286f, 13f, 124f, 262f, 11.5f, 126f, 232f, 10f, 131f, 216f, 8.4f, 142f, 209f, 6.4f, 154f, 214f, 4f)

/**
 * A snake's tail does what paws do for everyone else. Up it waves, and with [Rig.armR] its tip goes wherever it is
 * needed: across the lower half, and curled around whatever is there.
 */
internal fun KidPainter.snakeTail() {
    val rest = if (baby) BABY_REST else REST
    val up = if (baby) BABY_UP else UP
    val lift = ease(r.tailLift)
    val hand = ease(r.armR)
    val hx = r.armRX
    val hy = min(neck + r.armRY, if (baby) 282f else 290f)
    val half = if (baby) .84f else 1f
    val side = if (hx > 40f) 1f else 0f
    tube.begin()
    for (i in 0..6) {
        var x = mix(rest[i * 3], up[i * 3], lift)
        var y = mix(rest[i * 3 + 1], up[i * 3 + 1], lift)
        var w = mix(rest[i * 3 + 2], up[i * 3 + 2], lift)
        // It swings from where it leaves the coil, more so towards the tip.
        val turn = r.tail * (i / 6f) * KidPainter.RAD
        val dx = x - 74f
        val dy = y - 288f
        x = 74f + dx * cos(turn) - dy * sin(turn)
        y = 288f + dx * sin(turn) + dy * cos(turn)
        if (hand > 0f) {
            val px: Float
            val py: Float
            val pw: Float
            when (i) {
                0 -> { px = if (baby) 52f else 66f; py = if (baby) 295f else 289f; pw = 15f }
                1 -> { px = if (baby) 98f else 110f; py = if (baby) 295f else 288f; pw = 12.5f }
                2 -> { px = max(if (baby) 117f else 131f, hx + 44f); py = mix(288f, hy, .5f); pw = 11f }
                3 -> { px = max(96f, hx + 52f); py = hy - 2f - 11f * side; pw = 9.5f }
                4 -> { px = hx + 50f - 12f * side; py = hy - 1f - 9f * side; pw = 8f }
                5 -> { px = hx + 15f; py = hy + 4f; pw = 7f }
                else -> { px = hx - 17f; py = hy - 4f; pw = 4f }
            }
            x = mix(x, px, hand)
            y = mix(y, py, hand)
            w = mix(w, pw * half, hand)
        }
        tube.to(x, y, w)
    }
    val tail = tube.end()
    shape(tail, face, rim, line * 2)
    shape(tail, face, shader = traits.scales)
    // Rings toward the tip, each as wide as the tail is there.
    for (i in 0..2) band(tube, (if (hand > .5f) .26f else .4f) + i * .17f, traits.marking, 7.5f)
}

internal fun KidPainter.loop(y: Float, rx: Float, ry: Float, width: Float, front: Boolean) {
    // Butt ends let the front half of a loop lie over the torso without a visible join.
    val start = if (front) 8f else 0f
    val sweep = if (front) 164f else 360f
    arc(0f, y, rx, ry, start, sweep, rim, width + line * 2, square = front)
    // A touch longer than its rim, or the cut ends would show as two thin lines.
    arc(0f, y, rx, ry, if (front) 4f else 0f, if (front) 172f else 360f, face, width, traits.scales, square = front)
    // A stroke this thick folds over itself on the tight bends and leaves slivers there.
    both { oval(rx - 14f, y + 2f, 13f, 15f, face, shader = traits.scales) }
}

/** What a loop shows of itself: [marks] on its pale side, or from [behind] the saddles that run down its back. */
internal fun KidPainter.belly(y: Float, rx: Float, ry: Float, width: Float, marks: Int, behind: Boolean = false) {
    if (behind) {
        arc(0f, y + width * .33f, rx * .99f, ry, 20f, 140f, fade(traits.dark, 46), width * .28f)
        for (i in 0..4) {
            val a = (22 + 34f * i) * PI.toFloat() / 180
            at(rx * cos(a), y + ry * sin(a) - width * .02f, angle = -24f * cos(a)) {
                oval(0f, 0f, 14f * (.55f + .45f * sin(a)), width * .25f, traits.marking)
            }
        }
        arc(0f, y - width * .34f, rx * .96f, ry, 118f, 42f, fade(P.icing, 135), 4.6f)
        return
    }
    arc(0f, y + width * .29f, rx * .99f, ry, 24f, 132f, traits.mask, width * .3f)
    for (i in 0 until marks) {
        val a = (30 + 120f * i / (marks - 1)) * PI.toFloat() / 180
        val x = rx * cos(a)
        val h = y + ry * sin(a)
        dash(x * 1.005f, h + width * .2f, x * 1.02f, h + width * .39f, fade(traits.crease, 130), 2.2f)
    }
    // Saddles ride the top of the loop, turned to follow it.
    for (i in 0..4) {
        val a = (18 + 36f * i) * PI.toFloat() / 180
        at(rx * cos(a), y + ry * sin(a) - width * .2f, angle = -30f * cos(a)) {
            oval(0f, 0f, 9.5f * (.62f + .38f * sin(a)), width * .19f, traits.marking)
        }
    }
    arc(0f, y - width * .34f, rx * .96f, ry, 118f, 42f, fade(P.icing, 135), 4.6f)
}

/** The whole body from chin to tail tip, in the kid's own coordinates. */
internal fun KidPainter.coils() {
    val k = traits.coils
    if (!holdsWithTail) snakeTail()
    loop(k.lowY, k.lowX, 12f, k.low, false)
    belly(k.lowY, k.lowX, 12f, k.low, 9, away)
    loop(k.highY, k.highX, 9f, k.high, false)
    val lip = k.highY + 9f - k.high / 2
    c.save()
    c.clipRect(-90f, 0f, 90f, k.highY + 6f)
    // Whatever the head does, the neck has to come along.
    val stretch = (k.highY + 20f - traits.chin - r.headY) / (k.highY + 20f - traits.chin)
    val lean = r.headX / (k.highY - traits.chin)
    c.translate(lean * k.highY, k.highY * (1 - stretch))
    c.skew(-lean, 0f)
    c.scale(1f, stretch)
    if (toddler) {
        shape(k.torso, face, rim, line * 2)
        shape(k.torso, face, shader = traits.scales)
        if (away) oval(0f, lip - 7f, 12f, 8f, traits.marking) else shape(k.scutes, traits.mask)
    } else {
        // A knitted tube grows with its snake: sage first, then grass with a star.
        val knit = if (big) P.grass else sage
        shape(k.torso, knit, rim, line * 2)
        shape(k.torso, knit)
        for (i in -2..2) dash(i * 12f, lip - 30f, i * 14f, lip - 2f, fade(P.moss, 55), 2.2f)
        stroke("M-40,0 Q0,9 40,0", lip - 5f, card, 3.4f)
        if (!away) {
            val collar = traits.chin + traits.scale * 77f
            both { at(0f, collar) { shape("M0,8 L32,-5 Q27,18 0,14Z", P.milk, rim, 2.4f) } }
            oval(0f, collar + 15f, 3f, 3f, P.caramel, rim, 1.6f)
            if (big) star(13f, collar + 30f, .44f, butter, 12f, rim)
        }
    }
    c.restore()
    if (gear == Accessory.tiny_overalls && !toddler) both { dash(21f, lip - 24f, 26f, lip + 8f, P.slate, 10f) }
    loop(k.highY, k.highX, 9f, k.high, true)
    belly(k.highY, k.highX, 9f, k.high, 7, away)
    if (gear == Accessory.tiny_overalls) {
        // One leg, no legs: they button around the top coil instead.
        arc(0f, k.highY, k.highX, 9f, 38f, 104f, rim, k.high + line * 2, square = true)
        arc(0f, k.highY, k.highX, 9f, 41f, 98f, P.denim, k.high, square = true)
        if (!away) {
            both { oval(27f, lip + 7f, 4.4f, 4.4f, P.lemon, rim, 1.9f) }
            at(0f, k.highY + 11f) {
                shape("M-14,-9 H14 V4 Q0,15 -14,4Z", sky, P.slate, 2f)
                heart(0f, 0f, .5f, P.coral)
            }
        }
    }
    if (gear == Accessory.explorer_pack) {
        if (away) {
            // All of it is on this side, from its shoulders down to where it sits on the coils.
            at(68f, k.highY - 71f, 1.14f) { pack() }
            return
        }
        if (!toddler) dash(-26f, lip - 26f, 24f, lip + 2f, P.caramel, 7f)
        at(-27f, 214f, .8f, .72f) { pack() }
    }
}

/** Peeking over its own coil is the best hiding place a snake has. It comes up from the one below, and goes back there. */
internal fun KidPainter.hidingCoil() {
    val k = traits.coils
    val up = ease(r.hide)
    val y = mix(if (baby) 292f else k.highY, traits.chin + traits.scale * 84f, up)
    val rx = mix(if (baby) 46f else k.highX, 72f, up)
    val ry = mix(9f, 11f, up)
    val width = mix(if (baby) 18f else k.high, 41f, up)
    loop(y, rx, ry, width, false)
    belly(y, rx, ry, width, 8, away)
}

internal fun KidPainter.snakeFace() {
    shape("M-80,24 Q-44,20 0,27 Q44,20 80,24 C76,60 48,75 0,75 C-48,75 -76,60 -80,24Z", traits.mask, shader = traits.glow)
    // A heart-shaped saddle and a few freckles instead of anything pointy.
    at(0f, -42f, 1.55f, 1.35f) { shape("M0,-5 C-8,-20 -26,-5 0,13 C26,-5 8,-20 0,-5Z", traits.marking) }
    both {
        oval(41f, -48f, 7.5f, 5.5f, traits.marking)
        oval(62f, -34f, 5.5f, 4.5f, traits.marking)
        oval(80f, -6f, 4.5f, 6f, traits.marking)
        oval(5.5f, 22f, 1.9f, 1.7f, rim)
    }
}
