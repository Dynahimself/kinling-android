package dev.dyna.kinling.art

import android.graphics.Canvas
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

/** Same renderer for Compose, a widget bitmap or a gallery sheet. Time is in seconds. */
class KinlingArt(portrait: Portrait, palette: Palette) {
    private val artist = KidPainter(palette, portrait)

    /** Turn the eyes toward something. Each axis runs from -1 to 1. */
    fun look(x: Float, y: Float) {
        artist.lookX = x.coerceIn(-1f, 1f) * 4.6f
        artist.lookY = y.coerceIn(-1f, 1f) * 4f
    }

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        time: Float = 0f,
        closeUp: Boolean = false,
    ) {
        artist.c = canvas
        val scale = min(width, height) / if (closeUp) 260f else 340f
        artist.at(width / 2, height / 2, scale) {
            artist.at(0f, if (closeUp) -141f else -170f) { artist.paint(time) }
        }
    }
}

@Composable
fun Kinling(
    portrait: Portrait,
    modifier: Modifier,
    seconds: FloatState? = null,
    closeUp: Boolean = false,
) {
    val colors = palette
    val art = remember(portrait, colors) { KinlingArt(portrait, colors) }
    val description =
        "${portrait.mood} ${portrait.species.name.replace('_', ' ')}, ${portrait.stage.name.replace('_', ' ')}"
    var onScreen by remember { mutableStateOf(true) }
    val clock = seconds ?: artClock(onScreen)
    val placement =
        if (seconds != null) modifier
        else
            modifier.onGloballyPositioned {
                onScreen = it.isAttached && !it.boundsInWindow().isEmpty
            }
    Canvas(placement.semantics { contentDescription = description }) {
        art.draw(
            drawContext.canvas.nativeCanvas,
            size.width,
            size.height,
            clock.floatValue,
            closeUp,
        )
    }
}

internal class KidPainter(p: Palette, val kid: Portrait) : Sketch(p, scene = true) {
    val traits = SpeciesTraits(kid)
    val animal = kid.species
    val baby = kid.stage == Stage.baby
    val toddler = kid.stage == Stage.toddler
    val big = kid.stage == Stage.big_kid
    val mood = kid.mood
    val pose = kid.pose
    val gear = kid.accessory
    val face = traits.face
    val dark = traits.dark
    val limb =
        when (animal) {
            Species.panda,
            Species.red_panda,
            Species.penguin,
            Species.bat -> dark
            Species.chinchilla -> tint(face, P.pink, .2f)
            else -> face
        }
    val sleepy = pose == Pose.sleep || mood == Mood.sleepy
    private val iris = wash(P.eyeliner, P.crust, 0f, 16f)
    private val halo =
        android.graphics.RadialGradient(
            0f,
            175f,
            160f,
            fade(butter, if (p.isDark) 84 else 225),
            fade(butter, 0),
            android.graphics.Shader.TileMode.CLAMP,
        )
    /** The night is as dark as a panda's ears, so there a little light stands behind everybody. */
    private val backlight =
        if (!p.isDark) null
        else android.graphics.RadialGradient(0f, 165f, 152f, intArrayOf(fade(p.paints.lamp.toArgb(), 104), fade(p.paints.lamp.toArgb(), 66), fade(p.paints.lamp.toArgb(), 0)),
            floatArrayOf(0f, .55f, 1f), android.graphics.Shader.TileMode.CLAMP)
    private val shell = wash(P.icing, tint(face, peach, .53f), -96f, 88f)
    private val cheek =
        android.graphics.RadialGradient(
            0f,
            0f,
            18f,
            fade(P.pink, 230),
            fade(P.pink, 10),
            android.graphics.Shader.TileMode.CLAMP,
        )
    val snake = animal == Species.snake
    val neck = traits.chin + traits.scale * 52f
    /** Something is held up, waved or cheered with. Tails and wings follow. */
    val lifted =
        !sleepy && (pose == Pose.wave || pose == Pose.bounce || pose == Pose.splash || mood == Mood.excited)
    val tailInFront =
        pose == Pose.eat || pose == Pose.draw || pose == Pose.cuddle || pose == Pose.think
    val tailUp = lifted && !tailInFront && pose != Pose.peek
    /** How high the thing in our paws is, in the kid's own coordinates. */
    val grip = neck + (if (pose == Pose.eat) 5f else 46f) * (304f - neck) / 100f
    val tail = if (snake) tailOutline() else android.graphics.Path()
    var sway = 0f
    var blink = false
    var lookX = 0f
    var lookY = 0f

