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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

/** What a kid does in a picture of its own. In a room a [Hangout] decides instead. */
enum class Act {
    /** The pose it was given, the way its species does that. */
    POSE,
    /** The one thing nobody else does, every few seconds. */
    SHOW,
    /** As [SHOW], with a whole room to do it in. */
    ROAM,
    CHEER,
    /** Hiding, and not very good at it. */
    PEEK,
    /** Eyes on whatever [KinlingArt.look] says. */
    FOLLOW,
    SNATCH,
}

/** Same renderer for Compose, a widget bitmap or a gallery sheet. Time is in seconds. */
class KinlingArt(private val portrait: Portrait, palette: Palette) {
    private val artist = KidPainter(palette, portrait)
    private val motion = SpeciesMotion(portrait.species, portrait.stage)
    internal val rig = Rig()
    private val silhouette = Silhouette(portrait.species, portrait.stage, portrait.accessory)
    private var gazeX = 0f
    private var gazeY = 0f
    private val asleep = portrait.pose == Pose.sleep

    /** Turn the eyes toward something. Each axis runs from -1 to 1. */
    fun look(x: Float, y: Float) {
        gazeX = x.coerceIn(-1f, 1f)
        gazeY = y.coerceIn(-1f, 1f)
    }

    /** [above] is how far over the picture the room goes on, for whoever hangs from its ceiling. */
    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        time: Float = 0f,
        closeUp: Boolean = false,
        act: Act = Act.POSE,
        above: Float = 0f,
    ) {
        if (width <= 0f || height <= 0f) return
        // Where time stands still, so does everybody in it.
        set(if (time == 0f) Act.POSE else act, time)
        // In a picture frame all of it has to be in the picture. In a room there's some air above that.
        if (!asleep && rig.ground != Ground.PERCH) {
            if (act == Act.ROAM) {
                // It may go as far as the picture does, which is wider than it is high.
                val half = (width / 2 / scale(width, height, closeUp) - 6f) / fit(1f)
                silhouette.keep(rig, -half - aside, half - aside, -27f, 338f)
            }
            else if (act == Act.SHOW) silhouette.keep(rig, -167f / SMALL, 167f / SMALL, 304f - 298f / SMALL, 304f + 33f / SMALL)
            else frame()
        }
        // Somebody asleep has nothing to show, and stays as large as it is while others clap.
        paint(canvas, width, height, time, above, closeUp, if (act == Act.SHOW && !asleep && portrait.stage != Stage.egg) SMALL else 1f)
    }

    private fun frame() = silhouette.keep(rig, -167f, 167f, 6f, 337f)

    private fun paint(canvas: Canvas, width: Float, height: Float, time: Float, above: Float, closeUp: Boolean = false, size: Float = 1f) {
        val scale = scale(width, height, closeUp)
        val floor = GROUND - if (closeUp) 141f else 170f
        val fit = fit(size)
        artist.c = canvas
        // The ropes come from a little further up than anybody can see, and are cut off where the picture is.
        val perched = rig.ground == Ground.PERCH
        artist.rope = GROUND - ((above + height / 2) / scale + floor) / fit - SLACK
        if (perched) {
            canvas.save()
            canvas.clipRect(-width, -above, 2 * width, 2 * height)
        }
        artist.at(width / 2, height / 2, scale) {
            artist.at(0f, floor, fit) { artist.at(aside, -GROUND) { artist.paint(rig, time) } }
        }
        if (perched) canvas.restore()
    }

    private fun scale(width: Float, height: Float, closeUp: Boolean) = min(width, height) / if (closeUp) 260f else FRAME

    /** Somebody who lies down is longer than it is tall. */
    private fun fit(size: Float) = if (rig.form == Form.UPRIGHT) size else min(size, .92f)

    /** A snake needs a little room for the end that waves. */
    private val aside get() = if (artist.snake) -11f * rig.tailLift else 0f

    /** As somebody else has posed it, standing on ([x], [y]). */
    internal fun draw(canvas: Canvas, rig: Rig, x: Float, y: Float, scale: Float, time: Float) {
        if (scale <= 0f) return
        artist.c = canvas
        artist.rope = GROUND - y / scale - SLACK
        artist.at(x, y, scale) { artist.at(0f, -GROUND) { artist.paint(rig, time) } }
    }

    /**
     * The moment that says most about it, for a picture that never moves. Even there, no bat would stand about on the
     * floor, and its perch hangs from [above] the picture.
     */
    fun signature(canvas: Canvas, width: Float, height: Float, above: Float = 0f) {
        if (width <= 0f || height <= 0f) return
        val time = if (asleep) 1f else SIGNATURE
        set(Act.POSE, time)
        if (!asleep && portrait.stage != Stage.egg) motion.hover(rig, time, 12f)
        if (!asleep && rig.ground != Ground.PERCH) frame()
        paint(canvas, width, height, time, above)
    }

    private fun set(act: Act, t: Float) {
        when {
            portrait.stage == Stage.egg -> {
                // Without anybody to keep time for it, an egg goes through everything it knows.
                val turn = t / EGG
                rig.clear()
                motion.egg(rig, EggPlay.entries[(turn / 3).toInt() % EggPlay.entries.size], frac(turn), turn.toInt() % 3, t)
            }
            asleep -> motion.sleep(rig, t)
            act == Act.SHOW -> motion.show(rig, portrait.mood, t, .34f)
            act == Act.ROAM -> motion.show(rig, portrait.mood, t, .8f)
            act == Act.CHEER -> {
                motion.rest(rig, portrait.mood, t, true)
                motion.cheer(rig, t, .42f)
            }
            act == Act.PEEK -> {
                motion.rest(rig, portrait.mood, t)
                motion.peek(rig, t)
            }
            act == Act.FOLLOW -> {
                motion.fresh(rig, portrait.mood, t)
                motion.follow(rig, t, gazeX, gazeY, .8f)
            }
            act == Act.SNATCH -> {
                motion.fresh(rig, portrait.mood, t)
                motion.snatch(rig, t, gazeX)
            }
            else -> {
                motion.pose(rig, portrait.pose, portrait.mood, t)
                if (gazeX != 0f || gazeY != 0f) {
                    // Nobody looks at anything with its eyes shut.
                    if (portrait.pose == Pose.idle) rig.glee = 0f
                    rig.lookX = gazeX
                    rig.lookY = gazeY
                }
            }
        }
    }

    internal companion object {
        /** Where feet are in a portrait 340 high. */
        const val GROUND = 304f
        private const val FRAME = 340f
        /** How much of a rope is out of sight, above the ceiling. */
        private const val SLACK = 12f
        private const val EGG = 2.6f
        /** Breathing in, tail up and ears out: not the same picture as at zero. */
        private const val SIGNATURE = .62f
        /** Whoever shows what it can do stands a step further back, to have some room for it. */
        private const val SMALL = .93f
    }
}

