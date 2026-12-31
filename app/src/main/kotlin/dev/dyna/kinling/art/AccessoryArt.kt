package dev.dyna.kinling.art

import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Pigment as P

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

private fun KidPainter.tail() {
    when (animal) {
        Species.red_panda,
        Species.fox ->
            at(0f, 0f, angle = sway * 2f) {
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
            }
        Species.kitten,
        Species.puppy,
        Species.otter -> {
            val tail = "M28,78 Q110,94 101,46 Q96,23 117,25"
            stroke(tail, rim, 28f)
            stroke(tail, face, 21f)
            if (animal == Species.kitten) stroke("M100,41 L106,30 M90,75 L96,68", dark, 19f)
        }
        Species.bunny -> oval(60f, 66f, 25f, 25f, P.icing, rim)
        Species.chinchilla -> cloudTail()
        else -> Unit
    }
}

internal fun KidPainter.pack() {
    box(-88f, 12f, 63f, 68f, 18f, P.caramel, rim)
    box(-93f, 39f, 26f, 35f, 6f, P.toast, rim)
    dash(-85f, 16f, -85f, 35f, P.milk, 5f)
    box(-96f, 3f, 45f, 14f, 7f, sage, rim)
}

internal fun KidPainter.body() {
    if (!baby) tail()
    if (animal == Species.bat) wings(tailUp)
    if (gear == Accessory.explorer_pack) pack()
    if (baby) {
        shape("M-74,16 Q-66,-2 0,0 Q66,-2 74,16 Q78,101 0,105 Q-78,101 -74,16Z", sky, rim)
        shape("M-69,14 Q21,35 53,82 Q-5,136 -58,74Z", sage, rim)
        stroke("M-59,37 Q-14,46 39,92", card, 6f)
        star(-15f, 73f, .85f, P.lemon, -17f, P.crust)
    } else {
        both {
            val foot = if (animal == Species.penguin) P.marigold else limb
            at(if (toddler) 37f else 33f, 86f, angle = if (big) -9f else 0f) {
                box(-17f, -27f, 35f, 41f, 13f, limb, rim)
                oval(4f, 4f, 25f, 13f, foot, rim)
                if (toddler) oval(6f, -6f, 10f, 5f, fade(rose, 170))
                stroke("M-10,3 Q-5,-4 2,-4", fade(P.icing, 84), 2f)
                stroke("M6,11 L7,14 M14,10 L15,12", rim, 2f)
            }
        }
        shape(
            "M-40,4 Q0,-17 40,4 C52,24 86,84 0,83 C-86,84 -52,24 -40,4Z",
            face,
            rim,
            shader = traits.fur,
        )
        oval(0f, 49f, 37f, 29f, P.milk, shader = traits.fleece)
        if (animal == Species.chinchilla && toddler) ruff()
        else if (toddler) {
            stroke("M-16,51 L-10,56 L-4,51 M5,51 L11,56 L17,51", fade(P.toast, 115), 2.7f)
            stroke("M-6,61 L0,66 L6,61", fade(P.toast, 115), 2.7f)
        }
        if (!toddler) {
            shape("M-45,8 Q0,-6 45,8 L60,67 Q0,84 -60,67Z", if (big) P.grass else sage, rim)
            stroke("M-53,60 Q0,75 53,60", card, 3f)
            both { shape("M0,18 L45,9 Q33,42 0,32Z", P.milk, rim, 2.4f) }
            oval(0f, 37f, 3f, 3f, P.caramel, rim, 1.6f)
            if (big) star(26f, 46f, .52f, butter, 12f, rim)
        }
    }
    if (gear == Accessory.tiny_overalls) {
        both { dash(32f, 8f, 28f, 53f, P.slate, 17f) }
        box(-48f, 37f, 96f, 44f, 15f, P.denim, rim)
        both { oval(28f, 39f, 5f, 5f, P.lemon, rim, 2f) }
        shape("M-16,50 H16 V66 Q0,79 -16,66Z", sky, P.slate, 2f)
        heart(0f, 60f, .56f, P.coral)
    }
}