    fun paint(t: Float) {
        sway = sin(t * 2.55f)
        blink = t % 4.8f in 4.55f..4.71f
        val bounce = if (pose == Pose.bounce) abs(sin(t * 5.4f)) * 12 else 0f
        if (backlight != null && kid.stage != Stage.egg) oval(0f, 165f, 152f, 152f, P.icing, shader = backlight)
        oval(0f, 306f, 112f - bounce, 14f, fade(ink, 22))
        oval(0f, 305f, 78f - bounce, 8f, fade(ink, 26))
        if (kid.stage == Stage.egg) {
            egg()
            return
        }
        val tilt =
            when {
                pose == Pose.peek -> -13f
                pose == Pose.think || mood == Mood.curious -> 10f
                sleepy -> -7f
                mood == Mood.proud -> -5f
                toddler && animal == Species.bunny -> 3f
                toddler && animal == Species.puppy -> 6f
                toddler && animal == Species.red_panda -> -6f
                toddler -> -3.5f
                else -> 0f
            }
        at(if (pose == Pose.peek) -13f else 0f, -bounce) {
            if (snake && baby && !tailInFront) snakeTail()
            if (snake && !baby) coils() else at(0f, neck, 1f, (304f - neck) / 100f) { body() }
            val nod = if (!snake || baby) 0f else if (pose == Pose.peek) 12f else if (sleepy) 7f else 0f
            at(0f, traits.chin + nod + sway * 2f, traits.scale, angle = tilt + sway * .85f) {
                head()
                headwear()
            }
            at(0f, neck, 1f, (304f - neck) / 100f) { paws() }
            if (snake && tailInFront) snakeTail()
            if (snake && pose == Pose.peek) hidingCoil()
            effects()
        }
    }

    private fun egg() {
        oval(0f, 175f, 160f, 160f, P.icing, shader = halo)
        oval(0f, 244f, 120f, 36f, P.toast, rim)
        at(0f, 173f, angle = sway * (if (kid.xp >= 40) 4f else 1.3f)) {
            shape(
                "M-83,20 C-84,-30 -43,-110 0,-110 C48,-110 83,-25 83,20 C83,121 -83,121 -83,20Z",
                face,
                rim,
                shader = shell,
            )
            stroke("M-57,-26 Q-44,-66 -19,-78", P.icing, 9f)
            for (i in 0..19) {
                val y = (i * 37 % 135 - 76).toFloat()
                val x = (i * 79 % 115 - 56).toFloat()
                if (x * x + y * y > 880)
                    oval(x, y, 3f + i % 5, 3f + i % 6, fade(if (i % 2 == 0) dark else P.pink, 95))
            }
            heart(0f, 8f, 2f, P.coral, -8f)
            if (kid.xp >= 35) stroke("M18,-105 L7,-89 L22,-82 L5,-62 L13,-54", rim, 4f)
        }
        shape(
            "M-118,244 Q0,269 118,244 Q107,301 71,304 Q0,315 -71,304 Q-107,300 -118,244Z",
            P.toast,
            rim,
        )
        for (i in -4..4) {
            dash(i * 20f - 8f, 263f, i * 20f + 8f, 294f, fade(P.crust, 120), 6f)
            dash(i * 20f + 8f, 263f, i * 20f - 8f, 294f, P.milk, 4f)
        }
        stroke("M-118,246 Q0,284 118,246", rim, 29f)
        stroke("M-118,246 Q0,284 118,246", sage, 23f)
        for (i in -5..5) dash(
            i * 21f - 2f,
            260f - i * i * .6f,
            i * 21f + 3f,
            270f - i * i * .6f,
            card,
            3f,
        )
        at(0f, 265f, .93f) { bow() }
        both {
            at(85f, 238f, .75f) {
                leaf(0f, 0f, .96f, 39f)
                leaf(0f, 0f, .9f, -40f, sage)
                daisy(0f, 0f, .82f)
            }
        }
        shine(-89f, 108f + sway * 3f, 1.3f, P.marigold)
        shine(93f, 156f - sway * 3f, 1f, P.marigold)
    }