@Composable
fun Kinling(
    portrait: Portrait,
    modifier: Modifier,
    seconds: FloatState? = null,
    closeUp: Boolean = false,
    act: Act = Act.POSE,
    /** How far over the picture whatever is around it goes on, for whoever hangs from the top of that. */
    above: Dp = 0.dp,
) {
    val colors = palette
    val art = remember(portrait, colors) { KinlingArt(portrait, colors) }
    val description = portrait.description()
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
            act,
            above.toPx(),
        )
    }
}

internal fun Portrait.description() = "$mood ${species.name.replace('_', ' ')}, ${stage.name.replace('_', ' ')}"

internal class KidPainter(p: Palette, val kid: Portrait) : Sketch(p, scene = true) {
    val traits = SpeciesTraits(kid)
    val animal = kid.species
    val baby = kid.stage == Stage.baby
    val toddler = kid.stage == Stage.toddler
    val big = kid.stage == Stage.big_kid
    val mood = kid.mood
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
    val snake = animal == Species.snake
    private val frog = animal == Species.froglet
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
    /** What a small screen throws on a face. */
    val glow = pool(P.dew, if (p.isDark) 190 else 150, 74f)
    /** How far up the ropes of a perch go: to the top of the frame, or of the room. */
    var rope = 0f
    private val warmth = pool(P.coral, if (p.isDark) 150 else 120, 92f)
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
    val neck = traits.chin + traits.scale * 52f
    /** From the neck to the floor, in hundredths: how much a body drawn 100 high is stretched. */
    val long = (304f - neck) / 100f
    var r = Rig()
    var t = 0f
    // For whatever bends: a tail, a whole snake, an arm.
    val tube = Ribbon(14)
    val joint = android.graphics.Path()
    private var blink = false
    /** Whoever lies down or is in the air keeps its hat on, and its scarf goes with its head. */
    val upright get() = r.form == Form.UPRIGHT
    /** We see the back of its head. */
    val away get() = abs(r.yaw) > 90f
    /** A face goes where its eyes go. */
    private val nod get() = if (frog) 0f else (if (r.lookY > 0f) 6.5f else 4f) * r.lookY
    /** How far the middle of its face has gone to one side. */
    val turned get() = sin(r.yaw * RAD) * (62f + 40f * ease((abs(r.yaw) - 24f) / 50f))

