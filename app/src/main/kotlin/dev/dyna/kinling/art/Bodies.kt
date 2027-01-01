package dev.dyna.kinling.art

import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

// Bodies that don't stand up. Each has one outline, and everything worn is cut to it.

private const val LYING = "M-24,264 C-26,232 10,221 46,223 C92,225 118,236 121,262 C124,290 106,304 74,304 L6,304 C-14,304 -23,290 -24,264Z"
private const val HEAP = "M-84,304 C-104,254 -46,207 28,206 C102,205 146,248 138,286 Q134,304 110,304Z"
internal const val SEAL = "M-122,274 C-118,240 -52,221 26,224 C86,226 112,256 104,286 Q96,305 52,306 L-58,306 C-100,305 -124,298 -122,274Z"

/** A head that is put down somewhere takes its hat and its scarf along. The loose end is behind whoever goes [way]. */
private fun KidPainter.resting(x: Float, y: Float, size: Float, angle: Float, way: Float = 1f) {
    at(x + r.headX, y + r.headY, traits.scale * size * if (baby) .9f else 1f, angle = angle + r.tilt) {
        head()
        headwear()
        if (gear == Accessory.cozy_scarf && r.form != Form.BASK) at(0f, if (snake) 56f else 50f, (if (snake) .8f else .96f) * way, if (snake) .9f else .96f) { scarf(true, (angle + r.tilt) * way) }
    }
}

/**
 * What an outline is filled with: fur, a blanket, or a shirt from the left up to [hem]. The other way round for whoever
 * has its head on the right, where only the clothes are turned: what they are cut to is the same body either way.
 */
private fun KidPainter.clad(body: String, hem: Float, way: Float = 1f) {
    c.save()
    c.clipPath(outline(body))
    if (way < 0f) c.scale(-1f, 1f)
    if (baby) {
        box(-130f, 200f, 290f, 110f, 0f, sky)
        shape("M-130,262 Q-20,232 60,310 H-130Z", sage)
        stroke("M-130,262 Q-20,232 60,310", card, 6f)
        star(74f, 262f, .9f, P.lemon, -17f, P.crust)
    } else if (!toddler) {
        at(hem, 255f) {
            shape("M-260,-60 H-4 Q16,0 -4,60 H-260Z", if (big) P.grass else sage, rim)
            stroke("M-13,-60 Q7,0 -13,60", card, 3.4f)
        }
        if (big) star(hem - 38f, 250f, .6f, butter, 12f, rim)
    }
    if (gear == Accessory.tiny_overalls) {
        at(hem - 16f, 255f) {
            shape("M0,-60 Q18,0 0,60 H200 V-60Z", P.denim, rim)
            dash(-70f, -20f, 8f, -22f, P.slate, 12f)
            oval(8f, -20f, 5f, 5f, P.lemon, rim, 2f)
            at(44f, 8f) {
                shape("M-16,-12 H16 V4 Q0,17 -16,4Z", sky, P.slate, 2f)
                heart(0f, -2f, .56f, P.coral)
            }
        }
    }
    c.restore()
}

// -- On its back ------------------------------------------------------------------------------

/** Belly up, feet in the air, and both paws on what matters most. */
internal fun KidPainter.reclined() {
    val puff = 1f + .022f * r.breath
    if (gear == Accessory.explorer_pack) at(-60f, 223f) { pack() }
    if (animal == Species.otter && !baby) {
        tube.begin()
        for (i in 0..4) {
            val lag = r.wave * i * sin(t * 2.1f - i * .8f)
            tube.to(FLOAT[i * 2] + 1.2f * lag, FLOAT[i * 2 + 1] + 1.6f * lag, 15f - 2f * i)
        }
        val path = tube.end()
        shape(path, face, rim, line * 2)
        shape(path, face, shader = traits.pelt)
    }
    leg(88f, 262f, 112f + r.footRX, 232f + r.footRY, r.footRA, .78f)
    at(40f, 304f, 1f, puff) { at(-40f, -304f) {
        shape(LYING, face, shader = traits.pelt)
        if (!baby) {
            c.save()
            c.clipPath(outline(LYING))
            oval(46f, 232f, 58f, 30f, P.milk)
            c.restore()
        }
        clad(LYING, 88f)
        stroke(LYING, rim, line)
    } }
    leg(96f, 282f, 131f + r.footLX, 262f + r.footLY, r.footLA, .84f)
    // Counted from the top of the tummy.
    at(0f, -4f * r.breath) {
        limb(1, 44f + r.armRX, 236f + r.armRY, 26f, 240f)
        if (r.prop != Prop.NONE) at(44f + r.propX, 232f + r.propY, r.propSize, angle = r.propTurn) { held() }
        limb(-1, 44f + r.armLX, 240f + r.armLY, 2f, 262f)
    }
    resting(-50f, 224f, .95f, -38f)
}