    private fun ears() {
        when (animal) {
            Species.bunny -> {
                // Even a curious tilt or a jump needs a little air above the tips.
                val length = if (baby) .91f else if (toddler && pose != Pose.bounce) .82f else .7f
                at(-46f, -51f, 1f, length, -19f + sway * 2) {
                    shape("M-16,7 C-38,-31 -25,-100 5,-96 C35,-91 26,-31 18,7Z", face, rim)
                    shape("M-7,-5 Q-22,-79 3,-81 Q19,-80 8,-10Z", rose)
                }
                shape(
                    "M30,-49 C37,-140 111,-139 116,-64 C118,-28 76,-28 76,-67 Q68,-71 65,-37Z",
                    face,
                    rim,
                )
                shape("M42,-51 Q51,-103 78,-88 Q64,-83 58,-44Z", rose)
                stroke("M76,-63 Q76,-79 82,-84", rim, 3f)
            }
            Species.fox,
            Species.kitten,
            Species.red_panda ->
                both {
                    val fox = animal == Species.fox
                    at(
                        58f,
                        -41f,
                        if (fox) 1.05f else .88f,
                        if (fox && !big && pose != Pose.bounce) 1.08f else .86f,
                        8f,
                    ) {
                        shape(
                            "M-40,-10 C-35,-43 15,-83 26,-78 Q48,-72 30,14Z",
                            if (animal == Species.red_panda) P.milk else face,
                            rim,
                        )
                        if (fox)
                            shape("M-2,-64 Q18,-81 26,-76 Q36,-74 35,-39 Q25,-61 -2,-64Z", dark)
                        shape(
                            "M-20,-12 Q-7,-39 19,-55 Q30,-31 17,-3Z",
                            if (animal == Species.red_panda) dark else P.pink,
                        )
                        shape("M0,-6 L4,-32 L11,-18 L20,-24 L16,-4Z", P.milk)
                    }
                }
            Species.puppy ->
                both {
                    shape("M38,-60 Q112,-92 120,9 Q118,61 74,46 Q52,8 38,-60Z", dark, rim)
                    stroke("M84,-46 Q106,-28 106,4", fade(P.milk, 102), 8f)
                }
            Species.bat -> batEars()
            Species.chinchilla -> chinchillaEars()
            Species.penguin,
            Species.froglet,
            Species.snake -> Unit
            else ->
                both {
                    val panda = animal == Species.panda
                    val radius = if (animal == Species.otter) 23f else 34f
                    at(
                        if (animal == Species.otter) 78f else 67f,
                        if (animal == Species.otter) -39f else -54f,
                    ) {
                        oval(0f, 0f, radius, radius, if (panda) dark else face, rim)
                        oval(
                            0f,
                            1f,
                            radius * .61f,
                            radius * .59f,
                            if (panda) tint(dark, rose, .28f) else rose,
                        )
                        stroke("M-10,-12 Q-2,-20 6,-15", fade(P.icing, 95), 4f)
                    }
                }
        }
    }