    fun paint(rig: Rig, time: Float) {
        r = rig
        t = time
        blink = t % 4.8f in 4.55f..4.71f
        if (kid.stage == Stage.egg) {
            egg()
            return
        }
        if (backlight != null) at(r.x, -r.lift * .8f) { oval(0f, 165f, 152f, 152f, P.icing, shader = backlight) }
        underfoot()
        at(r.x, -r.lift) {
            fizz(true)
            // Whoever hangs by its feet still swings from them.
            val over = r.roll != 0f
            at(0f, 304f, r.wide, r.tall, if (over) 0f else r.lean) { at(0f, -304f) {
                if (over) at(0f, MIDDLE, angle = r.roll) { at(0f, 304f - MIDDLE, angle = r.lean) { at(0f, -304f) { figure() } } }
                else figure()
            } }
            fizz(false)
            effects()
        }
    }

    /** A shadow gets smaller and paler the further its owner is off the floor. What they lie on is under all of it. */
    private fun underfoot() {
        val off = (r.lift / 130f).coerceIn(0f, .72f) + if (hung) .2f else 0f
        val reach = if (upright || r.form == Form.BASK) 1f else 1.25f
        if (r.ground != Ground.NONE && r.ground != Ground.PERCH) at(r.x, 0f) { ground() }
        oval(r.x, 306f, 112f * reach * (1 - off), 14f * (1 - .5f * off), fade(ink, (22 * (1 - .5f * off)).toInt()))
        oval(r.x, 305f, 78f * reach * (1 - off), 8f * (1 - .5f * off), fade(ink, (26 * (1 - .5f * off)).toInt()))
        if (r.ground == Ground.PERCH) at(r.x, 0f) { ground() }
    }

    private fun figure() {
        when (r.form) {
            Form.UPRIGHT -> standing()
            Form.RECLINE -> reclined()
            Form.CURL -> curled()
            Form.GLIDE -> gliding()
            Form.SLITHER -> slithering()
            Form.BASK -> basking()
        }
    }

    private fun standing() {
        val coiled = snake && !baby
        if (snake && baby && !holdsWithTail) snakeTail()
        // From behind, whatever it reaches for is on the far side of it.
        if (away) at(0f, drop) { hands() }
        if (coiled) coils() else body()
        if (hung) at(0f, drop) { hangingScarf() }
        // Bodies are soft. A skull gives in less than half as much.
        at(r.headX, traits.chin + drop + r.headY, traits.scale * (1 + .6f * (1 / r.wide - 1)), traits.scale * (1 + .6f * (1 / r.tall - 1)), r.tilt) {
            head()
            headwear()
            if (frog && r.prop == Prop.BUG) lash((r.propX - r.headX) / traits.scale, (neck + r.propY - traits.chin - r.headY) / traits.scale)
        }
        // Folded wings go over whatever it wears, and open ones under it.
        at(0f, drop) { collar() }
        if (r.wrapped) at(0f, drop) { cape() }
        if (!away) at(0f, drop) { hands() }
        // Whoever has got up by now has it behind its shirt, like the other one.
        if (scratching && (baby || r.sit > .5f)) hindLeg()
        if (snake && holdsWithTail) snakeTail()
        if (snake && r.hide > .02f) hidingCoil()
    }

    val holdsWithTail get() = r.armR > .4f
    /** Head down from a perch, where everything loose hangs the other way. */
    val hung get() = r.ground == Ground.PERCH && abs(r.roll) > 90f
    /** A hind foot on its way to an ear or back. It has a leg from the moment it leaves the floor, and keeps that if it's disturbed. */
    val scratching get() = animal == Species.puppy && r.scratch > .02f
    /** Whoever sits down lets the floor take its weight. */
    val drop get() = if (snake) 0f else 15f * long * r.sit

    // -- Egg ----------------------------------------------------------------------------------