private val FLOAT = floatArrayOf(92f, 288f, 122f, 293f, 148f, 286f, 160f, 268f, 153f, 250f)

private fun KidPainter.leg(hx: Float, hy: Float, x: Float, y: Float, turn: Float, s: Float) {
    joint.rewind()
    joint.moveTo(hx, hy)
    joint.quadTo((hx + x) / 2 + 8f, (hy + y) / 2 + 10f, x, y)
    stroke(joint, rim, 38f * s + line * 2)
    stroke(joint, limb, 38f * s)
    sole(1, 0f, 0f, turn + 14f, x, y, s)
}

// -- In a heap --------------------------------------------------------------------------------

/** All of it in one warm place, and its head on top. */
internal fun KidPainter.curled() {
    val grow = if (baby) .86f else 1f
    val puff = 1f + .03f * r.breath
    if (gear == Accessory.explorer_pack) at(if (baby) 172f else 184f, 226f, .9f, .97f) { pack() }
    at(0f, 304f, grow) { at(0f, -304f) {
        if (animal == Species.bunny) oval(139f, 262f, 22f, 22f, P.icing, rim)
        if (animal == Species.puppy && !baby) {
            // Thumps, if there's anything to thump about.
            tube.begin()
            tube.to(112f, 284f, 11f)
            tube.to(138f, 290f, 11f)
            tube.to(157f, 282f - .5f * abs(r.tail), 10f)
            tube.to(163f, 264f - r.tail, 8f)
            val path = tube.end()
            shape(path, face, rim, line * 2)
            shape(path, face)
        }
        at(20f, 304f, 1f + .008f * r.breath, puff) { at(-20f, -304f) {
            shape(HEAP, face, shader = traits.pelt)
            if (!baby) {
                c.save()
                c.clipPath(outline(HEAP))
                coat()
                c.restore()
            }
            clad(HEAP, 66f)
            if (!baby) stroke("M60,301 Q50,262 88,250 Q126,246 134,276", fade(rim, 120), 3.2f)
            stroke(HEAP, rim, line)
        } }
        if (!baby) {
            // One hind foot sticks out. Some of them run in their sleep.
            at(74f + .5f * r.footRA, 296f + .3f * r.footRY, angle = r.footRA) {
                box(-26f, -11f, 48f, 21f, 10.5f, limb, rim)
                stroke("M-16,2 L-16,7 M-9,3 L-9,7", rim, 2f)
            }
        }
    } }
    if (animal == Species.bear) {
        // Its own arms make the best pillow.
        box(-148f, 274f, 92f, 30f, 15f, limb, rim)
        box(-38f, 276f, 84f, 28f, 14f, limb, rim)
    }
    val down = if (animal == Species.bear) -7f else 0f
    resting(-46f, 233f + down, .93f, if (animal == Species.bear) -4f else -7f)
    when (animal) {
        Species.bear -> Unit
        Species.puppy -> for (side in -1..1 step 2) at(-46f + side * 31f, 297f, angle = side * 4f) {
            box(-16f, -13f, 32f, 23f, 11f, limb, rim)
            stroke("M-5,3 L-5,8 M5,3 L5,8", rim, 2f)
        }
        else -> if (r.reach < .8f) for (side in -1..1 step 2) at(-44f + side * 21f, 298f) {
            oval(0f, 0f, 15f, 10f, limb, rim)
            stroke("M-4,2 L-4,7 M4,2 L4,7", rim, 2f)
        }
    }
    if (!baby) at(0f, 0f, 1f + .005f * r.breath) { wrapped() }
    if (animal == Species.bear && r.puff > .04f) {
        // As big as the breath behind it.
        val s = .35f + 1.15f * r.puff
        at(-22f + 15f * s, 246f + 15f * s) { bubble(0f, 0f, s) }
    }
}