internal fun KidPainter.paws() {
    // A snake's chin rests lower, and there's less neck to go around.
    if (gear == Accessory.cozy_scarf) at(0f, if (snake) (if (sleepy) 17f else 9f) else 0f, if (snake && !baby) .84f else 1f, 1f) {
        shape("M-60,8 Q-24,20 -15,73 L-44,79 Q-39,48 -60,25Z", P.coral, rim)
        stroke("M-39,60 L-23,55 M-48,16 Q0,48 48,16", rim, 25f)
        stroke("M-39,60 L-23,55 M-48,16 Q0,48 48,16", P.coral, 18f)
        stroke("M-42,65 L-22,59 M-22,26 L-25,39 M4,26 V40 M27,22 L32,34", butter, 5f)
    }
    if (gear == Accessory.explorer_pack && (!snake || baby)) both { dash(43f, 19f, 37f, 53f, P.caramel, 8f) }
    val holding =
        pose == Pose.cuddle ||
            pose == Pose.eat ||
            pose == Pose.draw ||
            (animal == Species.otter && pose == Pose.idle)
    val greeter = animal == Species.panda || animal == Species.fox || animal == Species.puppy
    if (holding)
        at(0f, if (pose == Pose.eat) 5f else 46f) {
            when (pose) {
                Pose.eat -> {
                    oval(0f, 0f, 30f, 27f, P.coral, rim)
                    leaf(-1f, -22f, .61f, 60f)
                    stroke("M-21,-7 Q-17,-15 -12,-14", P.milk, 4f)
                }
                Pose.draw -> {
                    box(-40f, -14f, 80f, 44f, 6f, card, rim)
                    daisy(0f, 5f, .89f, rose)
                    dash(9f, 4f, 50f, -20f, P.berry, 8f)
                }
                Pose.cuddle -> heart(0f, 0f, 2.6f, P.coral, -5f, rim)
                else -> {
                    oval(0f, 0f, 31f, 22f, P.lake, rim)
                    oval(-2f, -4f, 25f, 15f, P.dew)
                    shine(-7f, -7f, .94f)
                    oval(6f, -10f, 3f, 3f, P.icing)
                }
            }
        }
    if (snake) return // The tail does the rest.
    for (i in -1..1 step 2) at(0f, 0f, i.toFloat(), 1f) {
        val up =
            !sleepy &&
                !holding &&
                (pose == Pose.splash ||
                    pose == Pose.bounce ||
                    (i == -1 && (pose == Pose.wave || (toddler && pose == Pose.idle && greeter))))
        when {
            pose == Pose.peek || pose == Pose.think && i == 1 -> {
                val x = if (pose == Pose.peek) 53f else 20f
                val y = if (pose == Pose.peek) -27f else 3f
                dash(49f, 34f, x, y, rim, 35f)
                dash(49f, 34f, x, y, limb, 29f)
                oval(x, y, 18f, 19f, limb, rim)
            }
            holding -> {
                val y = if (pose == Pose.eat) 17f else 53f
                dash(52f, 31f, 34f, y, rim, 34f)
                dash(52f, 31f, 34f, y, limb, 28f)
                oval(33f, y, 16f, 15f, limb, rim)
            }
            up ->
                at(51f, 22f, angle = sway * 8f) {
                    stroke("M0,9 Q23,9 38,-22", rim, 34f)
                    stroke("M0,9 Q23,9 38,-22", limb, 27f)
                    oval(41f, -25f, 20f, 20f, limb, rim)
                    oval(41f, -20f, 8f, 6f, rose)
                    for (j in -1..1) oval(41f + j * 8f, -30f + j * j * 2f, 3f, 4f, rose)
                }
            baby -> oval(54f, 40f, 17f, 19f, limb, rim)
            animal == Species.penguin ->
                at(46f, 19f, angle = if (toddler) -33f + sway * 5 else 0f) {
                    shape("M2,-1 Q30,7 28,45 Q6,40 -1,17Z", dark, rim)
                    stroke("M9,7 Q18,15 20,23", fade(P.icing, 91), 3f)
                }
            toddler &&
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
}