    private fun egg() {
        val beat = r.breath
        val play = EggPlay.entries[r.round]
        oval(0f, 306f, 112f, 14f, fade(ink, 22))
        oval(0f, 305f, 78f, 8f, fade(ink, 26))
        at(0f, 175f, 1f + .05f * beat) { at(0f, -175f) { oval(0f, 175f, 160f, 160f, P.icing, shader = halo) } }
        oval(0f, 244f, 120f, 36f, P.toast, rim)
        val eager = if (kid.xp >= 40) 1.6f else 1f
        // It rolls on its round end, down in the straw.
        at(r.x, 262f - r.lift, r.wide, r.tall, r.lean * eager) { at(0f, -89f) {
            shape(
                "M-83,20 C-84,-30 -43,-110 0,-110 C48,-110 83,-25 83,20 C83,121 -83,121 -83,20Z",
                face,
                rim,
                shader = shell,
            )
            if (beat > .36f) at(0f, 8f, .75f + .3f * beat) { oval(0f, 0f, 92f, 92f, fade(P.icing, (255 * beat).toInt().coerceAtMost(255)), shader = warmth) }
            stroke("M-57,-26 Q-44,-66 -19,-78", P.icing, 9f)
            for (i in 0..19) {
                val y = (i * 37 % 135 - 76).toFloat()
                val x = (i * 79 % 115 - 56).toFloat()
                if (x * x + y * y > 880)
                    oval(x, y, 3f + i % 5, 3f + i % 6, fade(if (i % 2 == 0) dark else P.pink, 95))
            }
            heart(0f, 8f, 2f * (1f + .2f * beat), P.coral, -8f)
            if (r.work > 0f) at(0f, -52f, 1f, r.work) {
                // Too dark in there to see who it is. Whoever it is looks back.
                shape("M-46,4 L-33,-17 L-21,-6 L-8,-23 L5,-9 L19,-22 L30,-7 L45,-13 L47,5 L34,19 L22,8 L8,22 L-5,9 L-19,21 L-31,8Z", P.night, rim, 3f)
                both {
                    val shut = r.lids > .5f
                    if (shut) at(14f, -1f) { stroke("M-7,0 Q0,5 7,0", P.icing, 3f) }
                    else {
                        oval(14f, -1f, 7.6f, 8.6f, P.icing)
                    }
                }
                if (r.lids <= .5f) for (i in -1..1 step 2) {
                    oval(i * 14f + 2.4f * r.lookX, 0f, 5f, 6.2f, P.eyeliner)
                    oval(i * 14f + 2.4f * r.lookX - 1.6f, -2.6f, 1.9f, 2.1f, P.icing)
                }
            } else if (kid.xp >= 35) stroke("M18,-105 L7,-89 L22,-82 L5,-62 L13,-54", rim, 4f)
        } }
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
        val ring = if (play == EggPlay.CHIME) 1f + .5f * abs(sin(t * 5f)) else 1f
        shine(-89f, 108f + 3f * sin(t * 2.55f), 1.3f * ring, P.marigold)
        shine(93f, 156f - 3f * sin(t * 2.55f), ring, P.marigold)
        fizz(false)
    }

    // -- Head ---------------------------------------------------------------------------------

    /** Each side by itself, with what its ear is doing. The right one is drawn as it is and the left one mirrored. */
    private inline fun pair(draw: (ear: Float) -> Unit) {
        draw(r.earR)
        at(0f, 0f, -1f, 1f) { draw(-r.earL) }
    }

    private fun ears() {
        when (animal) {
            Species.bunny -> {
                // Even a curious tilt or a jump needs a little air above the tips.
                val length = if (baby) .91f else if (toddler) .82f else .7f
                at(-46f, -51f, 1f, length, -19f + r.earL) {
                    shape("M-16,7 C-38,-31 -25,-100 5,-96 C35,-91 26,-31 18,7Z", face, rim)
                    if (!away) shape("M-7,-5 Q-22,-79 3,-81 Q19,-80 8,-10Z", rose)
                }
                at(50f, -50f, angle = r.earR) { at(-50f, 50f) {
                    shape(
                        "M30,-49 C37,-140 111,-139 116,-64 C118,-28 76,-28 76,-67 Q68,-71 65,-37Z",
                        face,
                        rim,
                    )
                    if (!away) shape("M42,-51 Q51,-103 78,-88 Q64,-83 58,-44Z", rose)
                    stroke("M76,-63 Q76,-79 82,-84", rim, 3f)
                } }
            }
            Species.fox,
            Species.kitten,
            Species.red_panda ->
                pair { ear ->
                    val fox = animal == Species.fox
                    at(
                        58f,
                        -41f,
                        if (fox) 1.05f else .88f,
                        if (fox && !big) 1.08f else .86f,
                        8f + ear,
                    ) {
                        shape(
                            "M-40,-10 C-35,-43 15,-83 26,-78 Q48,-72 30,14Z",
                            if (animal == Species.red_panda) P.milk else face,
                            rim,
                        )
                        if (fox)
                            shape("M-2,-64 Q18,-81 26,-76 Q36,-74 35,-39 Q25,-61 -2,-64Z", dark)
                        if (!away) {
                            shape(
                                "M-20,-12 Q-7,-39 19,-55 Q30,-31 17,-3Z",
                                if (animal == Species.red_panda) dark else P.pink,
                            )
                            shape("M0,-6 L4,-32 L11,-18 L20,-24 L16,-4Z", P.milk)
                        }
                    }
                }
            Species.puppy ->
                pair { ear ->
                    // Hinged on top, so they lift like the lids of two small bins.
                    at(52f, -52f, angle = -abs(ear) * .9f - ear * .1f) { at(-52f, 52f) {
                        shape("M38,-60 Q112,-92 120,9 Q118,61 74,46 Q52,8 38,-60Z", dark, rim)
                        stroke("M84,-46 Q106,-28 106,4", fade(P.milk, 102), 8f)
                    } }
                }
            Species.bat -> pair { batEar(it) }
            Species.chinchilla -> pair { chinchillaEar(it) }
            Species.penguin,
            Species.froglet,
            Species.snake -> Unit
            else ->
                pair { ear ->
                    val panda = animal == Species.panda
                    val otter = animal == Species.otter
                    val radius = if (otter) 23f else 34f
                    // A round ear can't be seen to turn, so it tips: in one way and out the other.
                    at(
                        if (otter) 78f else 67f,
                        if (otter) -39f else -54f,
                        1f - abs(ear) * .006f, 1f, ear * 1.6f,
                    ) {
                        oval(0f, 0f, radius, radius, if (panda) dark else face, rim)
                        if (!away) oval(
                            0f,
                            1f + ear * .12f,
                            radius * .61f,
                            radius * .59f,
                            if (panda) tint(dark, rose, .28f) else rose,
                        )
                        stroke("M-10,-12 Q-2,-20 6,-15", fade(P.icing, 95), 4f)
                    }
                }
        }
    }