/** What fur has on its back. */
private fun KidPainter.coat() {
    when (animal) {
        Species.kitten -> stroke("M20,204 Q26,222 18,240 M52,206 Q62,226 56,246 M84,214 Q96,232 94,250 M114,232 Q124,246 124,260", dark, 10f)
        Species.puppy -> shape("M30,200 C62,196 112,212 118,240 Q100,268 62,250 Q28,232 30,200Z", dark)
        Species.chinchilla -> {
            oval(40f, 300f, 84f, 30f, fade(P.icing, 190))
            stroke("M6,216 Q34,206 62,212 M84,222 Q104,232 112,246", fade(P.icing, 150), 7f)
            stroke("M30,232 L36,240 L43,233 M72,238 L78,246 L85,239 M98,262 L104,270 L111,263", fade(dark, 110), 3f)
        }
        Species.bunny -> stroke("M34,226 L40,234 L47,227 M76,232 L82,240 L89,233", fade(dark, 90), 3f)
        Species.red_panda, Species.fox -> {
            oval(20f, 304f, 74f, 22f, if (animal == Species.fox) P.milk else dark)
            stroke("M28,222 L34,231 L41,223 M72,228 L78,237 L85,229", fade(dark, 100), 3f)
        }
        else -> stroke("M34,226 L40,234 L47,227 M76,232 L82,240 L89,233", fade(dark, 90), 3f)
    }
}

// Around the front and over the nose, and the same tail when it only lies there.
private val CLOSE = floatArrayOf(126f, 262f, 13f, 138f, 281f, 18f, 108f, 289f, 22f, 64f, 287f, 24f, 18f, 284f, 23f, -20f, 276f, 17f, -46f, 262f, 6f)
private val LOOSE = floatArrayOf(126f, 262f, 13f, 142f, 281f, 17f, 128f, 290f, 20f, 102f, 289f, 22f, 76f, 288f, 21f, 54f, 284f, 15f, 42f, 274f, 5f)

/** Brought round to the front, and as close as [Rig.reach] says. */
private fun KidPainter.wrapped() {
    val bushy = animal == Species.fox || animal == Species.red_panda
    if (!bushy && animal != Species.kitten && animal != Species.chinchilla) return
    val near = if (animal == Species.chinchilla) .42f + .2f * r.reach else r.reach
    tube.begin()
    for (i in 0..6) {
        val free = (i / 6f).pow(2)
        val w = mix(LOOSE[i * 3 + 2], CLOSE[i * 3 + 2], near)
        tube.to(
            mix(LOOSE[i * 3], CLOSE[i * 3], near) + .25f * r.tail * free,
            mix(LOOSE[i * 3 + 1], CLOSE[i * 3 + 1], near) - .8f * r.tail * free + if (bushy) 0f else 4f,
            when {
                bushy -> w
                animal == Species.chinchilla -> min(26f, w * 1.15f + 5f)
                else -> 9.5f - .4f * i
            },
        )
    }
    val path = tube.end()
    if (animal == Species.chinchilla) {
        puffs()
        return
    }
    shape(path, face, rim, line * 2)
    shape(path, face, shader = traits.pelt)
    when (animal) {
        Species.kitten -> for (i in 0..5) band(tube, .22f + i * .135f, dark, 8f)
        Species.red_panda -> {
            c.save()
            c.clipPath(path)
            for (i in 0..4) band(tube, .16f + i * .17f, dark, 13f)
            c.restore()
        }
        Species.fox -> {
            c.save()
            c.clipPath(path)
            at(tube.x(.74f), tube.y(.74f), angle = tube.heading(.74f)) {
                shape("M0,-40 L6,-22 L-5,-15 L7,-6 L-6,2 L6,10 L-4,18 L2,40 H90 V-40Z", P.milk)
            }
            c.restore()
        }
        else -> Unit
    }
    stroke(path, rim, line)
    // Where it grows out of its owner there is no edge.
    oval(tube.x(0f) - 3f, tube.y(0f) + 1f, tube.half(0f) + 1f, tube.half(0f) + 1f, face, shader = traits.pelt)
}

/** A tail made of the same cloud as the rest of it. */
private fun KidPainter.puffs() {
    for (pass in 0..1) for (i in 0..6) {
        val k = i / 6f
        val s = tube.half(k) * if (i % 2 == 0) 1.06f else .9f
        oval(tube.x(k), tube.y(k) - if (i % 2 == 0) 2f else -1f, s, s * .92f, face, if (pass == 0) rim else 0, line * 2, traits.pelt)
    }
    for (i in 1..6) {
        val k = i / 6f
        at(tube.x(k), tube.y(k)) { stroke("M-10,-7 Q-4,-15 6,-12", fade(P.icing, 180), 6f) }
        if (i % 2 == 1) at(tube.x(k), tube.y(k)) { stroke("M-6,8 L0,14 L7,8", fade(dark, 110), 3f) }
    }
}

