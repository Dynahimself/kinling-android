package dev.dyna.kinling.ui

import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.ActivityOption
import dev.dyna.kinling.ui.theme.Pigment as P

/** Most options share their doodle with a feeling or a room. These few deserve their own. */
internal val ActivityOption.icon
    get() = if (id == "star_pasta" || id == "sun_basking_blanket" || id == "warm_towel_burrito") id else motif

private fun Sketch.steam(y: Float) = stroke("M-7,0 Q-12,-4 -7,-9 M5,0 Q10,-4 5,-9", y, P.slate, 2.2f)

private fun Sketch.bowl(color: Int, y: Float = 0f) = at(0f, y) {
    shape("M-21,0 H21 Q19,20 7,20 H-7 Q-19,20 -21,0Z", color, rim, 2.6f)
    stroke("M-14,8 Q-12,13 -8,15", fade(P.icing, 170), 2.6f)
}

/** A coin from the family jar: a heart instead of a head. */
internal fun Sketch.coin(x: Float = 0f, y: Float = 0f, s: Float = 1f) = at(x, y, s) {
    oval(0f, 1.8f, 19f, 19f, P.caramel, rim, 2.6f)
    oval(0f, -.6f, 18.4f, 18.4f, P.marigold)
    oval(0f, -.6f, 14f, 14f, P.lemon)
    heart(0f, 0f, .7f, P.apricot)
    stroke("M-14,-7 Q-10,-14 -3,-15.5", P.icing, 2.8f)
}