    private fun head() {
        ears()
        val outline =
            when (animal) {
                Species.fox,
                Species.red_panda,
                Species.kitten ->
                    "M-90,-2 C-80,-104 80,-104 90,-2 L105,13 L98,16 L108,29 Q84,76 0,77 Q-84,76 -108,29 L-98,16 L-105,13Z"
                Species.froglet ->
                    "M-93,-16 C-107,-89 -49,-104 -22,-64 Q0,-69 22,-64 C50,-104 107,-89 93,-16 C141,105 -141,105 -93,-16Z"
                Species.chinchilla ->
                    "M-91,-8 C-88,-101 88,-101 91,-8 Q102,-1 99,10 Q113,17 107,31 Q114,45 100,51 Q96,67 79,65 Q66,79 48,72 Q0,86 -48,72 Q-66,79 -79,65 Q-96,67 -100,51 Q-114,45 -107,31 Q-113,17 -99,10 Q-102,-1 -91,-8Z"
                Species.snake ->
                    "M-91,-2 C-88,-100 88,-100 91,-2 C105,42 74,77 0,77 C-74,77 -105,42 -91,-2Z"
                else -> "M-96,9 C-96,-105 94,-107 96,9 C105,99 -105,99 -96,9Z"
            }
        if (candy) stroke(outline, P.icing, 15f)
        shape(outline, face, rim, shader = traits.fur)
        if (animal != Species.froglet) {
            stroke("M-70,-35 Q-50,-62 -16,-65", fade(P.icing, 115), 7f)
            stroke("M-32,-57 L-21,-59", fade(P.icing, 90), 3f)
        }
        when (animal) {
            Species.panda ->
                both {
                    at(43f, 9f, angle = -32f) {
                        oval(0f, 0f, 26.5f, 34f, dark, shader = traits.velvet)
                        stroke("M-12,-21 Q1,-33 15,-19", fade(P.icing, 35), 4f)
                    }
                }
            Species.fox,
            Species.red_panda -> {
                shape(
                    "M-103,25 Q-69,4 -38,21 Q0,44 38,21 Q69,4 103,25 Q76,74 0,75 Q-76,74 -103,25Z",
                    P.icing,
                    shader = traits.fleece,
                )
                if (animal == Species.red_panda)
                    both {
                        shape("M22,-21 Q30,-47 58,-31 Q67,-22 56,-18 Q38,-25 22,-12Z", P.milk)
                        shape("M50,21 Q63,21 81,27 L65,46 L58,41 L56,51 Q40,35 50,21Z", dark)
                        stroke("M72,-10 L89,2 M75,-2 L83,6", P.milk, 5f)
                    }
                else {
                    shape("M-12,15 Q-4,-22 0,-38 Q4,-22 12,15 L22,33 H-22Z", P.milk)
                }
            }
            Species.penguin ->
                shape(
                    "M0,-30 C-66,-99 -117,53 -41,66 Q0,80 41,66 C117,53 66,-99 0,-30Z",
                    P.icing,
                    shader = traits.fleece,
                )
            Species.puppy -> shape("M13,-42 C35,-89 94,-29 80,8 Q70,41 32,30 Q1,16 13,-42Z", dark)
            Species.kitten -> {
                both { stroke("M78,1 L91,-3 M82,16 L92,14 M27,-63 L19,-43", dark, 8f) }
                stroke("M0,-69 L0,-39", dark, 11f)
            }
            Species.otter ->
                shape("M-86,16 Q-71,3 -40,24 Q0,9 40,24 Q71,3 86,16 C85,90 -85,90 -86,16Z", P.milk)
            Species.froglet -> {
                oval(0f, 39f, 67f, 22f, fade(P.lime, 160))
                both {
                    oval(79f, -1f, 5f, 4f, dark)
                    oval(68f, 4f, 3f, 3f, dark)
                }
            }
            Species.bat -> batFace()
            Species.chinchilla -> chinchillaFace()
            Species.snake -> snakeFace()
            else -> Unit
        }
        val smooth = animal == Species.froglet || snake
        // Short guard hairs and pale tufts break up each coat without obscuring the markings.
        if (!smooth && animal != Species.penguin)
            both {
                val glint =
                    fade(
                        if (animal == Species.panda || animal == Species.bunny) dark else P.milk,
                        92,
                    )
                stroke("M65,-29 L71,-21 M72,-30 L78,-21", glint, 2.4f)
                if (animal == Species.bear || animal == Species.otter || animal == Species.puppy) {
                    stroke("M21,-43 L26,-37 L31,-44", fade(P.milk, 140), 3f)
                }
            }
        if (
            animal == Species.penguin ||
                big && !smooth && animal != Species.panda && animal != Species.bat && animal != Species.chinchilla ||
                (animal == Species.kitten && !baby)
        ) {
            shape("M-24,-66 Q-12,-75 -22,-89 Q-5,-91 7,-78 L13,-94 Q33,-86 20,-64", face, rim)
            stroke("M1,-75 L-7,-81", fade(P.icing, 122), 4f)
        }
        if (gear == Accessory.none && (animal == Species.panda || animal == Species.froglet)) {
            val y = if (animal == Species.panda) -71f else -63f
            leaf(0f, y, .87f, -56f, P.lime, P.moss)
            leaf(0f, y, 1.02f, 40f, P.grass, P.moss)
            if (animal == Species.froglet) daisy(3f, y - 1f, .66f)
        }
        expression()
    }