// -- On its belly -----------------------------------------------------------------------------

/** Headfirst over the floor. Feet are only there to steer. */
internal fun KidPainter.gliding() {
    val way = r.way
    val grow = if (baby) .82f else 1f
    at(0f, 304f, way * grow, grow) { at(0f, -304f) {
        at(-4f, 250f, .8f, .8f, 128f + r.swingL) { flipper() }
        for (i in 0..1) at(-116f, 262f + 19f * i, angle = 76f + 12f * i + r.swingL * if (i == 0) .6f else -.6f) { paddle() }
        shape("M-112,252 L-140,246 L-122,268Z", dark, rim)
        shape(SEAL, face, shader = traits.pelt)
        c.save()
        c.clipPath(outline(SEAL))
        oval(30f, 308f, 104f, 27f, P.icing)
        stroke("M-84,244 Q-30,229 22,232", fade(P.icing, 90), 5f)
        c.restore()
        // Its shirt is on the side that leads.
        clad(SEAL, -14f, -1f)
        stroke(SEAL, rim, line)
        at(22f, 248f, .94f, .94f, 74f + r.swingR) { flipper() }
        if (gear == Accessory.explorer_pack) at(18f, 158f, .8f, .8f) { pack() }
    } }
    resting(62f * way * grow, 222f, .93f, 0f, way)
}

private fun KidPainter.flipper() {
    shape("M-4,-8 Q31,0 34,56 Q7,49 -8,14Z", dark, rim)
    stroke("M9,4 Q21,17 25,34", fade(P.icing, 91), 3f)
}

private fun KidPainter.paddle() {
    shape("M-7,4 L-6,14 Q-19,30 -11,37 Q-5,31 -3,37 Q0,42 3,37 Q5,31 11,37 Q19,30 6,14 L7,4Z", P.marigold, rim, 2.8f)
}

// -- Snakes -----------------------------------------------------------------------------------

/**
 * Laid out along its own track. The bends stay where they are on the floor and the body runs through them, which is how
 * somebody without feet gets anywhere.
 */
internal fun KidPainter.slithering() {
    val way = r.way
    val s = if (baby) .74f else if (big) 1.06f else 1f
    val bend = 104f * if (baby) .74f else 1f
    val front = 46f * way
    val headY = 285f - 77f * traits.scale - 15f
    val length = mix(84f, 262f, r.reach) * s
    tube.begin()
    tube.to(front + r.headX * .6f, headY + 44f * traits.scale, 27f * s)
    for (i in 0..11) {
        val k = i / 11f
        val x = front - way * (6f + k * length)
        val wave = sin((x + r.track) / bend * TAU) * 1.2f
        val girth = if (k < .1f) 26f else mix(26f, 4f, ((k - .1f) / .9f).pow(1.5f))
        // Near the floor's edge everything keeps its feet, so to speak, on the ground.
        tube.to(x, 281f + 13f * s * wave * ease(k * 5 + .25f) + 5f * k, girth * s)
    }
    val body = tube.end()
    at(0f, 9f, 1f, 1f) { shape(body, fade(ink, 30)) }
    shape(body, face, rim, line * 2)
    shape(body, face, shader = traits.scales)
    c.save()
    c.clipPath(body)
    // A pale belly along the near side, and saddles along the back.
    for (i in 0..13) {
        val k = .12f + i * .062f
        val turn = tube.heading(k)
        at(tube.x(k), tube.y(k), angle = turn) {
            val up = if (way > 0) 1f else -1f
            oval(0f, up * tube.half(k) * .38f, 7f * (1.2f - .6f * k), tube.half(k) * .44f, traits.marking)
            oval(0f, -up * tube.half(k) * .98f, 13f, tube.half(k) * .36f, traits.mask)
        }
    }
    c.restore()
    if (!toddler) {
        val knit = if (baby) sky else if (big) P.grass else sage
        sleeve(.1f, .34f, knit)
        band(tube, .34f, card, 5f)
        if (big) star(tube.x(.24f), tube.y(.24f), .5f, butter, 12f, rim)
    }
    if (gear == Accessory.tiny_overalls) {
        sleeve(.36f, .56f, P.denim)
        oval(tube.x(.4f), tube.y(.4f), 4.4f, 4.4f, P.lemon, rim, 1.9f)
    }
    if (gear == Accessory.explorer_pack) at(tube.x(.36f) + 30f, tube.y(.36f) - 62f, .56f, .6f) { pack() }
    resting(front, headY, 1f / if (baby) .9f else 1f, 0f, way)
}

