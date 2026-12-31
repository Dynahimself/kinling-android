package dev.dyna.kinling.art

import android.graphics.Path
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

/**
 * A soft tube through [knots], given as x, y and half its width. The ends are round, so it can taper
 * to a tail tip. Built once with its painter: drawing only reads the finished outline.
 */
internal fun ribbon(vararg knots: Float): Path {
    val n = knots.size / 3
    require(n > 1 && knots.size % 3 == 0)
    fun knot(i: Int, k: Int) = knots[i.coerceIn(0, n - 1) * 3 + k]
    // Catmull-Rom keeps the curve on its knots, so a tip lands exactly where a pose asks for it.
    fun along(i: Int, k: Int, t: Float): Float {
        val a = knot(i - 1, k)
        val b = knot(i, k)
        val c = knot(i + 1, k)
        val d = knot(i + 2, k)
        return .5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)
    }
    val steps = (n - 1) * 10
    val x = FloatArray(steps + 1)
    val y = FloatArray(steps + 1)
    val r = FloatArray(steps + 1)
    for (s in 0..steps) {
        val i = min(s / 10, n - 2)
        val t = s / 10f - i
        x[s] = along(i, 0, t)
        y[s] = along(i, 1, t)
        r[s] = along(i, 2, t).coerceAtLeast(1f)
    }
    val path = Path()
    // Overlapping discs and quads would leave seams in the rim, so walk one side and back the other.
    fun edge(s: Int, side: Int, first: Boolean = false) {
        val a = max(0, s - 1)
        val b = min(steps, s + 1)
        val length = hypot(x[b] - x[a], y[b] - y[a]).coerceAtLeast(.001f)
        val px = x[s] - side * (y[b] - y[a]) / length * r[s]
        val py = y[s] + side * (x[b] - x[a]) / length * r[s]
        if (first) path.moveTo(px, py) else path.lineTo(px, py)
    }
    fun cap(s: Int, from: Int) {
        val heading = atan2(y[s] - y[from], x[s] - x[from])
        for (i in 1..7) {
            val angle = heading + (PI / 2 - i * PI / 8).toFloat()
            path.lineTo(x[s] + cos(angle) * r[s], y[s] + sin(angle) * r[s])
        }
    }
    edge(0, 1, true)
    for (s in 1..steps) edge(s, 1)
    cap(steps, steps - 1)
    for (s in steps downTo 0) edge(s, -1)
    cap(0, 1)
    path.close()
    return path
}

// -- bat --------------------------------------------------------------------------------------

internal fun KidPainter.batEars() {
    both {
        at(62f, -38f, .96f, .93f, 21f + sway) {
            shape(
                "M-44,10 C-60,-22 -44,-84 -4,-90 C10,-92 22,-87 27,-77 Q42,-74 42,-59 Q56,-51 52,-36 Q61,-23 51,-11 Q55,4 36,20Z",
                face,
                rim,
                shader = traits.fur,
            )
            shape(
                "M-28,4 C-41,-22 -29,-66 -3,-73 C8,-75 17,-67 21,-57 Q33,-51 31,-39 Q41,-29 34,-17 Q36,-3 24,10Z",
                traits.lining,
            )
            // Soft ridges, the way real bat ears fold.
            stroke("M-25,-20 Q2,-29 29,-17 M-23,-37 Q2,-46 25,-35 M-15,-54 Q2,-61 15,-53", traits.crease, 3.2f)
            stroke("M-42,-20 Q-42,-66 -12,-78", fade(P.icing, 110), 4.4f)
            shape("M-29,8 Q-26,-11 -16,-8 L-11,-19 Q-3,-13 1,-2 L9,-10 Q15,0 13,11Z", traits.mask)
        }
    }
}

