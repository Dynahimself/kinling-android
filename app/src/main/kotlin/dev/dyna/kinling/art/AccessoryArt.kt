package dev.dyna.kinling.art

import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

internal fun Sketch.bow() {
    both {
        shape("M0,0 Q32,-33 27,-5 Q36,20 0,6Z", P.coral, rim)
        stroke("M5,0 L16,-5", P.berry, 2.8f)
    }
    oval(0f, 1f, 8f, 8f, rose, rim)
}

internal fun KidPainter.headwear() {
    val y = if (animal == Species.froglet) -78f else -65f
    at(0f, y) {
        when (gear) {
            Accessory.leaf_crown -> {
                for (i in -3..3) leaf(
                    i * 18f,
                    i * i * 1.9f,
                    .96f,
                    i * 22f,
                    if (i % 2 == 0) P.lime else P.grass,
                    P.moss,
                )
                stroke("M-61,18 Q0,-11 61,18", P.moss, 5f)
                for (i in -1..1) daisy(i * 34f, i * i * 6f, if (i == 0) .84f else .62f)
            }
            Accessory.star_beanie -> {
                shape("M-73,21 C-81,-54 77,-62 73,20Z", P.denim, rim)
                for (i in -3..3) dash(i * 16f, -22f + i * i * 2f, i * 19f, 9f, P.slate, 2f)
                oval(0f, -40f, 16f, 15f, butter, rim)
                shape("M-79,9 Q0,-17 79,9 L80,31 Q0,10 -80,31Z", sky, rim)
                star(0f, 3f, 1.32f, P.lemon, 8f, rim)
            }
            Accessory.rain_hat -> {
                shape("M-70,8 Q-67,-39 0,-38 Q68,-38 70,8Z", P.lemon, rim)
                stroke("M-65,-5 Q0,-13 65,-5", P.marigold, 14f)
                shape("M-69,2 Q0,-10 69,2 Q135,40 68,23 Q0,7 -68,23 Q-135,40 -69,2Z", butter, rim)
                daisy(42f, -6f, .81f)
            }
            Accessory.flower_clip -> {
                leaf(-61f, 27f, .87f, -73f)
                leaf(-61f, 27f, 1f, 16f)
                daisy(-60f, 22f, 1.36f, rose)
                daisy(-39f, 10f, .68f)
            }
            Accessory.sleep_cap -> {
                shape("M-73,11 C-18,-66 91,-52 109,15 Q73,-1 63,24Z", P.dusk, rim)
                shape("M-76,6 Q-5,-17 69,15 L67,32 Q-8,0 -78,25Z", lilac, rim)
                star(16f, -16f, .61f)
                star(52f, -8f, .42f)
                oval(107f, 18f, 15f, 16f, P.icing, rim)
            }
            Accessory.ribbon_bow -> at(44f, 8f, 1.35f, angle = 15f) { bow() }
            else -> Unit
        }
    }
}

/** Carried behind, swung from where it grows, and in front of everything for whoever is looking at its back. */
private fun KidPainter.tail() {
    val side = r.tailSide.let { if (abs(it) < .1f) .1f else it }
    // Whoever sits down takes it out from under first, and from behind it hangs down the middle.
    val turn = (r.tail.coerceAtMost(30f - 20f * r.sit) - 12f * r.sit + if (away) 3f else 0f) * sign(side)
    val middle = if (away) -24f else 0f
    // On its way from one side to the other it points straight away from us, and is as short as it is narrow.
    val far = if (away) 1f else mix(.3f, 1f, ease(abs(side) * 2))
    when (animal) {
        Species.red_panda,
        Species.fox ->
            at((28f + middle) * side, 82f, side, far, turn) { at(-28f, -82f) {
                val tail = "M22,83 Q120,119 138,61 Q149,36 120,-10 Q109,17 83,22 Q53,26 50,52Z"
                shape(tail, face, rim)
                c.save()
                c.clipPath(outline(tail))
                if (animal == Species.fox) {
                    shape(
                        "M73,-17 L80,31 L98,28 L104,42 L114,34 L123,48 L137,41 L149,47 L161,-29Z",
                        P.milk,
                    )
                } else {
                    stroke(
                        "M52,28 Q94,52 80,107 M94,14 Q121,40 114,98 M103,3 Q134,13 148,32",
                        dark,
                        16f,
                    )
                }
                c.restore()
                stroke(tail, rim, line)
            } }
        Species.kitten,
        Species.puppy,
        Species.otter -> at((28f + middle) * side, 78f, side, far, turn) { at(-28f, -78f) { whip() } }
        Species.bunny -> {
            val x = if (away) 0f else 60f * side
            oval(x + .5f * r.tail * side, 66f, 25f, 25f, P.icing, rim)
            if (away) stroke("M-12,58 Q-4,50 6,54 M-4,72 Q6,78 13,70", fade(P.toast, 150), 3f)
        }
        Species.chinchilla -> at((26f + middle * 2) * side, 84f, side, far, turn) { at(-26f, -84f) { cloudTail() } }
        else -> Unit
    }
}