    private fun expression() {
        val frog = animal == Species.froglet
        val shy = mood == Mood.shy
        val delighted =
            mood == Mood.happy &&
                (pose == Pose.bounce || animal == Species.bear && pose == Pose.idle)
        both {
            at(62f, if (frog) 16f else 34f, if (shy) 1.45f else 1.07f, if (shy) .85f else .61f) {
                oval(0f, 0f, 19f, 18f, P.pink, shader = cheek)
                dash(-6f, -3f, -9f, 4f, P.coral, 2f)
                dash(2f, -3f, -1f, 4f, P.coral, 2f)
                dash(9f, -3f, 6f, 4f, P.coral, 2f)
            }
            if (animal == Species.kitten || animal == Species.otter || animal == Species.bunny || animal == Species.chinchilla) {
                stroke("M71,20 L104,14 M75,29 L108,31 M76,38 L100,49", rim, 2.6f)
            }
        }
        for (side in -1..1 step 2) {
            val scale =
                when {
                    frog -> 1.48f
                    snake -> if (baby || mood == Mood.clingy) 1.26f else if (mood == Mood.curious && side == 1) 1.24f else 1.15f
                    baby || mood == Mood.clingy -> 1.17f
                    mood == Mood.curious && side == 1 -> 1.15f
                    else -> 1f
                }
            at(side * (if (frog) 56f else if (snake) 43f else 40f), if (frog) -39f else if (snake) 4f else 9f, scale) {
                if (frog) oval(0f, 0f, 19f, 22f, P.icing)
                if (
                    sleepy ||
                        blink ||
                        delighted ||
                        (pose == Pose.wave && side == 1 && mood == Mood.happy)
                ) {
                    at(0f, 0f, 1f, if (sleepy || blink) -1f else 1f) {
                        stroke(
                            "M-13,4 Q0,-13 13,4",
                            if (animal == Species.panda) P.milk else P.eyeliner,
                            4.6f,
                        )
                    }
                } else {
                    at(
                        lookX + if (shy) -4f else if (pose == Pose.think) 3f else 0f,
                        lookY + if (shy) 3f else 0f,
                    ) {
                        oval(0f, 0f, 14.5f, 17f, P.icing, P.eyeliner, 2.4f)
                        oval(0f, -1f, 12.6f, 15.4f, dark, shader = iris)
                        oval(0f, -3f, 9.9f, 11.8f, P.eyeliner)
                        stroke("M-6,10 Q0,14 6,10", P.toast, 2.1f)
                        if (mood == Mood.excited) star(-1f, -2f, .65f)
                        else oval(-4f, -7f, 5f, 5.4f, P.icing)
                        oval(5.5f, 2.2f, 2.7f, 2.8f, P.icing)
                        if (mood == Mood.clingy) {
                            stroke("M-11,10 Q1,20 11,10", P.dew, 4f)
                            oval(10f * side, 18f, 3.5f, 5.5f, P.dew, P.icing, 1.2f)
                        }
                    }
                }
                if (!frog)
                    at(
                        0f,
                        -24f,
                        side.toFloat(),
                        1f,
                        when (mood) {
                            Mood.shy,
                            Mood.clingy,
                            Mood.hungry -> side * 25f
                            Mood.proud -> side * -28f
                            else -> 0f
                        },
                    ) {
                        stroke("M-8,-3 Q0,-7 8,-2", if (animal == Species.panda) dark else rim, 3f)
                    }
            }
        }
        at(0f, if (frog) 3f else 29f) {
            if (animal == Species.penguin) {
                shape("M-16,0 Q-8,-17 8,-12 Q13,-9 16,0 L0,12Z", P.marigold, rim, 2.8f)
                stroke("M-12,-1 Q0,4 12,-1", rim, 2f)
                if (mood == Mood.excited || mood == Mood.hungry) {
                    shape("M-12,0 Q0,3 12,0 Q0,20 -12,0Z", P.berry, rim, 2f)
                }
                return@at
            } else if (!frog && !snake) {
                if (animal == Species.bat) both { oval(8.5f, 6.5f, 13f, 12f, P.icing) }
                else if (animal != Species.fox)
                    oval(0f, 5f, if (animal == Species.otter) 32f else 26f, 19f, P.icing)
                if (animal == Species.otter || animal == Species.puppy)
                    both {
                        oval(15f, -1f, 1.6f, 1.5f, P.caramel)
                        oval(19f, 4f, 1.5f, 1.5f, P.caramel)
                    }
                val nose =
                    when (animal) {
                        Species.bunny,
                        Species.kitten -> P.coral
                        Species.chinchilla -> P.pink
                        else -> P.eyeliner
                    }
                if (animal == Species.bat) at(0f, -4f, .8f, .74f) {
                    // A button heart, not a snout.
                    shape("M0,-5 C-8,-20 -26,-5 0,13 C26,-5 8,-20 0,-5Z", P.berry, rim, 2.4f)
                    dash(-8f, -5f, -5f, -7f, fade(P.icing, 190), 2.6f)
                } else {
                    shape("M-9,-5 Q-10,-11 0,-11 Q10,-11 9,-5 Q0,6 -9,-5Z", nose, rim, 1.4f)
                    dash(-4f, -8f, 0f, -8f, fade(P.icing, 155), 2f)
                }
            }
            when {
                pose == Pose.eat -> stroke("M-10,8 Q-6,15 0,8 Q8,16 13,6", rim, 3.3f)
                mood == Mood.excited || pose == Pose.bounce || delighted -> {
                    shape("M-13,6 Q0,12 13,6 Q12,26 0,25 Q-12,26 -13,6Z", P.eyeliner, rim, 2.5f)
                    oval(0f, 19f, 8f, 5f, P.pink)
                    if (animal == Species.bat) both { fang(7.4f, 8f) }
                }
                mood == Mood.hungry || mood == Mood.curious || sleepy ->
                    oval(0f, 11f, 5f, if (sleepy) 9f else 6f, rim)
                mood == Mood.clingy -> stroke("M-10,15 Q0,5 10,15", rim, 3.4f)
                frog -> stroke("M-29,5 Q0,32 29,5", rim, 4f)
                snake -> {
                    // A wide little smile with the tip of a tongue left out.
                    stroke("M0,14 V21 M0,21 L-3.6,26 M0,21 L3.6,26", P.berry, 3f)
                    stroke("M-19,5 Q-17,8 -14,9 Q0,19 14,9 Q17,8 19,5", rim, 3.6f)
                }
                animal == Species.bat -> {
                    fang(8f, 11f)
                    stroke("M-13,6 Q-8,16 0,6 Q8,16 13,6 M0,6 V0", rim, 3.2f)
                }
                else -> stroke("M-13,6 Q-8,16 0,6 Q8,16 13,6 M0,6 V0", rim, 3.2f)
            }
        }
    }