/** Membranes sit behind the arms: folded like a little cape, or thrown wide when there's joy. */
internal fun KidPainter.wings(spread: Boolean) {
    both {
        if (spread)
            at(24f, 28f, angle = sway * 3.5f) {
                shape(
                    "M-4,-10 Q22,-46 54,-80 Q62,-92 71,-82 Q110,-70 134,-22 Q114,-25 106,-5 Q88,-14 76,11 Q58,4 45,30 Q24,24 4,46Z",
                    traits.membrane,
                    rim,
                )
                stroke("M66,-76 Q92,-44 105,-8 M63,-74 Q74,-32 75,8 M59,-70 Q51,-22 44,26", fade(dark, 125), 3f)
                stroke("M4,-10 Q26,-42 54,-72", fade(P.icing, 105), 3.6f)
            }
        else
            at(30f, 9f, angle = sway * .8f) {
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

internal fun KidPainter.batFace() {
    // A pale heart of fur, like a fruit bat's.
    shape(
        "M0,-22 C-14,-46 -72,-44 -78,-2 C-82,30 -58,70 0,72 C58,70 82,30 78,-2 C72,-44 14,-46 0,-22Z",
        traits.mask,
        shader = traits.glow,
    )
    // Only the tips are inked, so it grows out of the crown.
    val tuft = "M-14,-73 Q-17,-86 -8,-90 Q-5,-84 -1,-82 Q0,-94 9,-97 Q9,-86 13,-83 Q18,-86 22,-84 Q18,-78 15,-72"
    shape("M-14,-73 Q-17,-86 -8,-90 Q-5,-84 -1,-82 Q0,-94 9,-97 Q9,-86 13,-83 Q18,-86 22,-84 Q18,-78 15,-72 Q9,-60 1,-54 Q-9,-61 -14,-73Z", face)
    stroke(tuft, rim, line)
}

// -- chinchilla -------------------------------------------------------------------------------

internal fun KidPainter.chinchillaEars() {
    both {
        at(73f, -50f, angle = 24f + sway) {
            oval(0f, 0f, 43f, 48f, face, rim, shader = traits.fur)
            oval(-2f, 3f, 30.5f, 35f, traits.lining)
            oval(-4f, 10f, 19f, 22f, fade(P.pink, 95))
            stroke("M-29,-16 Q-22,-38 1,-41", fade(P.icing, 170), 5f)
            shape("M-32,28 Q-35,9 -23,13 Q-21,0 -10,9 Q-2,0 3,13 Q13,10 12,27 Q-8,40 -32,28Z", P.icing)
        }
    }
}

/** A cloud that happens to be a tail. */
internal fun KidPainter.cloudTail() {
    at(0f, 0f, angle = sway * 1.6f) {
        shape(
            "M18,80 Q30,98 53,94 Q67,108 88,98 Q109,101 119,83 Q138,76 136,56 Q150,41 139,24 Q143,4 124,-5 Q114,-22 94,-16 Q74,-21 66,-4 Q51,4 57,22 Q59,38 76,37 Q86,50 73,58 Q50,64 34,58Z",
            face,
            rim,
            shader = traits.fur,
        )
        stroke("M79,19 Q79,1 97,5 Q117,10 117,34 Q117,58 95,71 Q69,83 40,77", fade(P.icing, 165), 11f)
        stroke("M122,6 Q133,16 129,29 M127,52 Q126,66 115,72 M107,85 Q97,92 87,88 M64,90 Q56,93 48,89", fade(dark, 120), 3.8f)
    }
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
    // The tuft grows out of the crown, so only its outer edge is inked.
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

/** A snake's tail does what paws do for everyone else, so each pose has its own curl. */
internal fun KidPainter.tailOutline(): Path {
    val hip = if (baby) 52f else 66f
    val chin = traits.chin + traits.scale * 76f
    // Whatever it holds, the tail passes across the lower half and curls up on the far side.
    val hold = if (baby) min(grip + 14f, 272f) else grip + if (pose == Pose.eat) 24f else 9f
    val base = if (baby) 297f else 289f
    return when {
        tailInFront && pose == Pose.think ->
            if (baby) ribbon(hip, base, 11f, 98f, 296f, 10f, 120f, 280f, 9f, 104f, 262f, 8f, 76f, 256f, 7f, 52f, 250f, 5.5f, 40f, 238f, 3.6f)
            else ribbon(hip, base, 15f, 110f, 288f, 13f, 129f, 264f, 11f, 116f, chin + 9f, 9.5f, 84f, chin - 1f, 8f, 54f, chin - 2f, 6.5f, 39f, chin - 15f, 4f)
        tailInFront ->
            if (baby) ribbon(hip, base, 11f, 98f, 297f, 9.5f, 118f, (base + hold) / 2, 8.5f, 98f, hold, 7.5f, 64f, hold + 1f, 7f, 30f, hold + 4f, 6.5f, 0f, hold + 6f, 5.5f, -24f, hold - 2f, 3.4f)
            else ribbon(hip, base, 15f, 110f, 288f, 12.5f, 131f, (base + hold) / 2, 11f, 106f, hold, 9.5f, 68f, hold + 1f, 8.5f, 32f, hold + 5f, 7.6f, 0f, hold + 7f, 6.4f, -27f, hold - 3f, 3.8f)
        tailUp ->
            if (baby) ribbon(hip, 284f, 14f, 98f, 286f, 13f, 124f, 262f, 11.5f, 126f, 232f, 10f, 138f, 210f, 7.5f, 154f, 214f, 4f)
            else ribbon(hip, 288f, 16f, 110f, 286f, 15f, 132f, 256f, 13.5f, 126f, 222f, 12f, 117f, 194f, 10f, 129f, 169f, 7.5f, 147f, 172f, 4f)
        baby -> ribbon(hip, 284f, 14f, 94f, 290f, 12.5f, 119f, 277f, 10f, 119f, 255f, 7.6f, 104f, 249f, 5.8f, 97f, 261f, 3.8f)
        else -> ribbon(hip, 288f, 16f, 108f, 291f, 15f, 137f, 275f, 12.5f, 139f, 248f, 9.6f, 122f, 236f, 7.4f, 108f, 244f, 5.8f, 109f, 257f, 4f)
    }
}

internal fun KidPainter.snakeTail() {
    at(74f, 288f, angle = if (tailUp) sway * 4f else if (tailInFront) 0f else sway * 1.5f) {
        at(-74f, -288f) {
            shape(tail, face, rim, line * 2, shader = null)
            shape(tail, face, shader = traits.scales)
            c.save()
            c.clipPath(tail)
            // Rings toward the tip, then a sheen along the outside of the curl.
            when {
                tailUp && baby -> stroke("M112,226 L140,232 M124,203 L143,226", traits.marking, 7f)
                tailUp -> stroke("M112,238 L142,232 M104,202 L132,190 M120,158 L138,182", traits.marking, 7.5f)
                tailInFront -> stroke("M112,300 L104,276 M116,272 L146,274", traits.marking, 7f)
                baby -> stroke("M100,280 L112,300 M106,262 L132,268", traits.marking, 7f)
                else -> stroke("M106,276 L118,304 M122,262 L150,270 M124,228 L128,248", traits.marking, 7.5f)
            }
            c.restore()
        }
    }
}

private fun KidPainter.loop(y: Float, rx: Float, ry: Float, width: Float, front: Boolean) {
    // Butt ends let the front half of a loop lie over the torso without a visible join.
    val start = if (front) 8f else 0f
    val sweep = if (front) 164f else 360f
    arc(0f, y, rx, ry, start, sweep, rim, width + line * 2, square = front)
    // A touch longer than its rim, or the cut ends would show as two thin lines.
    arc(0f, y, rx, ry, if (front) 4f else 0f, if (front) 172f else 360f, face, width, traits.scales, square = front)
    // A stroke this thick folds over itself on the tight bends and leaves slivers there.
    both { oval(rx - 14f, y + 2f, 13f, 15f, face, shader = traits.scales) }
}

private fun KidPainter.belly(y: Float, rx: Float, ry: Float, width: Float, marks: Int) {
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
    if (!tailInFront) snakeTail()
    loop(k.lowY, k.lowX, 12f, k.low, false)
    belly(k.lowY, k.lowX, 12f, k.low, 9)
    loop(k.highY, k.highX, 9f, k.high, false)
    val lip = k.highY + 9f - k.high / 2
    c.save()
    c.clipRect(-90f, 0f, 90f, k.highY + 6f)
    if (toddler) {
        shape(k.torso, face, rim, line * 2)
        shape(k.torso, face, shader = traits.scales)
        shape(k.scutes, traits.mask)
    } else {
        // A knitted tube grows with its snake: sage first, then grass with a star.
        val knit = if (big) P.grass else sage
        shape(k.torso, knit, rim, line * 2)
        shape(k.torso, knit)
        for (i in -2..2) dash(i * 12f, lip - 30f, i * 14f, lip - 2f, fade(P.moss, 55), 2.2f)
        stroke("M-40,0 Q0,9 40,0", lip - 5f, card, 3.4f)
        val collar = traits.chin + traits.scale * 77f
        both { at(0f, collar) { shape("M0,8 L32,-5 Q27,18 0,14Z", P.milk, rim, 2.4f) } }
        oval(0f, collar + 15f, 3f, 3f, P.caramel, rim, 1.6f)
        if (big) star(13f, collar + 30f, .44f, butter, 12f, rim)
    }
    c.restore()
    if (gear == Accessory.tiny_overalls && !toddler) both { dash(21f, lip - 24f, 26f, lip + 8f, P.slate, 10f) }
    loop(k.highY, k.highX, 9f, k.high, true)
    belly(k.highY, k.highX, 9f, k.high, 7)
    if (gear == Accessory.tiny_overalls) {
        // One leg, no legs: they button around the top coil instead.
        arc(0f, k.highY, k.highX, 9f, 38f, 104f, rim, k.high + line * 2, square = true)
        arc(0f, k.highY, k.highX, 9f, 41f, 98f, P.denim, k.high, square = true)
        both { oval(27f, lip + 7f, 4.4f, 4.4f, P.lemon, rim, 1.9f) }
        at(0f, k.highY + 11f) {
            shape("M-14,-9 H14 V4 Q0,15 -14,4Z", sky, P.slate, 2f)
            heart(0f, 0f, .5f, P.coral)
        }
    }
    if (gear == Accessory.explorer_pack) {
        if (!toddler) dash(-26f, lip - 26f, 24f, lip + 2f, P.caramel, 7f)
        at(-27f, 214f, .8f, .72f) { pack() }
    }
}

/** Peeking over its own coil is the best hiding place a snake has. */
internal fun KidPainter.hidingCoil() {
    val y = traits.chin + traits.scale * 84f
    loop(y, 72f, 11f, 41f, false)
    belly(y, 72f, 11f, 41f, 8)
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