/** Long tails bend all the way along: whatever the base does, the tip does later and with more feeling. */
private fun KidPainter.whip() {
    val otter = animal == Species.otter
    tube.begin()
    for (i in 0..4) {
        val lag = if (r.wave == 0f) 0f else r.wave * i * sin(t * 2.9f - i * .85f)
        tube.to(WHIP[i * 2] + 2.5f * lag, WHIP[i * 2 + 1] - .8f * lag, if (otter) 14f - 1.7f * i else 10.5f - .5f * i)
    }
    val path = tube.end()
    shape(path, face, rim, line * 2)
    shape(path, face)
    if (animal == Species.kitten) for (i in 0..3) band(tube, .42f + i * .17f, dark, 8.5f)
}

private val WHIP = floatArrayOf(28f, 78f, 74f, 85f, 101f, 62f, 99f, 37f, 117f, 25f)

/** A ring around a tube. */
internal fun KidPainter.band(tube: Ribbon, k: Float, color: Int, weight: Float) {
    val turn = tube.heading(k) * KidPainter.RAD
    val half = tube.half(k) - weight * .36f
    val x = tube.x(k)
    val y = tube.y(k)
    dash(x - sin(turn) * half, y + cos(turn) * half, x + sin(turn) * half, y - cos(turn) * half, color, weight)
}

internal fun KidPainter.pack() {
    box(-88f, 12f, 63f, 68f, 18f, P.caramel, rim)
    box(-93f, 39f, 26f, 35f, 6f, P.toast, rim)
    dash(-85f, 16f, -85f, 35f, P.milk, 5f)
    box(-96f, 3f, 45f, 14f, 7f, sage, rim)
}

/**
 * Everything below the neck. Feet stay on the floor, whatever the rest is doing,
 * until somebody takes them off it.
 */
internal fun KidPainter.body() {
    val seated = r.sit > .5f
    at(0f, neck, 1f, long) {
        if (!baby && !away && r.reach < .5f) at(0f, drop / long) { tail() }
        if (animal == Species.bat && !r.wrapped) at(0f, drop / long) { wings() }
        if (gear == Accessory.explorer_pack && !away) at(0f, drop / long) { pack() }
    }
    if (!baby && !seated) {
        if (scratching) hindLeg()
        at(0f, neck, 1f, long) { feet() }
    }
    at(0f, neck + drop, 1f + .012f * r.breath, long * (1f + .008f * r.breath)) { torso() }
    if (!baby && seated) {
        if (!scratching) sole(1, r.footRX, r.footRY, r.footRA)
        sole(-1, r.footLX, r.footLY, r.footLA)
    }
    if (baby && r.toes > .02f && !snake) {
        if (!scratching) toes(1, r.footRX, r.footRY, r.footRA)
        toes(-1, r.footLX, r.footLY, r.footLA)
    }
    if (away) at(0f, neck + drop, 1f, long) {
        if (!baby && r.reach < .5f) tail()
        if (gear == Accessory.explorer_pack) at(70f, 3f, 1.24f) { pack() }
    }
}

private fun KidPainter.feet() {
    // The one that is further away first.
    if (r.yaw > 0f) {
        if (!scratching) foot(1, r.footRX, r.footRY, r.footRA)
        foot(-1, r.footLX, r.footLY, r.footLA)
    } else {
        foot(-1, r.footLX, r.footLY, r.footLA)
        if (!scratching) foot(1, r.footRX, r.footRY, r.footRA)
    }
}