/** A knitted tube for a tube. */
private fun KidPainter.sleeve(from: Float, to: Float, color: Int) {
    for (pass in 0..1) {
        joint.rewind()
        joint.moveTo(tube.x(from), tube.y(from))
        var k = from
        while (k < to) {
            k += .03f
            joint.lineTo(tube.x(k), tube.y(k))
        }
        val wide = 2 * tube.half((from + to) / 2)
        stroke(joint, if (pass == 0) rim else color, wide + if (pass == 0) line * 2.6f else 2.4f)
    }
}

/** Wound up as tightly as it goes, with its own coils for a pillow and another for a blanket. */
internal fun KidPainter.basking() {
    val s = if (baby) .84f else 1f
    val grow = 1f + .016f * r.breath
    at(0f, 304f, s, s * grow) { at(0f, -304f) {
        loop(277f, 110f, 9f, 42f, false)
        belly(277f, 110f, 9f, 42f, 11)
        if (!toddler) knitted(247f, 76f, 8f, 38f) else {
            loop(247f, 76f, 8f, 38f, false)
            belly(247f, 76f, 8f, 38f, 8)
        }
    } }
    if (gear == Accessory.explorer_pack) at(190f, 228f, .84f, .92f) { pack() }
    resting(-10f, 304f - 91f * s - 1f, .88f, 0f)
    at(0f, 304f, s, s * grow) { at(0f, -304f) {
        // Over the chin, like the edge of a blanket.
        if (!toddler) knitted(258f, 88f, 9f, 34f, true) else {
            loop(258f, 88f, 9f, 34f, true)
            belly(258f, 88f, 9f, 34f, 8)
        }
        if (gear == Accessory.cozy_scarf) {
            // Where a coil is the nearest thing to a neck.
            arc(0f, 258f, 88f, 9f, 62f, 70f, rim, 36f + line * 2, square = true)
            arc(0f, 258f, 88f, 9f, 64f, 66f, P.coral, 36f, square = true)
            stroke("M-46,249 V281 M-20,252 V284 M8,252 V284 M32,250 V282", butter, 5f)
        }
        loop(279f, 110f, 10f, 40f, true)
        belly(279f, 110f, 10f, 40f, 11)
        if (gear == Accessory.tiny_overalls) {
            arc(0f, 279f, 110f, 10f, 58f, 66f, rim, 40f + line * 2, square = true)
            arc(0f, 279f, 110f, 10f, 60f, 62f, P.denim, 40f, square = true)
            at(0f, 290f) { heart(0f, 0f, .62f, P.coral) }
        }
        tube.begin()
        tube.to(106f, 288f, 14f)
        tube.to(84f, 299f, 11f)
        tube.to(48f, 301f + .1f * r.tail, 9f)
        tube.to(14f, 297f - .3f * r.tail, 7.5f)
        tube.to(-14f, 289f - .8f * r.tail, 6f)
        tube.to(-27f, 277f - 1.3f * r.tail, 3.6f)
        val tip = tube.end()
        shape(tip, face, rim, line * 2)
        shape(tip, face, shader = traits.scales)
        for (i in 0..2) band(tube, .48f + i * .17f, traits.marking, 7f)
    } }
}

/** The part of a coil that wears something. */
private fun KidPainter.knitted(y: Float, rx: Float, ry: Float, width: Float, front: Boolean = false) {
    val knit = if (baby) sky else if (big) P.grass else sage
    arc(0f, y, rx, ry, if (front) 8f else 0f, if (front) 164f else 360f, rim, width + line * 2, square = front)
    arc(0f, y, rx, ry, if (front) 4f else 0f, if (front) 172f else 360f, knit, width, square = front)
    both { oval(rx - 14f, y + 2f, 13f, 14f, knit) }
    arc(0f, y + width * .3f, rx, ry, 20f, 140f, card, 4f)
}