    private val skull =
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

    /** On the front of a head that is turned: gone to one side, narrower, and cut off where the cheek curves away. */
    private inline fun faced(cut: Boolean, depth: Float = 1f, draw: () -> Unit) {
        if (r.yaw == 0f && r.lookY == 0f) {
            draw()
            return
        }
        c.save()
        if (cut) c.clipPath(outline(skull))
        c.translate(turned * depth, nod * depth)
        c.scale(cos(r.yaw * RAD).coerceAtLeast(.02f), 1f)
        draw()
        c.restore()
    }

    internal fun head() {
        if (frog && r.puff > .02f) throat()
        ears()
        if (candy) stroke(skull, P.icing, 15f)
        shape(skull, face, rim, shader = traits.fur)
        if (!frog) {
            stroke("M-70,-35 Q-50,-62 -16,-65", fade(P.icing, 115), 7f)
            stroke("M-32,-57 L-21,-59", fade(P.icing, 90), 3f)
        }
        if (away) nape() else faced(true) { mask() }
        // Whatever was cut off at the cheek gets its outline back.
        if (r.yaw != 0f || r.lookY != 0f) stroke(skull, rim, line)
        val smooth = frog || snake
        // Short guard hairs and pale tufts break up each coat without obscuring the markings.
        if (!smooth && animal != Species.penguin)
            both {
                val glint =
                    fade(
                        if (animal == Species.panda || animal == Species.bunny) dark else P.milk,
                        92,
                    )
                stroke("M65,-29 L71,-21 M72,-30 L78,-21", glint, 2.4f)
                if (!away && (animal == Species.bear || animal == Species.otter || animal == Species.puppy)) {
                    stroke("M21,-43 L26,-37 L31,-44", fade(P.milk, 140), 3f)
                }
            }
        // On top of a head, and so just as wide from behind.
        if (animal == Species.bat) at(.3f * turned, 0f) { batTuft() }
        if (animal == Species.chinchilla) chinchillaTuft()
        if (
            animal == Species.penguin ||
                big && !smooth && animal != Species.panda && animal != Species.bat && animal != Species.chinchilla ||
                (animal == Species.kitten && !baby)
        ) {
            shape("M-24,-66 Q-12,-75 -22,-89 Q-5,-91 7,-78 L13,-94 Q33,-86 20,-64", face, rim)
            stroke("M1,-75 L-7,-81", fade(P.icing, 122), 4f)
        }
        if (gear == Accessory.none && (animal == Species.panda || frog)) {
            val y = if (animal == Species.panda) -71f else -63f
            leaf(0f, y, .87f, -56f, P.lime, P.moss)
            leaf(0f, y, 1.02f, 40f, P.grass, P.moss)
            if (frog) daisy(3f, y - 1f, .66f)
        }
        if (!away) expression()
    }

    /** What a species wears on its face under its eyes. */
    private fun mask() {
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
    }