private fun KidPainter.foot(side: Int, x: Float, y: Float, turn: Float) {
    val go = (sin(r.yaw * KidPainter.RAD) * 2.6f).coerceIn(-1f, 1f) * if (away) 0f else 1f
    // Toes point outwards, or to where they are going.
    val way = if (abs(go) > .5f) sign(go) else side.toFloat()
    val spread = (if (toddler) 37f else 33f) * (1 - .32f * abs(go))
    val sole = if (animal == Species.penguin) P.marigold else limb
    val dx = side * spread + x
    val dy = 86f + y / long
    if (y > 7f) {
        // In the air there is a leg to be seen.
        val thick = if (animal == Species.froglet) 15f else 22f
        dash(side * 23f, 66f, dx, dy - 12f, rim, thick + line * 2)
        dash(side * 23f, 66f, dx, dy - 12f, limb, thick)
    }
    at(dx, dy, way, 1f, turn + (if (big) -9f * way else 0f)) {
        box(-17f, -27f, 35f, 41f, 13f, limb, rim)
        oval(4f, 4f, 25f, 13f, sole, rim)
        if (away) return@at
        if (toddler) oval(6f, -6f, 10f, 5f, fade(rose, 170))
        stroke("M-10,3 Q-5,-4 2,-4", fade(P.icing, 84), 2f)
        stroke("M6,11 L7,14 M14,10 L15,12", rim, 2f)
    }
}

/** What is at the end of a leg that is stretched towards us. */
internal fun KidPainter.sole(side: Int, x: Float, y: Float, turn: Float, cx: Float = side * (if (big) 41f else 46f), cy: Float = 285f, s: Float = 1f) {
    val foot = if (animal == Species.penguin) P.marigold else limb
    at(cx + x, cy + y, s, angle = turn + side * 9f) {
        if (animal == Species.penguin || animal == Species.froglet) {
            // Webbed.
            shape("M-9,14 Q-24,-4 -20,-13 Q-13,-19 -9,-10 Q-6,-22 0,-21 Q6,-22 9,-10 Q13,-19 20,-13 Q24,-4 9,14 Q0,20 -9,14Z", foot, rim)
            stroke("M0,8 V-10 M-4,8 L-12,-5 M4,8 L12,-5", fade(rim, 90), 2f)
        } else {
            oval(0f, 0f, 20f, 21f, foot, rim)
            oval(0f, 6f, 9.5f, 7.5f, rose)
            for (i in -1..1) oval(i * 9.5f, -8.5f - (1 - i * i) * 2.5f, 4f, 4.6f, rose)
        }
    }
}

/**
 * From the hip out to the knee and back in to an ear: the one that scratches. It goes over the ear, as an arm would.
 * On the floor it is nothing but what was there before, and it starts and ends as exactly that: a sole for whoever sits,
 * a foot for whoever has got up in the meantime, and some toes, or nothing at all, for somebody in a blanket.
 */
internal fun KidPainter.hindLeg() {
    val seat = if (baby) 1f else ease(r.sit * 2)
    val x = (if (baby) 25f else mix(if (toddler) 41f else 37f, if (big) 41f else 46f, seat)) + r.footRX
    val y = (if (baby) 300f else mix(neck + 90f * long, 285f, seat)) + r.footRY
    // Somebody on the way to another thing may have its foot anywhere by now. Without a scratch there is no knee in it.
    val up = ease(min(hypot(r.footRX, r.footRY) / 40f, 2.6f * r.scratch))
    val whole = if (baby) mix(r.toes, 1f, r.scratch) else 1f
    val thick = (if (baby) 21f else 25f) * whole
    // Whoever stands has its hips behind its shirt, and only the foot is left to be seen.
    val hip = max(seat, up)
    val hx = mix(x, 34f, hip)
    val hy = mix(y, if (baby) 288f else 279f, hip)
    joint.rewind()
    joint.moveTo(hx, hy)
    joint.cubicTo(x + 2f * up, mix(y, if (baby) 304f else 301f, up), x + 27f * up, mix(y, 296f, .66f * up), x, y)
    stroke(joint, rim, thick + 6f * whole)
    stroke(joint, limb, thick)
    at(x, y, whole, angle = r.footRA + if (baby) 0f else 9f * seat * (1 - up)) {
        val wide = if (baby) 17f else mix(25f, 20f, seat)
        val high = if (baby) 9.5f else mix(13f * long, 21f, seat)
        oval(0f, 0f, mix(wide, if (baby) 14.8f else 16.2f, up), mix(high, if (baby) 17.2f else 18.9f, up), limb, rim)
        // A baby's pads come into sight as its foot turns this way, and everybody's are gone once they stand on them.
        val pads = if (baby) .82f * up else mix(1.1f * seat, .9f, up)
        if (pads > .1f) at(0f, 0f, pads) {
            oval(0f, 5f, 8.5f, 7f, rose)
            for (i in -1..1) oval(i * 8.5f, -8.5f - (1 - i * i) * 2.5f, 3.6f, 4.4f, rose)
        }
    }
}