/** Meals, baths, naps and coins. Every option a drawer can show has a picture nobody else uses. */
internal fun Sketch.treat(tag: String?): Boolean {
    when (tag) {
        "coin", "coins_earned" -> coin()
        "jar" -> {
            for (i in 0..5) coin(-9f + i % 3 * 9f, 14f - i / 3 * 7f, .42f)
            coin(-3f, 1f, .42f)
            shape("M-15,-11 Q-20,-7 -20,0 V14 Q-20,21 -12,21 H12 Q20,21 20,14 V0 Q20,-7 15,-11Z", fade(P.dew, 70), rim, 2.6f)
            box(-15f, -19f, 30f, 8f, 3f, rose, rim, 2.5f)
            dash(-14f, -2f, -14f, 9f, fade(P.icing, 210), 3.4f)
        }
        "arcade" -> {
            shape("M-13,-9 H13 C24,-9 25,17 16,17 C10,17 10,9 6,9 H-6 C-10,9 -10,17 -16,17 C-25,17 -24,-9 -13,-9Z", lilac, rim, 2.6f)
            stroke("M-11,-4 V6 M-16,1 H-6", card, 4.4f)
            heart(11f, 1f, .52f, P.coral)
            stroke("M0,-9 Q0,-15 6,-15 Q11,-15 11,-20", rim, 2.4f)
        }
        "chart" -> {
            box(-20f, -18f, 40f, 37f, 6f, card, rim, 2.6f)
            box(-13f, 3f, 7f, 11f, 2f, P.lake)
            box(-3f, -4f, 7f, 18f, 2f, P.coral)
            box(7f, -11f, 7f, 25f, 2f, P.marigold)
            stroke("M-14,-4 L-2,-11 L5,-13", P.moss, 2.4f)
        }
        "sun", "sunbeam" -> {
            for (i in 0..7) at(0f, 0f, angle = i * 45f) {
                shape("M-4,-15 Q0,-25 4,-15Z", P.marigold, rim, 2f)
            }
            oval(0f, 0f, 13.5f, 13.5f, P.lemon, rim, 2.6f)
            both { oval(4.6f, -1.4f, 1.7f, 2.3f, rim); oval(8f, 3.4f, 2.4f, 1.6f, P.pink) }
            if (tag == "sun") stroke("M-3,4 Q0,7.4 3,4", rim, 1.9f)
            // The basker's sun has sunglasses, and no plans.
            else {
                both { shape("M0,-3 H10 Q10,3.4 5,3.4 Q1,3.4 0,-3Z", rim) }
                stroke("M-2,7 Q1,9 4,6.4", rim, 1.9f)
            }
        }
        "twilight" -> {
            c.save()
            c.clipPath(outline("M-20,0 A20,20 0 1 1 20,0 A20,20 0 1 1 -20,0Z"))
            box(-21f, -21f, 42f, 28f, 0f, P.dusk)
            box(-21f, -5f, 42f, 14f, 0f, P.pink)
            oval(0f, 8f, 11f, 11f, P.lemon, rim, 2.2f)
            box(-21f, 8f, 42f, 14f, 0f, P.twilight)
            stroke("M-10,14 H10 M-5,18 H5", P.pink, 2f)
            c.restore()
            oval(0f, 0f, 20f, 20f, 0, rim, 2.6f)
            star(9f, -10f, .3f, P.lemon, 10f)
        }
        "fig" -> {
            shape("M-3,-19 Q-1,-12 -7,-7 C-22,1 -21,20 -4,20 C11,20 13,3 3,-6 Q0,-11 2,-19Z", P.dusk, rim, 2.6f)
            stroke("M-14,5 Q-13,-1 -8,-4", fade(P.icing, 170), 2.6f)
            at(11f, 9f) {
                shape("M0,-13 C14,-10 13,11 0,11 C-13,11 -14,-10 0,-13Z", P.milk, rim, 2.4f)
                shape("M0,-6 C8,-4 8,7 0,7 C-8,7 -8,-4 0,-6Z", P.berry)
                for (i in 0..4) at(0f, 1f, angle = i * 72f) { dash(0f, -3f, 0f, -4.4f, P.lemon, 1.7f) }
            }
            leaf(0f, -15f, .42f, 58f, P.grass, rim)
        }
        "mango" -> {
            shape("M-19,3 C-20,-12 -4,-21 8,-16 C22,-10 21,8 9,15 C-3,21 -18,17 -19,3Z", P.marigold, rim, 2.6f)
            shape("M4,-15 C19,-13 21,4 11,12 Q15,-2 4,-15Z", P.coral)
            stroke("M-13,2 Q-13,-7 -6,-11", fade(P.icing, 190), 3f)
            leaf(7f, -14f, .42f, 52f, P.grass, rim)
            at(-5f, 14f, .9f) {
                shape("M-14,-4 Q0,-11 14,-4 Q10,9 0,9 Q-10,9 -14,-4Z", P.lemon, rim, 2.4f)
                stroke("M-7,-4 L-4,6 M0,-6 V7 M7,-4 L4,6 M-10,1 H10", P.marigold, 1.8f)
            }
        }
        "biscuit" -> {
            at(-5f, -5f, angle = -14f) {
                box(-13f, -11f, 26f, 23f, 6f, P.caramel, rim, 2.5f)
                stroke("M-7,-5 L-2,0 M1,-6 L6,-1 M-6,5 L-1,8 M5,4 L8,7", P.moss, 2.2f)
            }
            at(6f, 7f, angle = 11f) {
                box(-13f, -11f, 26f, 23f, 6f, P.toast, rim, 2.5f)
                heart(0f, 0f, .62f, P.moss)
                stroke("M-9,-6 L-6,-8 M7,7 L10,5", P.grass, 2.4f)
            }
        }
        "apple" -> {
            // Chips, not a whole one: three thin slices with a star of seeds.
            for (i in 0..2) at(-9f + i * 8f, -5f + i * 6f, angle = -16f + i * 9f) {
                oval(0f, 0f, 14f, 13f, P.coral, rim, 2.3f)
                oval(0f, 0f, 11.4f, 10.4f, P.milk)
                if (i == 2) for (k in 0..4) at(0f, 0f, angle = k * 72f) { oval(0f, -4.4f, 1.3f, 2.6f, P.crust) }
            }
        }
        "custard" -> {
            shape("M-13,-6 Q-12,-13 0,-13 Q12,-13 13,-6 L17,13 Q0,18 -17,13Z", P.lemon, rim, 2.6f)
            shape("M-13,-6 Q-12,-13 0,-13 Q12,-13 13,-6 L14,0 Q11,5 8,0 Q4,8 0,0 Q-4,5 -7,0 Q-11,4 -14,0Z", P.caramel, rim, 2.2f)
            both { oval(5f, 7f, 1.6f, 2f, rim); oval(9f, 10f, 2.2f, 1.4f, P.pink) }
            stroke("M-2,9 Q0,11.4 2,9", rim, 1.7f)
            stroke("M-21,17 H21", rim, 3f)
        }
        "soup" -> {
            steam(-12f)
            bowl(peach)
            oval(0f, 0f, 21f, 6.4f, P.marigold, rim, 2.4f)
            oval(-8f, -1f, 3.4f, 1.8f, P.lemon)
            oval(5f, 1.4f, 4.4f, 1.8f, P.lemon)
            stroke("M-1,-2 L3,-3 M10,-2 L12,-1", P.moss, 2.2f)
        }
        "muffin" -> {
            shape("M-14,3 H14 L10,20 H-10Z", rose, rim, 2.5f)
            stroke("M-7,5 L-5,18 M0,5 V18 M7,5 L5,18", fade(P.berry, 150), 1.9f)
            shape("M-15,5 C-24,-2 -15,-11 -11,-11 C-8,-21 9,-21 11,-11 C17,-11 23,-1 15,5 Q0,9 -15,5Z", P.toast, rim, 2.6f)
            stroke("M-10,-4 L-7,-6 M3,0 L7,-1 M9,-6 L11,-4", P.apricot, 2.8f)
            for (i in 0..2) at(0f, -12f, angle = i * 120f) { oval(0f, -5f, 3.8f, 4.4f, P.grass, rim, 1.7f) }
        }
        "fish" -> {
            shape("M11,0 L22,-10 Q18,0 22,10Z", P.coral, rim, 2.4f)
            shape("M-21,1 C-16,-14 6,-15 14,0 C6,16 -15,15 -21,1Z", P.coral, rim, 2.6f)
            shape("M-18,4 C-10,14 4,13 12,3 Q-3,9 -18,4Z", P.milk)
            stroke("M-5,-8 Q-1,0 -5,8 M2,-7 Q6,0 2,7", fade(P.icing, 210), 2.2f)
            oval(-13f, -2f, 1.9f, 2.4f, rim)
            shape("M-2,-11 Q3,-19 8,-11Z", P.pink, rim, 2f)
        }
        "clam" -> {
            shape("M-19,3 Q0,21 19,3 Q14,17 0,18 Q-14,17 -19,3Z", P.dusk, rim, 2.5f)
            shape("M-21,4 Q-24,-3 -17,-7 Q-15,-15 -8,-14 Q0,-22 8,-14 Q15,-15 17,-7 Q24,-3 21,4 Q0,13 -21,4Z", rose, rim, 2.6f)
            stroke("M-3,7 L-12,-7 M0,7 V-11 M3,7 L12,-7", P.berry, 2f)
            oval(0f, 9f, 4.6f, 4.6f, P.icing, rim, 1.8f)
        }
        "popsicle" -> at(0f, 0f, angle = 12f) {
            box(-3f, 10f, 6f, 14f, 3f, P.toast, rim, 2.2f)
            box(-12f, -22f, 24f, 34f, 11f, P.dew, rim, 2.6f)
            shape("M-8,-5 C-4,-12 4,-11 6,-5 L10,-9 V0 L6,-4 C4,2 -4,2 -8,-5Z", P.denim)
            oval(-4f, -6f, 1.2f, 1.5f, rim)
            stroke("M-7,-13 Q-6,-17 -2,-18", P.icing, 2.8f)
            stroke("M-7,5 H7", fade(P.icing, 190), 3f)
        }
        "jelly" -> {
            shape("M-16,12 C-17,-3 -11,-14 0,-14 C11,-14 17,-3 16,12Z", fade(P.lime, 225), rim, 2.6f)
            oval(-5f, 2f, 4f, 4f, P.berry)
            oval(5f, -4f, 3.4f, 3.4f, P.dusk)
            oval(6f, 7f, 3f, 3f, P.berry)
            stroke("M-10,3 Q-9,-6 -3,-9", P.icing, 2.8f)
            oval(0f, 14f, 22f, 5f, P.moss, rim, 2.4f)
            shape("M4,15 L20,9 L19,17Z", card)
        }
        "toast" -> {
            shape("M-19,3 C-26,-12 -13,-19 -5,-15 C4,-21 17,-13 11,3 V17 H-19Z", P.toast, rim, 2.6f)
            box(-14f, -9f, 21f, 22f, 4f, P.milk)
            box(-8f, -3f, 9f, 9f, 2f, P.lemon, P.marigold, 1.6f)
            shape("M9,2 H22 L20,20 H11Z", fade(P.dew, 235), rim, 2.4f)
            stroke("M12,8 H19", P.icing, 2.2f)
        }
        "star_pasta" -> {
            star(-8f, -7f, .56f, P.lemon, -14f, rim)
            star(8f, -8f, .56f, P.marigold, 16f, rim)
            star(0f, -13f, .56f, P.lemon, 4f, rim)
            bowl(P.coral, 1f)
            oval(0f, 1f, 21f, 4.4f, P.rust, rim, 2.4f)
            star(-9f, 1f, .38f, P.lemon, 20f)
            star(7f, 0f, .38f, P.lemon, -10f)
        }
        "bubbles" -> {
            both { shape("M12,15 L17,22 L9,20Z", P.caramel, rim, 2f) }
            shape("M-22,-1 H22 Q21,18 8,18 H-8 Q-21,18 -22,-1Z", rose, rim, 2.6f)
            for (i in 0..4) oval(-16f + i * 8f, -4f - i % 2 * 5f, 7f, 7f, card, fade(P.lake, 130), 1.8f)
            bubble(-9f, -17f, .38f)
            bubble(12f, -18f, .27f)
        }
        "dust" -> {
            bowl(P.dusk, 3f)
            shape("M-20,3 Q-13,-9 -6,-7 Q0,-14 7,-7 Q14,-8 20,3 Q0,9 -20,3Z", P.milk, rim, 2.4f)
            oval(-13f, -13f, 4.4f, 3.6f, P.milk, rim, 1.7f)
            oval(13f, -14f, 5.4f, 4.4f, P.milk, rim, 1.7f)
            shine(0f, -18f, .42f, P.marigold)
            stroke("M-9,0 H-6 M2,-3 H5 M9,1 H12", P.caramel, 2f)
        }
        "mist" -> {
            shape("M-13,-1 Q-22,-3 -18,-11 Q-14,-19 -5,-15 Q3,-23 11,-15 Q21,-15 19,-6 Q17,0 10,-1Z", card, rim, 2.5f)
            for (i in 0..2) at(-10f + i * 10f, 7f + i % 2 * 2f, .8f) {
                shape("M0,-6 C6,1 5,7 0,7 C-5,7 -6,1 0,-6Z", P.dew, rim, 2.4f)
            }
            box(-19f, 15f, 38f, 8f, 4f, peach, rim, 2.4f)
            dash(-9f, 16f, -9f, 22f, P.coral, 2.4f)
            dash(9f, 16f, 9f, 22f, P.coral, 2.4f)
        }
        "washcloth" -> {
            shape("M-19,-12 Q-6,-18 4,-13 Q14,-9 19,-14 V9 Q9,16 -2,10 Q-12,6 -19,12Z", sky, rim, 2.6f)
            stroke("M-14,-7 Q-4,-11 4,-7 Q11,-4 15,-7", P.icing, 2.4f)
            stroke("M-14,6 Q-6,2 1,5 Q9,9 15,5", P.icing, 2.4f)
            shape("M8,6 C15,14 14,22 8,22 C2,22 1,14 8,6Z", P.dew, rim, 2.3f)
        }
        "warm_towel_burrito" -> {
            shape("M-15,-4 C-15,-20 15,-20 15,-4 L18,10 Q12,22 0,22 Q-12,22 -18,10Z", P.apricot, rim, 2.6f)
            oval(0f, -5f, 9.5f, 8.6f, P.milk, rim, 2.3f)
            both { oval(3.6f, -5f, 1.3f, 1.9f, rim); oval(6f, -1.6f, 2f, 1.3f, P.pink) }
            stroke("M-1.6,-1.8 Q0,-.2 1.6,-1.8", rim, 1.6f)
            stroke("M-16,9 Q2,2 14,18 M-17,4 Q-4,-1 3,5", P.icing, 2.8f)
        }
        "roost" -> {
            dash(-22f, -18f, 22f, -18f, P.crust, 5f)
            both { dash(6f, -18f, 6f, -11f, rim, 2.6f) }
            shape("M-11,-11 Q0,-15 11,-11 Q18,2 11,14 Q0,23 -11,14 Q-18,2 -11,-11Z", lilac, rim, 2.6f)
            stroke("M-9,-8 Q3,0 1,18 M9,-8 Q5,-3 3,1", P.dusk, 2.4f)
            // Upside down, so the ears point at the floor.
            oval(0f, 12f, 8f, 7f, P.dusk, rim, 2.3f)
            both { shape("M3,17 L9,23 L9,14Z", P.dusk, rim, 2f); stroke("M2,12 Q3.6,14 5.4,12", rim, 1.6f) }
        }
        "sun_basking_blanket" -> {
            for (i in 0..4) at(0f, -3f, angle = -72f + i * 36f) { dash(0f, -14f, 0f, -19f, P.marigold, 3.6f) }
            shape("M-11,-1 A11,11 0 0 1 11,-1Z", P.lemon, rim, 2.5f)
            shape("M-21,0 Q0,-6 21,0 L23,16 Q0,22 -23,16Z", P.apricot, rim, 2.6f)
            stroke("M-17,5 Q0,0 17,5 M-18,11 Q0,6 18,11", P.lemon, 2.8f)
        }
        else -> return false
    }
    return true
}