    /** The side only their shadow usually gets to see. */
    private fun nape() {
        val shade = fade(dark, 90)
        when (animal) {
            Species.kitten -> stroke("M-36,-62 Q-30,-38 -34,-20 M0,-69 V-22 M36,-62 Q30,-38 34,-20 M-88,8 L-64,12 M88,8 L64,12", dark, 10f)
            Species.puppy -> shape("M-60,-62 C-20,-88 -2,-40 -22,-14 Q-52,8 -78,-18 Q-84,-44 -60,-62Z", dark)
            Species.snake -> {
                at(0f, -22f, 1.9f, 1.6f) { shape("M0,-5 C-8,-20 -26,-5 0,13 C26,-5 8,-20 0,-5Z", traits.marking) }
                both {
                    oval(52f, -38f, 8f, 6f, traits.marking)
                    oval(64f, 2f, 7f, 8f, traits.marking)
                    oval(34f, 34f, 8f, 6f, traits.marking)
                }
            }
            Species.froglet -> both {
                oval(40f, 0f, 9f, 7f, fade(dark, 130))
                oval(66f, 28f, 6f, 5f, fade(dark, 130))
                oval(18f, 34f, 6f, 5f, fade(dark, 130))
            }
            Species.chinchilla -> shape("M-24,-82 Q-13,-46 0,-31 Q13,-46 24,-82Z", dark, shader = traits.smudge)
            else -> Unit
        }
        if (!frog && !snake) stroke("M-13,18 L-6,26 L0,18 M6,34 L12,42 L18,34 M-30,40 L-24,47 L-18,40", shade, 3f)
    }

    /** Fills up behind the smile, and is gone again. */
    private fun throat() = at(turned * .7f, 62f + 15f * r.puff) {
        oval(0f, 0f, 24f + 34f * r.puff, 15f + 25f * r.puff, tint(P.lime, P.icing, .2f + .3f * r.puff), rim)
        arc(0f, 0f, 17f + 26f * r.puff, 9f + 17f * r.puff, 120f, 60f, fade(P.icing, 190), 4f)
    }

    private fun expression() {
        val shy = mood == Mood.shy
        val delighted = r.glee > .5f
        val shut = r.lids > .8f || blink
        val far = abs(r.yaw) > 32f
        faced(far) {
            both {
                val full = if (r.puff > 0f && !frog) 1 + .22f * r.puff else 1f
                at(62f, if (frog) 16f else 34f, (if (shy) 1.45f else 1.07f) * full, (if (shy) .85f else .61f) * full) {
                    oval(0f, 0f, 19f, 18f, P.pink, shader = cheek)
                    dash(-6f, -3f, -9f, 4f, P.coral, 2f)
                    dash(2f, -3f, -1f, 4f, P.coral, 2f)
                    dash(9f, -3f, 6f, 4f, P.coral, 2f)
                }
                if (animal == Species.kitten || animal == Species.otter || animal == Species.bunny || animal == Species.chinchilla)
                    at(71f, 30f, angle = 4f * r.nose) { at(-71f, -30f) {
                        stroke("M71,20 L104,14 M75,29 L108,31 M76,38 L100,49", rim, 2.6f)
                    } }
            }
            for (side in -1..1 step 2) eye(side, shut, delighted, shy)
        }
        // A nose is nearer than the eyes, so it goes further round.
        faced(far, 1.14f) { at(0f, (if (frog) 3f else 29f) + 1.5f * r.nose) { muzzle(shut, delighted) } }
    }