/** All there is to see of a bundled baby's legs. */
private fun KidPainter.toes(side: Int, x: Float, y: Float, turn: Float) {
    val foot = if (animal == Species.penguin) P.marigold else limb
    // Out from under the blanket and back again.
    at(side * 25f + x, 300f + y, r.toes, angle = turn) {
        oval(0f, 0f, 17f, 9.5f, foot, rim)
        stroke("M-4,4 L-4,7 M4,4 L4,7", rim, 2f)
    }
}

private fun KidPainter.torso() {
    val aside = if (away) 0f else turned * .3f
    if (baby) {
        shape("M-74,16 Q-66,-2 0,0 Q66,-2 74,16 Q78,101 0,105 Q-78,101 -74,16Z", sky, rim)
        if (away) stroke("M-70,46 Q0,66 70,46 M-69,62 Q0,84 69,62", card, 6f)
        else {
            shape("M-69,14 Q21,35 53,82 Q-5,136 -58,74Z", sage, rim)
            stroke("M-59,37 Q-14,46 39,92", card, 6f)
            star(-15f + aside, 73f, .85f, P.lemon, -17f, P.crust)
        }
    } else {
        shape(
            "M-40,4 Q0,-17 40,4 C52,24 86,84 0,83 C-86,84 -52,24 -40,4Z",
            face,
            rim,
            shader = traits.fur,
        )
        if (!away) at(aside, 0f) {
            oval(0f, 49f, 37f, 29f, P.milk, shader = traits.fleece)
            if (animal == Species.chinchilla && toddler) ruff()
            else if (toddler) {
                stroke("M-16,51 L-10,56 L-4,51 M5,51 L11,56 L17,51", fade(P.toast, 115), 2.7f)
                stroke("M-6,61 L0,66 L6,61", fade(P.toast, 115), 2.7f)
            }
        }
        if (!toddler) {
            shape("M-45,8 Q0,-6 45,8 L60,67 Q0,84 -60,67Z", if (big) P.grass else sage, rim)
            stroke("M-53,60 Q0,75 53,60", card, 3f)
            if (!away) at(aside, 0f, 1f - abs(aside) * .006f, 1f) {
                both { shape("M0,18 L45,9 Q33,42 0,32Z", P.milk, rim, 2.4f) }
                oval(0f, 37f, 3f, 3f, P.caramel, rim, 1.6f)
                if (big) star(26f, 46f, .52f, butter, 12f, rim)
            }
        }
    }
    if (gear == Accessory.tiny_overalls) {
        both { dash(32f, 8f, 28f, 53f, P.slate, 17f) }
        box(-48f, 37f, 96f, 44f, 15f, P.denim, rim)
        if (!away) {
            both { oval(28f, 39f, 5f, 5f, P.lemon, rim, 2f) }
            at(aside, 0f) {
                shape("M-16,50 H16 V66 Q0,79 -16,66Z", sky, P.slate, 2f)
                heart(0f, 60f, .56f, P.coral)
            }
        }
    }
}