    /** One tiny pearl. Nobody has ever been scared of it. */
    private fun fang(x: Float, y: Float) =
        at(x, y) { shape("M-3.6,-1 Q-1.8,5 -.2,6.6 Q2,4.6 3.6,-1.4Z", P.icing, rim, 1.7f) }

    private fun effects() {
        val y = traits.chin - 56f + sway * 5f
        if (mood == Mood.messy || pose == Pose.splash) {
            bubble(-114f, y + 78f, 1.5f)
            bubble(118f, y - 6f, 1.25f)
            bubble(136f, y + 31f, .76f)
            bubble(-81f, y - 20f, .95f)
        }
        if (mood == Mood.cozy || pose == Pose.cuddle) {
            heart(122f, y + 5f, 1.35f, P.coral, 17f)
            heart(-117f, y + 46f, .94f, P.pink, -20f)
        }
        if (mood == Mood.hungry) {
            // Keep the rumble outside the pack pocket and below a raised paw.
            at(-108f, 266f) {
                stroke("M0,-14 Q-13,-1 0,12 M-11,-21 Q-30,-1 -11,19", P.crust, 4f)
            }
        }
        if (mood == Mood.excited || mood == Mood.proud || pose == Pose.bounce) {
            star(-119f, y + 23f, 1.1f, P.lemon, -14f, P.marigold)
            shine(-126f, y + 58f, .7f, P.marigold)
            shine(123f, y - 1f, 1.35f, P.marigold)
            shine(142f, y + 15f, .6f, P.marigold)
        }
        if (sleepy)
            for (i in 0..2) at(110f + i * 13f, y + 43f - 28f * i, .65f + i * .26f, angle = 11f) {
                stroke("M-7,-8 H7 L-7,8 H8", P.slate, 4f)
            }
        if (pose == Pose.think) {
            oval(-114f, y + 62f, 4f, 4f, card, rim, 2f)
            oval(-131f, y + 43f, 7f, 7f, card, rim, 2f)
            oval(-137f, y + 12f, 18f, 17f, card, rim, 2f)
            heart(-137f, y + 12f, .68f, P.coral)
        }
    }
}