    private fun eye(side: Int, shut: Boolean, delighted: Boolean, shy: Boolean) {
        val scale =
            when {
                frog -> 1.48f
                snake -> if (baby || mood == Mood.clingy) 1.26f else if (mood == Mood.curious && side == 1) 1.24f else 1.15f
                baby || mood == Mood.clingy -> 1.17f
                mood == Mood.curious && side == 1 -> 1.15f
                else -> 1f
            }
        val wink = r.pose == Pose.wave && side == 1 && mood == Mood.happy
        at(side * (if (frog) 56f else if (snake) 43f else 40f), if (frog) -39f else if (snake) 4f else 9f, scale) {
            val closed = shut || delighted || wink
            if (frog) oval(0f, 0f, 19f, 22f, if (closed) traits.lid else P.icing, if (closed) fade(rim, 90) else 0, 2f)
            if (closed) {
                at(0f, 0f, 1f, if (shut) -1f else 1f) {
                    stroke(
                        "M-13,4 Q0,-13 13,4",
                        if (animal == Species.panda) P.milk else P.eyeliner,
                        4.6f,
                    )
                }
            } else {
                at(
                    r.lookX * 4.6f + if (shy) -4f else 0f,
                    r.lookY * 4f + if (shy) 3f else 0f,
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
                    // A lid on its way down, soft and a little round.
                    if (r.lids > .12f) {
                        val low = -19f + 23f * r.lids
                        val half = 15.6f * sqrt(1 - (low / 19f) * (low / 19f)) + 1f
                        c.save()
                        c.clipRect(-18f, -21f, 18f, low)
                        oval(0f, 0f, 16f, 18.6f, traits.lid)
                        c.restore()
                        arc(0f, low - .5f, half, 4.4f, 0f, 180f, traits.lid, 1f)
                        oval(0f, low - .5f, half, 4.2f, traits.lid)
                        arc(0f, low - .5f, half, 4.6f, 4f, 172f, if (animal == Species.panda) P.milk else P.eyeliner, 3.6f)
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

    private fun muzzle(shut: Boolean, delighted: Boolean) {
        val open = r.mouth.coerceAtMost(1.1f)
        val asleep = shut && r.lids > .8f
        if (animal == Species.penguin) {
            // The lower half goes down, and the upper half doesn't.
            val gape = max(open, if (mood == Mood.excited || mood == Mood.hungry) .8f else 0f)
            if (gape > .08f) at(0f, 0f, 1f, .5f + .6f * gape) { shape("M-12,0 Q0,3 12,0 Q0,24 -12,0Z", P.berry, rim, 2f) }
            shape("M-16,0 Q-8,-17 8,-12 Q13,-9 16,0 L0,12Z", P.marigold, rim, 2.8f)
            stroke("M-12,-1 Q0,4 12,-1", rim, 2f)
            return
        }
        if (!frog && !snake) {
            if (animal == Species.bat) both { oval(8.5f, 6.5f, 13f, 12f, P.icing) }
            else if (animal != Species.fox)
                oval(0f, 5f, if (animal == Species.otter) 32f else 26f, 19f + 4f * open, P.icing)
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
            at(.6f * r.nose, -1.6f * abs(r.nose), 1f + .09f * r.nose, 1f - .07f * r.nose) {
                if (animal == Species.bat) at(0f, -4f, .8f, .74f) {
                    // A button heart, not a snout.
                    shape("M0,-5 C-8,-20 -26,-5 0,13 C26,-5 8,-20 0,-5Z", P.berry, rim, 2.4f)
                    dash(-8f, -5f, -5f, -7f, fade(P.icing, 190), 2.6f)
                } else {
                    shape("M-9,-5 Q-10,-11 0,-11 Q10,-11 9,-5 Q0,6 -9,-5Z", nose, rim, 1.4f)
                    dash(-4f, -8f, 0f, -8f, fade(P.icing, 155), 2f)
                }
            }
        }
        val chewing = abs(r.chew) > .01f
        when {
            chewing -> at(3.4f * r.chew, 1.4f * abs(r.chew)) { stroke(if (frog) "M-22,9 Q-10,17 0,9 Q10,17 22,9" else "M-10,8 Q-6,15 0,8 Q8,16 13,6", rim, 3.3f) }
            (open > .08f || delighted) && frog -> at(0f, 5f, 1f, if (open > .08f) .35f + .65f * open else .74f) { at(0f, -5f) {
                shape("M-29,5 Q0,13 29,5 Q24,37 0,38 Q-24,37 -29,5Z", P.eyeliner, rim, 3f)
                oval(0f, 29f, 15f, 6f, P.pink)
            } }
            open > .08f && !snake -> at(0f, 6f, .8f + .2f * open, .25f + .75f * open) {
                shape("M-13,0 Q0,6 13,0 Q12,20 0,19 Q-12,20 -13,0Z", P.eyeliner, rim, 2.5f)
                oval(0f, 13f, 8f, 5f, P.pink)
                if (animal == Species.bat) both { fang(7.4f, 2f) }
            }
            snake && open > .3f -> shape("M-17,4 Q0,13 17,4 Q13,23 0,24 Q-13,23 -17,4Z", P.eyeliner, rim, 2.8f)
            !snake && (mood == Mood.excited || delighted) && !asleep -> {
                shape("M-13,6 Q0,12 13,6 Q12,26 0,25 Q-12,26 -13,6Z", P.eyeliner, rim, 2.5f)
                oval(0f, 19f, 8f, 5f, P.pink)
                if (animal == Species.bat) both { fang(7.4f, 8f) }
            }
            !snake && (mood == Mood.hungry || mood == Mood.curious || asleep) -> oval(0f, 11f, 5f, if (asleep) 6f + 2f * r.breath else 6f, rim)
            mood == Mood.clingy -> stroke("M-10,15 Q0,5 10,15", rim, 3.4f)
            frog -> stroke("M-29,5 Q0,32 29,5", rim, 4f)
            snake -> stroke("M-19,5 Q-17,8 -14,9 Q0,19 14,9 Q17,8 19,5", rim, 3.6f)
            animal == Species.bat -> {
                fang(8f, 11f)
                stroke("M-13,6 Q-8,16 0,6 Q8,16 13,6 M0,6 V0", rim, 3.2f)
            }
            else -> stroke("M-13,6 Q-8,16 0,6 Q8,16 13,6 M0,6 V0", rim, 3.2f)
        }
        tongue()
    }

    /** A snake's tastes the air, a frog's goes and gets it, and everybody else's just hangs out. */
    private fun tongue() {
        when {
            snake -> {
                // The very tip is always left out.
                val out = .75f + 1.5f * r.tongue
                at(1.4f * r.tongue * sin(t * 31f), 14f, 1f, out) { stroke("M0,0 V7 M0,7 L-3.6,12 M0,7 L3.6,12", P.berry, 3f) }
            }
            r.tongue <= .05f || frog -> Unit
            else -> at(0f, if (r.mouth > .3f) 15f else 9f, 1f, .4f + .7f * r.tongue) {
                shape("M-7,0 H7 V9 Q7,17 0,17 Q-7,17 -7,9Z", P.pink, rim, 2f)
                dash(0f, 1f, 0f, 9f, P.berry, 1.6f)
            }
        }
    }

    /** From a froglet's mouth to whatever was foolish enough, [x] and [y] from the middle of its face. */
    fun lash(x: Float, y: Float) {
        val k = r.tongue
        if (!frog || k <= .03f) return
        val px = mix(0f, x, k)
        val py = mix(14f, y, k)
        dash(0f, 14f, px, py, rim, 11f)
        dash(0f, 14f, px, py, P.coral, 6.5f)
        oval(px, py, 8f, 7f, P.coral, rim, 2.2f)
    }

    /** One tiny pearl. Nobody has ever been scared of it. */
    private fun fang(x: Float, y: Float) =
        at(x, y) { shape("M-3.6,-1 Q-1.8,5 -.2,6.6 Q2,4.6 3.6,-1.4Z", P.icing, rim, 1.7f) }

    // -- Mood ---------------------------------------------------------------------------------

    private fun effects() {
        val show = r.aura
        if (show <= .02f) return
        val bob = sin(t * 2.55f)
        val y = traits.chin - 56f + bob * 5f
        if (mood == Mood.messy || r.pose == Pose.splash) {
            bubble(-114f, y + 78f, 1.5f * show)
            bubble(118f, y - 6f, 1.25f * show)
            bubble(136f, y + 31f, .76f * show)
            bubble(-81f, y - 20f, .95f * show)
        }
        if (mood == Mood.cozy || r.pose == Pose.cuddle) {
            heart(122f, y + 5f, 1.35f * show, P.coral, 17f)
            heart(-117f, y + 46f, .94f * show, P.pink, -20f)
        }
        if (mood == Mood.hungry) {
            // Keep the rumble outside the pack pocket and below a raised paw.
            at(-108f, 266f, show) {
                stroke("M0,-14 Q-13,-1 0,12 M-11,-21 Q-30,-1 -11,19", P.crust, 4f)
            }
        }
        if (mood == Mood.excited || mood == Mood.proud || r.pose == Pose.bounce) {
            star(-119f, y + 23f, 1.1f * show, P.lemon, -14f, P.marigold)
            shine(-126f, y + 58f, .7f * show, P.marigold)
            shine(123f, y - 1f, 1.35f * show, P.marigold)
            shine(142f, y + 15f, .6f * show, P.marigold)
        }
        if (mood == Mood.sleepy && r.pose != Pose.sleep) zeds(110f, y + 43f, show)
        if (r.pose == Pose.think) {
            oval(-114f, y + 62f, 4f, 4f, card, rim, 2f)
            oval(-131f, y + 43f, 7f, 7f, card, rim, 2f)
            oval(-137f, y + 12f, 18f, 17f, card, rim, 2f)
            heart(-137f, y + 12f, .68f, P.coral)
        }
    }

    /** Three of them, and the one that has come furthest is the largest. */
    fun zeds(x: Float, y: Float, show: Float) {
        for (i in 0..2) {
            val u = frac(i / 3f + t * .22f)
            val size = (.55f + u * .7f) * show * if (t == 0f) 1f else min(1f, min(u * 6, (1 - u) * 5))
            if (size > .02f) at(x + u * 32f + 4f * sin(t * 1.6f + i), y - 72f * u, size, angle = 11f) { stroke("M-7,-8 H7 L-7,8 H8", if (p.isDark) P.lilac else P.slate, 4f) }
        }
    }

    internal companion object {
        /** What a kid turns around when it goes head over heels. */
        const val MIDDLE = 180f
        const val RAD = .017453293f
    }
}