internal fun KidPainter.scarf(lying: Boolean = false, tipped: Float = 0f) {
    if (lying) {
        // The end that hangs down lies flat on the floor instead, however far the head is [tipped].
        at(-46f, 18f, angle = -tipped) {
            shape("M0,-12 Q-28,-20 -55,-9 L-52,13 Q-24,7 2,12Z", P.coral, rim)
            stroke("M-44,-12 L-41,10 M-33,-15 L-31,7", butter, 5f)
        }
        stroke("M-48,12 Q0,30 48,12", rim, 25f)
        stroke("M-48,12 Q0,30 48,12", P.coral, 18f)
        stroke("M-22,15 L-25,27 M4,16 V29 M27,12 L31,24", butter, 5f)
        return
    }
    if (!hung) {
        shape("M-60,8 Q-24,20 -15,73 L-44,79 Q-39,48 -60,25Z", P.coral, rim)
        stroke("M-39,60 L-23,55", rim, 25f)
        stroke("M-39,60 L-23,55", P.coral, 18f)
        stroke("M-42,65 L-22,59", butter, 5f)
    }
    stroke("M-48,16 Q0,48 48,16", rim, 25f)
    stroke("M-48,16 Q0,48 48,16", P.coral, 18f)
    stroke("M-22,26 L-25,39 M4,26 V40 M27,22 L32,34", butter, 5f)
}

/** Upside down, the loose end of a scarf hangs past the cheek like everything else that isn't held. */
internal fun KidPainter.hangingScarf() {
    if (gear != Accessory.cozy_scarf) return
    at(0f, neck, traits.scale) {
        // An ear that comes down on that side pushes it along.
        at(74f, 2f, angle = max(0f, r.tilt) - .8f * r.lean) { at(-74f, -2f) {
            shape("M44,-2 Q92,6 99,-22 L101,-64 L127,-65 Q131,-4 104,18 Q80,34 46,26Z", P.coral, rim)
            stroke("M101,-50 L127,-51 M101,-38 L127,-39", butter, 5f)
        } }
    }
}

/** What hangs around a neck. Shoulders in a blanket of wings show no straps. */
internal fun KidPainter.collar() {
    at(0f, neck, 1f, long) {
        // A snake's chin rests lower, and there's less neck to go around.
        // Over folded wings it sits higher, or there would be nothing left of it to see.
        if (gear == Accessory.cozy_scarf) at(r.headX * .6f, if (snake) 9f else if (hung) -15f * traits.scale / long * (2 * r.wrap - 1).coerceIn(0f, 1f) else 0f, if (snake && !baby) .84f else 1f, 1f) { scarf() }
        if (gear == Accessory.explorer_pack && !away && !r.wrapped && (!snake || baby)) both { dash(43f, 19f, 37f, 53f, P.caramel, 8f) }
    }
}

/** What is held, and the paws that hold it. Whoever has wrapped its wings around itself has no hands free. */
internal fun KidPainter.hands() {
    if (r.wrapped) return
    // Her own tail, held like somebody else's hand.
    if (animal == Species.red_panda && r.reach >= .5f && !baby) hugged()
    if (r.prop != Prop.NONE) prop()
    if (snake) return // The tail does the rest.
    arm(-1, r.armL, r.armLX, r.armLY, r.swingL)
    arm(1, r.armR, r.armRX, r.armRY, r.swingR)
}

private fun KidPainter.arm(side: Int, reach: Float, x: Float, y: Float, swing: Float) {
    if (reach < .06f) {
        at(0f, neck, side.toFloat(), long) {
            // Hinged at the shoulder, with the elbow in no hurry.
            at(48f, 16f, angle = side * swing) { at(-48f, -16f) { relaxed(side) } }
        }
        return
    }
    val rest = if (animal == Species.froglet) 80f else if (animal == Species.penguin) 74f else 56f
    at(0f, neck) { limb(side, mix(side * rest, x, reach), mix(40f * long, y, reach)) }
}

/** Arms with nothing to do, as each of them was drawn. */
private fun KidPainter.relaxed(side: Int) {
    when {
        baby -> oval(54f, 40f, 17f, 19f, limb, rim)
        animal == Species.penguin ->
            at(46f, 19f, angle = if (toddler) -33f + 5f * sin(t * 2.55f) else 0f) {
                shape("M2,-1 Q30,7 28,45 Q6,40 -1,17Z", dark, rim)
                stroke("M9,7 Q18,15 20,23", fade(P.icing, 91), 3f)
            }
        toddler && !away && r.toes < .5f &&
            (animal == Species.bunny ||
                animal == Species.red_panda ||
                animal == Species.bear) -> {
            at(32f, 35f, angle = 55f) {
                oval(0f, 0f, 15f, 26f, limb, rim)
                stroke("M-5,15 L-6,22 M3,16 L4,23", rim, 2f)
            }
        }
        toddler && animal == Species.froglet -> {
            stroke("M44,27 Q78,67 86,42", rim, 22f)
            stroke("M44,27 Q78,67 86,42", face, 16f)
            for (j in -1..1) oval(86f + j * 8, 39f + j * j * 3, 5f, 6f, P.lime, rim, 2f)
        }
        else ->
            at(54f, 38f, angle = if (big) -25f else 15f) {
                oval(0f, 0f, 16f, 22f, limb, rim)
                stroke("M8,-13 Q13,-5 11,3", fade(P.icing, 73), 3f)
                stroke("M-4,12 L-3,19 M4,12 L5,19", rim, 2f)
            }
    }
}

/** An arm that goes somewhere: from the shoulder to ([x], [y]), with a round elbow if that is closer than it is long. */
internal fun KidPainter.limb(side: Int, x: Float, y: Float, sx: Float = side * 48f, sy: Float = (if (baby) 32f else 30f) * long) {
    val dx = x - sx
    val dy = y - sy
    val far = hypot(dx, dy)
    if (animal == Species.penguin) {
        // No elbow at all. It turns where it grows, and stretches as far as good manners allow. Close by, it hangs down.
        val turn = atan2(dy + max(0f, 26f - far), dx * side) * 57.29578f - 58f
        val long = (far / 50f).coerceIn(.95f, 1.5f)
        at(side * 44f, sy - 6f, side.toFloat(), 1f, side * turn) { at(0f, 0f, long * .96f, long) {
            shape("M-4,-3 Q31,5 30,46 Q5,41 -6,16Z", dark, rim)
            stroke("M8,6 Q18,15 21,26", fade(P.icing, 91), 3f)
        } }
        return
    }
    val slack = max(0f, 62f - far)
    joint.rewind()
    joint.moveTo(sx, sy)
    // Only an arm that goes up has a face to go around.
    val out = r.elbow * ((sy - y) / 60f).coerceIn(0f, 1f)
    joint.quadTo((sx + x) / 2 + side * (slack * .62f + out), (sy + y) / 2 + slack * .5f + .5f * out, x, y)
    if (animal == Species.froglet) {
        stroke(joint, rim, 23f)
        stroke(joint, face, 16f)
        val turn = atan2(dy, dx) + PI.toFloat() / 2
        at(x, y, angle = turn * 57.29578f) {
            oval(0f, 0f, 11f, 9f, face, rim, 2.4f)
            for (j in -1..1) oval(j * 8.5f, -8f + j * j * 4f, 5.4f, 6f, P.lime, rim, 2f)
        }
        return
    }
    val thick = if (baby) 24f else 28f
    stroke(joint, rim, thick + 6f)
    stroke(joint, limb, thick)
    // An open paw when it is held up, and a soft fist for everything else. Food is held, all the way up.
    val open = y < 2f && !away && r.prop.high == 0f && r.prop != Prop.HONEY && r.prop != Prop.BLOCKS
    val size = (if (open) 19f else 16.5f) * if (baby) .9f else 1f
    oval(x, y, size, size * .97f, limb, rim)
    if (open) {
        oval(x, y + 5f, 8f, 6f, rose)
        for (j in -1..1) oval(x + j * 7.5f, y - 5f + j * j * 2f, 3f, 4f, rose)
    } else {
        stroke("M-4,8 L-4,13 M4,8 L4,13", x, y, rim, 2f)
    }
}

/** The same tail as ever, brought round to the front. Whoever holds it has sat down already, and so has the tail. */
private fun KidPainter.hugged() {
    // The floor doesn't give way, so the round end is pushed up a little by it.
    at(0f, neck - 5f * long * r.sit, 1f, long) {
        at(6f, 46f, angle = 3f * sin(t * 1.7f)) {
            shape(traits.armful, face, rim, line * 2)
            shape(traits.armful, face)
            c.save()
            c.clipPath(traits.armful)
            stroke("M36,48 Q52,24 58,-10 M2,38 Q20,14 32,-26 M-30,22 Q-12,0 -2,-42 M-52,-8 Q-38,-22 -26,-54", dark, 13f)
            c.restore()
        }
    }
}
