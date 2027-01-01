package dev.dyna.kinling.art

import dev.dyna.kinling.net.*
import kotlin.math.*

/**
 * How each of the thirteen animals moves. Every function sets a [Rig] for one moment of one thing to do, from the time
 * alone, so any moment can be painted by itself and a frame has nothing to remember.
 *
 * [t] runs on in seconds and drives whatever never stops: breath, whiskers, a wagging tail. u goes from 0 to 1 once per
 * loop and drives the deed itself. Dir is 1 to the right and -1 to the left.
 */
internal class SpeciesMotion(val species: Species, val stage: Stage) {
    private val baby = stage == Stage.baby
    private val scale = when (stage) { Stage.baby -> 1.1f; Stage.big_kid -> .84f; Stage.little_kid -> .94f; else -> 1f }
    val chin = when (stage) { Stage.egg -> 0f; Stage.baby -> 184f; Stage.toddler -> 157f; Stage.little_kid -> 145f; Stage.big_kid -> 128f }
    /** From the neck down to the floor. */
    private val height = 304f - chin - scale * 52f
    /** Places for paws and for what they hold, from the neck down. */
    private val lap = .5f * height + if (baby) 4f else 0f
    private val mouth = -23f * scale
    private val still = Rig()
    private val snake = species == Species.snake
    private val bat = species == Species.bat

    /** Loops that were never let go of would turn a small animal into a large one, so babies do everything a little less. */
    private val small = if (baby) .74f else 1f

    // -- Getting around -----------------------------------------------------------------------

    /** How far one full step, hop or wingbeat carries, in the portrait's units. */
    val stride = small * when (species) {
        Species.panda -> 72f
        Species.red_panda -> 68f
        Species.fox -> 96f
        Species.bunny -> 94f
        Species.bear -> 84f
        Species.kitten -> 88f
        Species.puppy -> 88f
        Species.penguin -> 58f
        Species.otter -> 102f
        Species.froglet -> 116f
        Species.bat -> 62f
        Species.chinchilla -> 82f
        Species.snake -> 104f
    }

    /** And how long it takes. */
    val beat = when (species) {
        Species.panda -> .82f
        Species.red_panda -> .48f
        Species.fox -> .54f
        Species.bunny -> .64f
        Species.bear -> 1.06f
        Species.kitten -> .8f
        Species.puppy -> .46f
        Species.penguin -> .68f
        Species.otter -> .74f
        Species.froglet -> 1f
        Species.bat -> .38f
        Species.chinchilla -> .52f
        Species.snake -> 1.02f
    }

    /** Who jumps only gets anywhere while in the air. Everybody else glides along, and their feet stay where they were put. */
    fun carry(u: Float) = when (species) {
        Species.bunny -> ease((u - .2f) / .52f)
        Species.froglet -> ease((u - .44f) / .38f)
        Species.chinchilla -> ease((u - .14f) / .66f)
        Species.otter -> mix(u, ease((u - .1f) / .6f), .7f)
        else -> u
    }

    /** What an animal does when it gets somewhere and feels like it: how long that takes, and how far it gets. */
    val quirk = when (species) {
        Species.panda -> 1.9f
        Species.red_panda -> 2.2f
        Species.fox -> 1.9f
        Species.bunny -> 1.5f
        Species.bear -> 2.4f
        Species.kitten -> 2.2f
        Species.puppy -> 2f
        Species.penguin -> 2.5f
        Species.otter -> 2.4f
        Species.froglet -> 2f
        Species.bat -> 1.8f
        Species.chinchilla -> 1.9f
        Species.snake -> 2.3f
    }
    val quirkReach = small * when (species) {
        Species.panda -> 150f
        Species.fox -> 128f
        Species.penguin -> 205f
        else -> 0f
    }

    fun quirkCarry(u: Float) = when (species) {
        Species.panda -> ease((u - .2f) / .5f)
        Species.fox -> ease((u - .46f) / .24f)
        Species.penguin -> (u - .2f).coerceIn(0f, .56f).let { 1 - (1 - it / .56f).pow(2.2f) }
        else -> 0f
    }

    private fun Rig.turnTo(dir: Float, much: Float = 24f) {
        yaw = much * dir
        tailSide = -dir
        lookX = .55f * dir
        toes = 1f
    }

    /** One foot in front of the other. While a foot is down it goes back exactly as fast as its owner goes forward. */
    private fun Rig.pace(u: Float, dir: Float, high: Float) {
        val reach = stride / 4
        footLX = step(u) * reach * dir
        footRX = step(frac(u + .5f)) * reach * dir
        footLY = -high * swing(u)
        footRY = -high * swing(frac(u + .5f))
        footLA = -dir * 24f * swing(u)
        footRA = -dir * 24f * swing(frac(u + .5f))
    }

    private fun step(u: Float) = if (u < .5f) 1 - 4 * u else -1 + 2 * ease((u - .5f) * 2)

    private fun swing(u: Float) = if (u < .5f) 0f else sin(PI.toFloat() * (u - .5f) * 2)

    /** In the air both feet come along, and trail a little. */
    private fun Rig.dangle(down: Float, back: Float, turn: Float = 0f) {
        footLX = back
        footRX = back
        footLY = down
        footRY = down
        footLA = turn
        footRA = turn
    }

    /** On the way somewhere: [s] counts strides, and [t] goes on by itself. */
    fun walk(r: Rig, s: Float, dir: Float, t: Float) {
        val u = frac(s)
        val side = -sin(TAU * u)
        r.turnTo(dir)
        r.breath = sin(t * 3f)
        when (species) {
            Species.panda -> {
                // All of it from side to side, as if somebody had poured it into its own feet.
                r.pace(u, dir, 11f)
                r.lean = 9f * side
                r.x = 5f * side
                r.tilt = -5f * side + 2f * dir
                r.swingL = 17f * side
                r.swingR = 17f * side
                r.tall = 1 + .025f * cos(2 * TAU * u)
                r.headX = 3f * side
            }
            Species.red_panda -> {
                // On its toes, arms tucked, and the tail is carried like a flag.
                val hop = abs(sin(TAU * u))
                r.pace(u, dir, 16f)
                r.tall = 1 + .06f * hop
                r.wide = 1 - .03f * hop
                r.footLA += 9f * dir
                r.footRA += 9f * dir
                r.lean = 2.5f * dir
                r.arms(.85f, 31f, lap * .72f + 4f * side)
                r.tail = -34f + 13f * sin(2 * TAU * u - 1f)
                r.headY = -4f * hop
                r.tilt = 3f * side
            }
            Species.fox -> {
                val hop = abs(sin(TAU * u))
                r.pace(u, dir, 22f)
                r.tall = 1 + .045f * hop
                r.lean = 4f * dir
                r.headY = -4f - 3f * hop
                r.tilt = -3f * dir + 2f * side
                r.ears(5f * sin(2 * TAU * u - .8f))
                r.tail = -12f + 15f * sin(TAU * u - .6f)
                r.swingL = -20f * side
                r.swingR = -20f * side
            }
            Species.bunny -> hopAlong(r, u, dir, .2f, .72f, 48f * small)
            Species.bear -> {
                // Shoulders first, and every step shakes a teacup somewhere.
                val land = hump(frac(2 * u), 0f, .34f)
                r.pace(u, dir, 10f)
                r.lean = 4.5f * side + 2f * dir
                r.x = 4f * side
                r.headX = 9f * side
                r.headY = 5f + 4f * land
                r.tilt = 4f * side
                r.tall = 1 - .035f * land
                r.wide = 1 + .025f * land
                r.swingL = 24f * side
                r.swingR = 24f * side
            }
            Species.kitten -> {
                // Low and level. Only the legs and the tail admit that it's moving.
                r.pace(u, dir, 8f)
                r.footLX *= .9f
                r.footRX *= .9f
                r.tall = .955f
                r.lean = 3f * dir
                r.headX = 9f * dir + 2f * side
                r.headY = 8f
                r.tilt = 1.5f * side
                r.ears(-5f)
                r.swingL = 19f * side
                r.swingR = 19f * side
                r.tail = -8f
                r.wave = 1.5f
            }
            Species.puppy -> {
                val hop = abs(sin(TAU * u))
                r.pace(u, dir, 17f)
                r.lift = 9f * hop
                r.tall = 1 + .05f * hop
                r.lean = 5f * dir + 2f * side
                r.headY = -3f * hop
                r.ears(-24f * sin(2 * TAU * u - 1.3f) - 8f)
                r.swingL = 26f * side
                r.swingR = 26f * side
                r.tail = 26f * sin(t * 23f)
                r.mouth = .62f
                r.tongue = .8f
            }
            Species.penguin -> {
                // The feet hardly leave the ice. The rest of it tips from one to the other.
                r.pace(u, dir, 7f)
                r.lean = 12f * side
                r.x = 7f * side
                r.tilt = -8f * side
                r.arms(1f, -84f, 8f + 18f * side, 84f, 8f - 18f * side)
                r.headX = -3f * side
            }
            Species.otter -> {
                // A long animal that pours itself over the floor: front half first, back half after.
                val rise = sin(TAU * u)
                r.lift = 20f * max(0f, sin(TAU * u - .5f))
                r.lean = 9f * rise * dir
                r.tall = 1 + .09f * sin(TAU * u - 1.1f)
                r.wide = 1 - .06f * sin(TAU * u - 1.1f)
                r.dangle(6f * max(0f, rise), -13f * rise * dir, -16f * rise * dir)
                r.headX = 10f * dir + 5f * rise * dir
                r.headY = 5f - 5f * rise
                r.swingL = -28f * rise
                r.swingR = 28f * rise
                r.tail = 12f * sin(TAU * u - 2f)
                r.wave = 1.2f
            }
            Species.froglet -> {
                // Most of a hop is thinking about it. That's when the throat fills.
                val crouch = hold(u, 0f, .16f, .38f, .46f)
                val air = hump(u, .44f, .82f)
                val land = hump(u, .8f, .98f)
                r.lift = 66f * small * air
                r.tall = 1 - .17f * crouch + .17f * air - .2f * land
                r.wide = 1 + .1f * crouch - .08f * air + .13f * land
                r.puff = hump(u, .02f, .42f)
                r.dangle(20f * air, -24f * air * dir, 32f * air * dir)
                r.lean = 10f * dir * sin(TAU * ((u - .44f) / .38f).coerceIn(0f, 1f) * .5f + .4f) * air
                r.arms(max(air, crouch * .8f), -44f + 16f * dir * air, mix(height * .86f, -14f, air), 44f + 16f * dir * air, mix(height * .86f, -14f, air))
                r.glee = if (air > .5f) 1f else 0f
            }
            Species.bat -> flutter(r, s, dir, t)
            Species.chinchilla -> {
                // No two alike, and usually higher than there was any need for.
                val turn = floor(s).toInt()
                val spring = dice(turn, 3, 11)
                val air = hump(u, .14f, .8f)
                val land = max(hump(u, .78f, 1.12f), hump(u, -.12f, .16f))
                r.lift = (26f + 46f * spring) * small * air
                r.tall = 1 + .14f * air - .18f * land
                r.wide = 1 - .08f * air + .14f * land
                r.lean = 20f * (spring - .5f) * sin(TAU * ((u - .14f) / .66f).coerceIn(0f, 1f))
                r.dangle(11f * air, -11f * air * dir, 20f * air * dir)
                r.ears(-16f * sin(TAU * ((u - .14f) / .66f).coerceIn(0f, 1f)))
                r.tail = -26f * air
                r.arms(.8f, 30f, lap * .6f)
                r.nose = sin(t * 24f)
            }
            Species.snake -> {
                // No feet, no steps. The body follows the head through the very same bends.
                r.form = Form.SLITHER
                r.way = dir
                r.reach = 1f
                r.track = s * stride * dir
                r.headX = 5f * sin(TAU * u)
                r.headY = 2f * sin(2 * TAU * u)
                r.tilt = 4f * dir + 3.5f * sin(TAU * u - .5f)
                r.tongue = flick(t, 1.3f)
            }
        }
        // Somebody in a blanket has the same ideas, and shorter legs.
        if (baby) {
            r.lean *= .8f
            r.footLX *= .8f
            r.footRX *= .8f
        }
        murmur(r, t, 1f)
    }

    /** Squash, spring, land. The ears are always a little behind. */
    private fun hopAlong(r: Rig, u: Float, dir: Float, from: Float, to: Float, high: Float) {
        val fly = ((u - from) / (to - from)).coerceIn(0f, 1f)
        val air = hump(u, from, to)
        val crouch = hump(u, 0f, from + .06f)
        val land = hump(u, to - .03f, 1f)
        r.lift = high * air
        r.tall = 1 + .15f * air - .17f * crouch - .15f * land
        r.wide = 1 - .09f * air + .1f * crouch + .1f * land
        r.lean = dir * 9f * cos(PI.toFloat() * fly) * air
        r.dangle(13f * air, -20f * sin(TAU * fly * .5f) * dir, 26f * air * dir)
        // Pressed flat on the way up, flying on the way down, and one last flop.
        val lag = -sin(TAU * ((u - from) / (1 - from)).coerceIn(0f, 1f)) * if (u > from) 1f else 0f
        r.earL = 30f * lag
        r.earR = 22f * lag
        r.headY = -5f * air + 6f * land
        r.arms(.85f * air, 29f, lap * .55f)
    }

    /** Above the rug, never on it. The body bobs against the wings, and a long way is one shallow swoop after another. */
    private fun flutter(r: Rig, s: Float, dir: Float, t: Float) {
        val u = frac(s)
        val down = sin(TAU * u)
        r.wing = 1f
        r.flap = 8f + 30f * down
        r.lift = 41f + 7f * cos(TAU * u) + 14f * sin(s * .92f)
        r.lean = dir * (11f + 6f * cos(s * .92f))
        r.tilt = -dir * 7f
        r.dangle(3f - 4f * down, -12f * dir, 20f * dir)
        r.headY = 2f * down
        r.ears(7f * down)
        r.arms(.9f, 32f, lap * .6f)
    }

    /** What makes each of them unmistakable, once. [room] is how much space it gets: all of it in a room, less in a frame. */
    fun quirk(r: Rig, u: Float, dir: Float, t: Float, room: Float = 1f) {
        r.toes = 1f
        when (species) {
            Species.panda -> {
                // Tucks in its chin and goes over, all the way round.
                val over = ease((u - .2f) / .5f)
                val ball = hold(u, .06f, .2f, .68f, .8f)
                val dizzy = hump(u, .72f, 1f)
                r.turnTo(dir, 24f * (1 - ball))
                r.sit = ball
                r.headY = 15f * ball
                r.roll = if (over >= 1f) 0f else 360f * over * dir
                r.lift = 27f * sin(PI.toFloat() * over) * abs(sin(TAU * over)).pow(.7f)
                r.arms(ball, 40f, lap * .5f)
                r.glee = if (over > 0f) 1f else 0f
                r.lean = 13f * dizzy * sin(u * 34f)
                r.air(Fizz.STARS, dizzy)
            }
            Species.red_panda -> {
                // As tall as it gets, both arms up. It believes that this is terrifying.
                val up = hold(u, .05f, .2f, .78f, .95f)
                val wobble = sin(t * 9f)
                r.tall = 1 + .1f * up
                r.wide = 1 - .03f * up
                r.arms(up, -97f - 3f * wobble, -44f * scale, 97f - 3f * wobble, -44f * scale)
                r.lean = 2.5f * wobble * up
                r.headY = -6f * up
                r.tail = (-34f + 8f * sin(t * 7f)) * up
                r.mouth = .9f * up
                r.ears(7f * up)
                r.air(Fizz.STARS, up)
            }
            Species.fox -> {
                // Something is under the snow. Crouch, wiggle, and nose first.
                val crouch = hold(u, .04f, .16f, .42f, .47f)
                val wiggle = crouch * sin(u * 92f)
                val fly = ((u - .46f) / .24f).coerceIn(0f, 1f)
                val air = sin(PI.toFloat() * fly)
                val land = hump(u, .68f, .86f)
                r.turnTo(dir)
                r.tall = 1 - .19f * crouch + .15f * air - .17f * land
                r.wide = 1 + .09f * crouch - .07f * air + .1f * land
                r.x = 4f * wiggle
                r.headY = 9f * crouch
                r.headX = 8f * dir * crouch
                r.lift = 92f * small * room * air
                r.lean = dir * (34f * sin(PI.toFloat() * (fly - .22f)) * air + 5f * crouch)
                r.dangle(15f * air, -25f * air * dir, 30f * air * dir)
                val paws = mix(lap * 1.2f, -2f, air)
                // Both of them go the way it goes, side by side.
                r.arms(max(air, .7f * crouch), -30f + 20f * air * dir, paws, 30f + 20f * air * dir, paws)
                r.tail = -30f * crouch + 15f * wiggle + 26f * air
                r.ears(8f * crouch)
                r.air(Fizz.DUST, land)
            }
            Species.bunny -> {
                // A binky: straight up, with a twist in the middle.
                val crouch = hump(u, .02f, .24f)
                val fly = ((u - .2f) / .42f).coerceIn(0f, 1f)
                val air = sin(PI.toFloat() * fly)
                val land = hump(u, .6f, .8f)
                r.lift = 84f * small * room * air
                r.tall = 1 - .18f * crouch + .15f * air - .16f * land
                r.wide = 1 + .1f * crouch - .08f * air + .1f * land
                r.lean = dir * 30f * sin(TAU * fly)
                r.yaw = dir * 34f * air
                r.dangle(13f * air, 23f * sin(TAU * fly) * dir, 34f * sin(TAU * fly) * dir)
                r.earL = -32f * sin(TAU * fly) * air - 20f * land
                r.earR = 30f * sin(TAU * fly) * air + 18f * land
                r.arms(air, 48f, -2f)
                r.glee = if (air > .2f) 1f else 0f
                r.air(Fizz.STARS, air)
            }
            Species.bear -> {
                // Two slow pats on the tummy. Yes, still there.
                val pat = hold(u, .05f, .18f, .82f, .96f)
                val beat = abs(sin(u * 15f))
                r.arms(pat, -24f - 11f * beat, lap * 1.02f, 24f + 11f * (1 - beat), lap * 1.02f)
                r.lean = 4f * sin(u * 7.5f) * pat
                r.wide = 1 + .035f * pat * beat
                r.headY = 4f * pat
                r.tilt = 5f * sin(u * 7.5f) * pat
                r.glee = if (pat > .5f) 1f else 0f
                r.air(Fizz.HEARTS, pat)
            }
            Species.kitten -> {
                // Lies in wait for nothing at all, and gets it with both paws.
                val crouch = hold(u, .05f, .2f, .5f, .56f)
                val wiggle = crouch * sin(u * 70f)
                val strike = hold(u, .5f, .56f, .74f, .88f)
                r.turnTo(dir)
                r.tall = 1 - .17f * crouch + .08f * strike
                r.wide = 1 + .07f * crouch
                r.headY = 12f * crouch
                r.headX = 7f * dir * crouch
                r.x = 4f * wiggle + 14f * strike * dir
                r.lift = 20f * room * hump(u, .5f, .72f)
                val bat = sin(u * 62f) * strike
                val near = -4f - 21f * bat
                val far = lap * .5f + 13f * bat
                r.arms(max(strike, .6f * crouch), mix(-30f, if (dir < 0) -90f else 12f, strike), mix(lap * 1.5f, if (dir < 0) near else far, strike),
                    mix(30f, if (dir > 0) 90f else -12f, strike), mix(lap * 1.5f, if (dir > 0) near else far, strike))
                r.ears(-9f * crouch)
                r.tail = 15f * wiggle - 15f * strike
                r.wave = 1.6f
            }
            Species.puppy -> {
                // Front end down, back end up. Then once around, because it has to go somewhere.
                val bow = hold(u, .03f, .12f, .3f, .38f)
                val zoom = hold(u, .36f, .42f, .9f, .98f)
                val lap = (u - .38f) / .56f
                val x = sin(TAU * lap) * zoom
                val way = (cos(TAU * lap) * 2.4f).coerceIn(-1f, 1f)
                r.turnTo(mix(dir, way, zoom), 22f * zoom)
                r.x = 88f * small * room * x
                r.tall = 1 - .16f * bow + .05f * zoom * abs(sin(u * 60f))
                r.lift = 11f * zoom * abs(sin(u * 46f))
                r.lean = 11f * zoom * way + 7f * dir * bow
                r.headY = 20f * bow
                r.arms(bow, 42f, height * .92f)
                if (zoom > .05f) r.pace(frac(u * 7.5f), way * zoom, 20f * zoom)
                r.ears(-26f * zoom * abs(sin(u * 46f - .8f)) - 10f * bow)
                r.tail = 32f * sin(t * 27f)
                r.mouth = .9f
                r.tongue = .9f
                r.air(Fizz.DUST, zoom * .8f)
            }
            Species.penguin -> {
                // Three quick steps, and down on the belly.
                val slide = hold(u, .17f, .24f, .74f, .82f)
                r.turnTo(dir)
                r.toes = 1f
                if (slide > .5f) {
                    val go = ((u - .2f) / .56f).coerceIn(0f, 1f)
                    r.form = Form.GLIDE
                    r.way = dir
                    r.lean = -5f * dir * hump(go, 0f, .3f)
                    r.lift = 10f * hump(u, .17f, .31f)
                    r.headY = 2f * sin(t * 11f) * (1 - go)
                    r.glee = 1f
                    r.swingL = 22f * sin(t * 9f) * (1 - go)
                    r.air(Fizz.SPARKS, 1 - go)
                    r.yaw = 20f * dir
                } else {
                    val run = hump(u, 0f, .2f)
                    r.pace(frac(u * 10f), dir, 10f)
                    r.lean = 24f * dir * ease((u - .07f) / .1f) * (if (u < .5f) 1f else 1 - ease((u - .8f) / .16f))
                    r.arms(1f, 88f, -6f - 22f * run)
                    r.glee = if (u > .8f) 1f else 0f
                }
            }
            Species.otter -> {
                r.hold(Prop.PEBBLE, 0f, 0f, 0f, 1f)
                juggle(r, u * 1.5f, t)
            }
            Species.froglet -> {
                // Something small flew by. It doesn't any more.
                val stalk = hold(u, .04f, .16f, .78f, .94f)
                val snap = hump(u, .36f, .56f)
                val gulp = hump(u, .58f, .82f)
                r.tall = 1 - .1f * stalk + .07f * snap
                r.wide = 1 + .05f * stalk
                r.yaw = 16f * dir * stalk
                r.hold(Prop.BUG, 129f * dir + 8f * sin(t * 7f) * (1 - snap), -78f * scale + 6f * sin(t * 9f) * (1 - snap), 0f, if (u < .46f) stalk else 0f)
                r.tongue = snap
                r.mouth = snap
                r.lookX = .8f * dir * (1 - gulp)
                r.lookY = -.7f * (1 - gulp)
                r.puff = gulp
                r.glee = if (gulp > .3f) 1f else 0f
                r.arms(.8f * stalk, 46f, height * .84f)
            }
            Species.bat -> {
                // Once over, for the view.
                val over = ease((u - .16f) / .6f)
                r.wing = 1f
                r.flap = 8f + 32f * sin(u * 48f)
                r.lift = 48f * room + 32f * room * sin(PI.toFloat() * over) + 5f * sin(t * 15f)
                r.roll = if (over >= 1f) 0f else 360f * dir * over
                r.dangle(-3f, 0f)
                r.glee = if (over > .02f && over < .98f) 1f else 0f
                r.arms(.9f, 34f, lap * .5f)
                r.air(Fizz.STARS, hump(u, .5f, 1f))
            }
            Species.chinchilla -> {
                // Popcorn. Three times, each from wherever the last one landed.
                val k = u * 3
                val i = min(2, k.toInt())
                val f = k - i
                val air = hump(f, .12f, .84f)
                val land = hump(f, .8f, 1f) + hump(f, 0f, .15f)
                val way = if (i % 2 == 0) dir else -dir
                r.lift = (44f + 20f * i) * small * room * air
                r.tall = 1 + .15f * air - .18f * land
                r.wide = 1 - .09f * air + .15f * land
                r.x = 24f * way * sin(PI.toFloat() * f)
                r.lean = 25f * way * sin(TAU * f) * air
                r.yaw = 30f * way * air
                r.dangle(11f * air, 0f, 22f * air * way)
                r.ears(-20f * sin(TAU * f) * air)
                r.tail = -30f * air
                r.arms(air, 44f, 2f)
                r.glee = if (air > .3f) 1f else 0f
                r.air(Fizz.STARS, air)
            }
            Species.snake -> {
                // Up like a periscope, a good look and a good taste in both directions.
                val up = hold(u, .04f, .24f, .78f, .97f)
                r.headY = -27f * up
                r.headX = 17f * sin(u * 11f) * up
                r.yaw = 26f * sin(u * 11f) * up
                r.tilt = -6f * sin(u * 11f) * up
                r.tailLift = up
                r.tongue = up * abs(sin(t * 8f))
                r.lookX = .6f * sin(u * 11f) * up
            }
        }
        murmur(r, t, 1f)
    }

    // Where a paw is when the pebble leaves it: out to the side and under the cheek.
    private val handX = .85f * cos(LOW * KidPainter.RAD) * around(LOW * KidPainter.RAD, PEBBLE_X, PEBBLE_Y)
    private val handY = -52f - sin(LOW * KidPainter.RAD) * around(LOW * KidPainter.RAD, PEBBLE_X, PEBBLE_Y)

    /** How far from the middle of a head something has to stay in one direction: a box of [x] by [y] with very round corners. */
    private fun around(angle: Float, x: Float, y: Float) = ((abs(cos(angle)) / x).pow(3) + (abs(sin(angle)) / y).pow(3)).pow(-1 / 3f)

    /** From paw to paw over the top, twice in every [k]. */
    private fun juggle(r: Rig, k: Float, t: Float) {
        val u = frac(k * 2)
        val way = if (floor(k * 2).toInt() % 2 == 0) 1f else -1f
        // Gone from one paw a moment after it lands in the other.
        val fly = ((u - .12f) / .76f).coerceIn(0f, 1f)
        val rise = 4 * fly * (1 - fly)
        val throwing = hump(u, 0f, .24f)
        val catching = hump(u, .76f, 1f)
        // It rides on the paw that has it, up for the throw and down with the catch.
        val carried = if (u < .12f) 14f * throwing else if (u > .88f) 10f * catching else mix(14f, 10f, fly) * (1 - rise)
        // All the way around its head, ears and all, so that nobody gets it on the nose. It hangs in the air on top.
        val angle = (LOW + (180f - 2 * LOW) * (fly + .055f * sin(TAU * fly))) * KidPainter.RAD
        val far = around(angle, PEBBLE_X, PEBBLE_Y)
        val side = -way * cos(angle) * far / PEBBLE_X
        r.propX = side * PEBBLE_X * scale * (1 - .15f * (1 - rise).pow(3))
        r.propY = -(52f + sin(angle) * far) * scale - carried
        r.propTurn = fly * 360f * way
        r.propSize = .9f
        val low = handY * scale + 14f
        val fromPaw = low - 14f * throwing
        val toPaw = low - 10f * catching
        r.arms(1f, -handX * scale, if (way > 0) fromPaw else toPaw, handX * scale, if (way > 0) toPaw else fromPaw)
        r.lookX = side.coerceIn(-1f, 1f)
        r.lookY = -1f + 1.1f * (1 - rise)
        // Its ears get out of the way.
        r.tilt = -4f * side
        r.lean = -3f * side
        r.headY = -2f * rise
        r.glee = 0f
        r.breath = sin(t * 2.4f)
    }

    // -- Standing around ----------------------------------------------------------------------

    /**
     * What never stops, whatever else is going on: noses, whiskers, ears and tails. [joy] is how lively it is.
     * It only adds to what the deed has set.
     */
    private fun murmur(r: Rig, t: Float, joy: Float) {
        when (species) {
            Species.panda -> r.ears(hump(frac(t / 5.3f), .6f, .66f) * 14f)
            Species.red_panda -> {
                r.tail += 6f * joy * sin(t * 2.2f)
                r.ears(-8f * hump(frac(t / 4.1f), .3f, .36f))
            }
            Species.fox -> {
                // Two ears with two opinions.
                r.earL += -15f * hump(frac(t / 3.7f), .2f, .27f)
                r.earR += 15f * hump(frac(t / 4.9f), .6f, .67f)
                r.tail += 9f * joy * sin(t * 1.9f)
            }
            Species.bunny -> {
                r.nose += sin(t * 21f) * (.35f + .65f * ease(2.4f * sin(t * 1.7f)))
                r.earL += -17f * hump(frac(t / 3.1f), .5f, .58f) + 2f * sin(t * 1.6f)
                r.earR += 21f * hump(frac(t / 4.3f), .1f, .18f) + 3f * sin(t * 1.3f + 1)
                r.tail += 8f * joy * sin(t * 12f) * hump(frac(t / 2.9f), .4f, .7f)
            }
            Species.bear -> r.ears(7f * hump(frac(t / 4.7f), .4f, .48f))
            Species.kitten -> {
                r.wave += .8f + .4f * joy
                r.earL += -13f * hump(frac(t / 3.9f), .7f, .76f)
                r.earR += 13f * hump(frac(t / 5.1f), .3f, .36f)
                r.nose += .4f * sin(t * 13f) * hump(frac(t / 3.3f), 0f, .4f)
            }
            Species.puppy -> {
                r.tail += 19f * joy * sin(t * 17f)
                r.ears(3f * sin(t * 2.3f))
                r.nose += .5f * sin(t * 15f) * hump(frac(t / 2.7f), .3f, .7f)
            }
            Species.penguin -> {
                val shiver = hump(frac(t / 4.4f), .5f, .68f)
                r.swingL += 15f * shiver * sin(t * 24f)
                r.swingR -= 15f * shiver * sin(t * 24f)
            }
            Species.otter -> {
                r.wave += .6f + .4f * joy
                r.nose += .6f * sin(t * 17f) * hump(frac(t / 2.3f), .2f, .6f)
            }
            Species.froglet -> r.puff = max(r.puff, .5f * hump(frac(t / 1.9f), .1f, .62f))
            Species.bat -> {
                // Listening to the furniture.
                r.earL += 11f * sin(t * 2.1f) + 8f * hump(frac(t / 2.7f), .2f, .34f) * sin(t * 30f)
                r.earR += 11f * sin(t * 2.7f + 2) + 8f * hump(frac(t / 3.3f), .6f, .74f) * sin(t * 30f)
            }
            Species.chinchilla -> {
                r.nose += sin(t * 25f) * (.3f + .7f * ease(2 * sin(t * 2.1f)))
                r.earL += 9f * sin(t * 1.4f)
                r.earR += 9f * sin(t * 1.1f + 2)
                r.tail += 5f * joy * sin(t * 2f)
            }
            Species.snake -> {
                r.tongue = max(r.tongue, flick(t, 2.6f))
                r.tail += 3f * joy * sin(t * 2f)
            }
        }
    }

    /** Out, two quick tastes, and in again, every [every] seconds. */
    private fun flick(t: Float, every: Float): Float {
        val u = frac(t / every)
        return hold(u, .5f, .55f, .74f, .8f) * (.7f + .3f * sin(t * 38f))
    }

    /** Nothing in its paws and nothing on its mind, for a deed to start from. */
    fun fresh(r: Rig, mood: Mood, t: Float) {
        r.clear()
        r.breath = sin(t * 2.1f)
        r.lids = if (mood == Mood.sleepy) .5f else 0f
    }

    /** Neutral, and where everything else begins and ends. At zero it is the portrait on the wall. */
    fun rest(r: Rig, mood: Mood, t: Float, quiet: Boolean = false) {
        fresh(r, mood, t)
        val sway = sin(t * 2.55f)
        r.headY = 2f * sway
        r.tilt = .85f * sway + when {
            mood == Mood.curious -> 10f
            mood == Mood.proud -> -5f
            stage != Stage.toddler -> 0f
            species == Species.bunny -> 3f
            species == Species.puppy -> 6f
            species == Species.red_panda -> -6f
            else -> -3.5f
        }
        // A server's happy bear has always laughed, for as long as there is nothing to look at.
        if (species == Species.bear && mood == Mood.happy) r.glee = 1f
        if (quiet) return
        r.tail = 2f * sway
        if (species == Species.otter) {
            r.hold(Prop.PEBBLE, 0f, lap * .92f)
            r.arms(1f, 33f, lap * 1.06f)
            r.propTurn = 3f * sway
        }
        if (snake && t > 0f) r.headX = 4f * sin(t * 1.3f)
        if (t > 0f) murmur(r, t, .5f)
    }

    /** A bat only ever stands on a floor for its portrait, and for as long as its wings are busy with a hug or a hiding place. */
    fun hover(r: Rig, t: Float, high: Float = 30f) {
        if (!bat || r.wrapped || r.pose == Pose.cuddle || r.roll != 0f || r.lids >= 1f) return
        r.wing = 1f
        r.flap = 9f + 27f * sin(t * 14f)
        r.lift = max(r.lift, high) + 5f * sin(t * 2.1f)
        r.dangle(0f, 4f * sin(t * 2.1f))
    }

    /** At a loose end: a look one way, a look the other way. */
    fun pause(r: Rig, mood: Mood, u: Float, dir: Float, t: Float) {
        rest(r, mood, t)
        r.glee = 0f
        val look = dir * (hold(u, 0f, .1f, .4f, .55f) - hold(u, .5f, .65f, .9f, 1f))
        r.yaw = 27f * look
        r.lookX = look
        r.lookY = -.25f * abs(look)
        r.tilt += 5f * look
        hover(r, t)
    }

    /** One paw up, if this animal is the kind that says hello to everybody. */
    private fun greet(r: Rig, t: Float, big: Boolean) {
        val wag = sin(t * if (big) 8f else 2.55f)
        when {
            snake -> {
                r.tailLift = 1f
                r.tail = (if (big) 11f else 4f) * wag
            }
            species == Species.penguin -> {
                r.armL = 1f
                r.armLX = -86f
                r.armLY = -6f - 17f * wag
            }
            bat -> {
                r.wing = 1f
                r.flap = 9f * wag - 4f
                r.armL = 1f
                r.armLX = -90f - 4f * wag
                r.armLY = -4f - 7f * wag
            }
            else -> {
                r.armL = 1f
                r.armLX = -91f - 6f * wag
                r.armLY = -3f - (if (big) 9f else 6f) * wag
            }
        }
    }

    /** The ten poses a server knows, each the way this animal would do it. They fit a picture frame. */
    fun pose(r: Rig, pose: Pose, mood: Mood, t: Float) {
        if (pose == Pose.sleep) {
            sleep(r, t)
            return
        }
        // Some of them bring their own ears and tail along.
        rest(r, mood, t, pose == Pose.bounce || pose == Pose.eat || pose == Pose.draw)
        if (pose != Pose.idle && r.prop == Prop.PEBBLE) {
            r.prop = Prop.NONE
            r.arms(0f, 0f, 0f)
        }
        r.pose = pose
        if (pose != Pose.idle) r.glee = 0f
        val slow = t / 3f
        when (pose) {
            Pose.idle -> if (stage == Stage.toddler && (species == Species.panda || species == Species.fox || species == Species.puppy)) greet(r, t, false)
            Pose.wave -> greet(r, t, true)
            Pose.bounce -> cheer(r, t, if (species == Species.froglet) .09f else .16f)
            Pose.splash -> {
                // Up, and both paws flat on the water.
                val slap = sin(t * 5.4f)
                if (bat) {
                    r.wing = 1f
                    r.flap = 20f * slap
                }
                if (snake) {
                    r.tailLift = 1f
                    r.tail = 10f * slap
                } else r.arms(1f, -91f, -3f - 13f * slap, 91f, -3f + 13f * slap)
                r.lean = 2.5f * slap
                r.glee = if (species == Species.otter || species == Species.froglet || species == Species.penguin) 1f else 0f
                r.ears(5f * slap)
                if (t > 0f) r.air(Fizz.DROPS)
            }
            Pose.eat -> snack(r, frac(slow), slow.toInt(), t, treat(0), false)
            Pose.draw -> doodle(r, frac(slow), t, false)
            Pose.cuddle -> cuddle(r, t)
            Pose.peek -> {
                r.x = -13f
                r.tilt = -13f
                peek(r, t)
            }
            Pose.think -> {
                r.tilt = 10f + 2f * sin(t * 1.7f)
                r.lookX = .65f
                r.lookY = -.4f
                when {
                    snake -> {
                        r.armR = 1f
                        r.armRX = 44f
                        r.armRY = mouth + 29f + 2f * sin(t * 3f)
                    }
                    species == Species.kitten || species == Species.fox -> r.tail += 12f * sin(t * 1.5f)
                    else -> Unit
                }
                if (!snake) {
                    r.armR = 1f
                    r.armRX = 20f
                    r.armRY = 3f + 2f * sin(t * 3f)
                }
                if (bat) r.ears(6f * sin(t * 4f))
            }
            else -> Unit
        }
    }

    /** Somebody is here to hold on to. */
    private fun cuddle(r: Rig, t: Float) {
        val squeeze = .5f - .5f * cos(t * 2.4f)
        r.hold(Prop.HEART, 0f, lap * .92f, -5f + 2f * sin(t * 1.2f), 1f + .06f * squeeze)
        r.arms(1f, 33f - 3f * squeeze, lap * 1.06f)
        r.lean = 2.5f * sin(t * 1.2f)
        when (species) {
            // Rather its own tail than anything else in the world.
            Species.red_panda -> r.reach = 1f
            Species.kitten -> {
                val knead = sin(t * 5f)
                r.armLY += 6f * knead
                r.armRY -= 6f * knead
                r.lids = .55f
            }
            Species.bear -> r.glee = 1f
            Species.bat -> {
                // Both hands are taken, so the wings come round for the rest of the hug.
                r.wing = .74f + .1f * squeeze
                r.flap = 12f + 18f * squeeze
            }
            Species.penguin -> r.tilt += 6f * sin(t * 1.2f)
            Species.bunny -> r.ears(10f + 6f * squeeze)
            Species.puppy -> {
                r.tail += 15f * sin(t * 19f)
                r.ears(6f * squeeze)
            }
            Species.snake -> {
                r.armR = 1f
                r.armRX = 0f
                r.armRY = lap * .92f + 7f
            }
            else -> Unit
        }
    }

    /** Joy. [room] keeps it inside a small picture, or lets it go. */
    fun cheer(r: Rig, t: Float, room: Float = 1f) {
        r.tilt *= .4f
        r.mouth = 1f
        r.prop = Prop.NONE
        r.toes = 1f
        val jump = abs(sin(t * 5.4f))
        when (species) {
            Species.panda -> {
                val rock = sin(t * 5.4f)
                r.lean = 9f * rock
                r.lift = 9f * jump
                r.arms(1f, -89f + 3f * rock, -12f - 8f * rock, 89f + 3f * rock, -12f + 8f * rock)
                r.footLY = -12f * max(0f, rock)
                r.footRY = -12f * max(0f, -rock)
            }
            Species.red_panda -> {
                val sway = sin(t * 6f)
                r.tall = 1.04f + .04f * room
                r.arms(1f, -94f - 4f * sway, -36f * scale, 94f - 4f * sway, -36f * scale)
                r.lean = 3f * sway
                r.tail = -26f + 10f * sin(t * 8f)
                r.lift = 7f * jump
            }
            Species.fox -> {
                hopUp(r, t, 1.05f, 60f, 15f, room)
                r.arms(1f, 86f, -8f)
                // Held high, as it's the first thing to touch the floor in a turn.
                r.tail = -16f + 14f * sin(t * 6f)
            }
            Species.bunny -> {
                hopUp(r, t, .8f, 74f, 22f, room)
                r.arms(1f, 84f, -6f)
            }
            Species.bear -> {
                r.lift = 14f * jump
                r.tall = 1 - .08f * (1 - jump) * (1 - jump)
                r.wide = 1 + .05f * (1 - jump)
                r.arms(1f, 86f, -6f - 8f * jump)
                r.glee = 1f
            }
            Species.kitten -> {
                hopUp(r, t, .95f, 48f, 9f, room)
                val bat = sin(t * 13f)
                r.arms(1f, -82f, -24f - 17f * bat, 82f, -24f + 17f * bat)
                r.wave = 1.7f
            }
            Species.puppy -> {
                r.lift = 20f * jump * (.6f + .4f * room)
                r.lean = 7f * sin(t * 10.8f)
                r.arms(1f, 80f, 6f - 12f * jump)
                r.ears(-26f * sin(t * 10.8f - 1f))
                r.tail = 32f * sin(t * 28f)
                r.tongue = 1f
            }
            Species.penguin -> {
                // Applause, with what there is.
                val clap = .5f + .5f * sin(t * 13f)
                r.arms(1f, 24f + 66f * clap, 15f - 7f * clap)
                r.lean = 7f * sin(t * 6.5f)
                r.lift = 9f * jump
                r.glee = 1f
            }
            Species.otter -> {
                r.hold(Prop.PEBBLE, 0f, 0f)
                juggle(r, t * .78f, t)
                r.mouth = 1f
                r.lift = 7f * jump
            }
            Species.froglet -> {
                hopUp(r, t, .95f, 76f, 6f, room)
                r.arms(1f, 88f, -20f)
                r.puff = .8f * (1 - r.lift / max(1f, 76f * room))
                r.glee = 1f
            }
            Species.bat -> {
                r.wing = 1f
                r.flap = 32f * sin(t * 15f)
                r.lift = (24f + 20f * room) + 7f * sin(t * 4f) * room - 24f * (1 - room)
                r.lean = 8f * sin(t * 4f)
                r.dangle(-2f, 5f * sin(t * 4f))
                r.arms(1f, 78f, -14f)
            }
            Species.chinchilla -> {
                hopUp(r, t, .5f, 56f * (.65f + .35f * sin(t * 2.2f).absoluteValue), 15f, room)
                r.arms(1f, 60f, -4f)
            }
            Species.snake -> {
                val sway = sin(t * 5f)
                r.tailLift = 1f
                r.tail = 9f * sin(t * 10f)
                r.headX = 13f * sway
                r.headY = -8f - 8f * abs(sway)
                r.tilt = 9f * sway
                r.tongue = .5f + .5f * sin(t * 12f)
            }
        }
        murmur(r, t, 1f)
    }

    private fun hopUp(r: Rig, t: Float, every: Float, height: Float, turn: Float, room: Float) {
        val high = height * room
        val twist = turn * min(1f, .5f + room)
        val u = frac(t / every)
        val air = hump(u, .1f, .74f)
        val land = hump(u, .72f, 1f) + hump(u, 0f, .12f)
        val way = if (floor(t / every).toInt() % 2 == 0) 1f else -1f
        r.lift = high * air
        r.tall = 1 + .1f * min(1f, .2f + 2f * room) * air - .13f * land
        r.wide = 1 - .06f * air + .09f * land
        r.lean = twist * way * sin(TAU * ((u - .1f) / .64f).coerceIn(0f, 1f))
        r.dangle(9f * air, 0f, twist * way * air)
        r.ears(-20f * sin(TAU * ((u - .1f) / .64f).coerceIn(0f, 1f)))
    }

    // -- Hanging out --------------------------------------------------------------------------

    /** Head down from a perch. Everything in its paws comes along, and looks the right way up to it. */
    private fun hang(r: Rig, t: Float, sway: Float = 5f) {
        r.roll = 180f
        // All of it hangs from its feet, so there's no sitting down.
        r.sit = 0f
        r.lift = HANG
        r.on(Ground.PERCH)
        r.lean = sway * sin(t * 1.15f)
        r.dangle(0f, 0f)
        r.tail = 0f
        r.breath = sin(t * 1.8f)
    }

    /**
     * Upside down there is no lap, only what is free between a chin and the feet that hold on. What is in its paws goes
     * there, [up] above its middle and [down] below it, and is as much smaller as it takes.
     */
    private fun cling(r: Rig, up: Float, down: Float) {
        r.headY -= if (baby) 14f else 9f
        val chest = if (baby) -4f else 2f
        val feet = (if (baby) .76f else .7f) * height
        r.propSize = min(r.propSize, (feet - chest) / (up + down))
        r.propY = min(r.propY, feet - down * r.propSize)
    }

    /**
     * The same for whoever is the right way up: there what is in its paws goes between its mouth and the floor. A head
     * that is as large as the rest of somebody makes some room for that as well.
     */
    private fun tuck(r: Rig, up: Float, down: Float) {
        val raise = if (baby) 8f else 4f
        r.headY -= raise
        // As far down as a muzzle goes that looks at its paws, and breathes.
        val chin = (if (snake) 10f else 7.5f) * scale + (if (r.sit > 0f && !snake) 2f else 0f) - raise + 3f
        val floor = height * (if (snake) 1f else 1 - .15f * r.sit) + 5f
        r.propSize = min(r.propSize, (floor - chin) / (up + down))
        r.propY = max(r.propY, chin + up * r.propSize)
    }

    private fun sitDown(r: Rig) {
        r.sit = 1f
        r.toes = 1f
        r.headY += if (snake) 0f else 2f
        r.footLA = 3f * sin(r.breath)
        r.footRA = -3f * sin(r.breath)
    }

    /** A handheld with a very small hero on it. */
    fun game(r: Rig, u: Float, loop: Int, t: Float) {
        val win = hold(u, .84f, .88f, .96f, 1f)
        val press = max(0f, sin(t * 11f))
        val other = max(0f, sin(t * 7.3f + 1))
        sitDown(r)
        if (bat) hang(r, t, 3f)
        r.hold(Prop.CONSOLE, 0f, lap * .86f, 3f * sin(t * 1.9f) + 5f * (press - other) * .5f, .96f)
        if (bat) cling(r, 31f, 32f) else tuck(r, 31f, 32f)
        val k = r.propSize / .96f
        val fist = 5f * win
        val y = r.propY + .1f * lap * k - fist
        r.propY -= fist
        r.work = u
        r.round = loop
        r.lookX = .3f * sin(t * 2.3f)
        r.lookY = .95f * (1 - win)
        r.headY += (if (bat) 7f * (1 - win) else -4f * win) - 2.5f * abs(sin(t * 4.6f))
        r.tilt = 4f * sin(TAU * u) + 2f * sin(t * 2.3f)
        r.glee = if (win > .4f) 1f else 0f
        r.mouth = if (win > .1f) win else .0f
        r.air(Fizz.PIXELS, .55f + .45f * win)
        if (snake) {
            // One end holds it up, and the same end presses the buttons.
            r.armR = 1f
            r.armRX = 48f * k
            r.armRY = y - .06f * lap * k + 3f * press
        } else {
            val grip = if (bat || species == Species.penguin) 49f else 43f
            r.arms(1f, -grip * k, y + 3.4f * press, grip * k, y + 3.4f * other)
        }
        when (species) {
            Species.kitten, Species.otter -> r.wave += .9f
            Species.red_panda, Species.fox -> r.tail += 12f * sin(t * 4.6f)
            Species.chinchilla -> r.ears(5f * sin(t * 9f))
            Species.bunny -> r.ears(-14f * win)
            Species.froglet -> r.tongue = 0f
            Species.penguin -> r.lean = 3f * sin(t * 4.6f)
            Species.panda -> {
                r.footLA = 16f * sin(t * 4.6f)
                r.footRA = 16f * sin(t * 4.6f + 1)
            }
            Species.bear -> r.lean = 2f * sin(t * 2.3f)
            else -> Unit
        }
        murmur(r, t, 1f)
    }

    /** What there is to play with in [room]. An otter brings its own. */
    fun toy(room: Room, pick: Int) = when {
        species == Species.otter && room != Room.bath -> Prop.PEBBLE
        room == Room.bath -> Prop.DUCKY
        room == Room.backyard -> if (bat || species == Species.chinchilla) Prop.LEAF else Prop.FLUTTER
        species == Species.kitten -> Prop.YARN
        species == Species.puppy || snake -> Prop.BALL
        bat -> Prop.LEAF
        species == Species.chinchilla && pick % 2 == 0 -> Prop.BALL
        room == Room.kitchen -> if (pick % 2 == 0) Prop.BALL else Prop.YARN
        else -> if (pick % 3 == 2) Prop.BALL else Prop.BLOCKS
    }

    fun play(r: Rig, toy: Prop, u: Float, loop: Int, t: Float) {
        r.work = u
        r.round = loop
        r.toes = 1f
        when (toy) {
            Prop.PEBBLE -> {
                r.hold(Prop.PEBBLE, 0f, 0f)
                juggle(r, u * 1.5f + loop * 1.5f, t)
                r.footLA = 6f * sin(TAU * u * 3)
                r.footRA = 6f * sin(TAU * u * 3)
            }
            Prop.BLOCKS -> {
                // One on two, and look what happens.
                sitDown(r)
                val lift = hold(u, .06f, .3f, .46f, .56f)
                val fall = hump(u, .72f, .94f)
                val x = blockX(u)
                // The blocks are on the floor, but its shoulders have come down with the rest of it.
                val y = blockY(u) - chin - scale * 52f - if (snake) 0f else .15f * height * r.sit
                r.hold(Prop.BLOCKS, 0f, 0f)
                r.work = u
                r.yaw = 17f
                r.tailSide = -1f
                if (snake) {
                    r.armR = .2f + .8f * lift
                    r.armRX = x - 6f
                    r.armRY = y
                } else {
                    r.arms(1f, -30f, lap, 46f, lap)
                    // From underneath, so that there is a block to be seen.
                    r.armRX = mix(50f, x - 6f, lift)
                    r.armRY = mix(lap, y + 21f, lift)
                    r.armLY = lap - 32f * fall
                    r.armLX = -30f - 30f * fall
                    if (fall > .1f) r.armRY = lap - 40f * fall
                }
                r.lookX = .9f
                r.lookY = .4f - .5f * lift
                r.headY += -4f * lift + 3f * fall
                r.tilt = 5f * lift - 4f * fall
                r.mouth = if (fall > .05f) fall else 0f
                r.glee = if (u > .84f) 1f else 0f
                r.air(Fizz.STARS, hump(u, .5f, .72f))
            }
            Prop.YARN -> {
                // Left paw, right paw, and it always comes back.
                val x = YARN * cos(TAU * u)
                val near = cos(TAU * u)
                val left = hump(u, .36f, .6f)
                val right = max(hump(u, .86f, 1.1f), hump(u, -.14f, .1f))
                r.sit = .45f
                r.tall = .96f
                r.headY += 8f
                r.hold(Prop.YARN, x, 0f, x * 2.6f)
                if (snake) {
                    r.armR = 1f
                    r.armRX = x + 20f
                    r.armRY = height * .74f
                } else r.arms(1f, -42f - 15f * left, height * .78f - 17f * left, 42f + 15f * right, height * .78f - 17f * right)
                r.yaw = 15f * near
                r.lookX = .85f * near
                r.lookY = .9f
                r.tilt = 6f * near
                r.lean = 3f * near
                r.ears(-5f)
                r.tail -= 8f * near
                r.wave = 1.5f
            }
            Prop.BALL -> if (snake || species == Species.puppy) {
                // On the tip of the nose for as long as anybody looks.
                val rock = sin(TAU * u * 2)
                val toss = hump(u, .7f, .95f)
                r.hold(Prop.BALL, 9f * rock, -(chin + scale * 52f) + chin - 100f * scale - 21f - 34f * toss, 90f * rock, .9f)
                r.headX = 11f * rock
                r.tilt = 6f * rock
                r.lookY = -1f
                r.headY = -4f - 7f * toss + 5f * hump(u, .62f, .74f)
                if (snake) {
                    r.tailLift = .5f + .5f * toss
                } else r.arms(1f, 82f, 4f - 8f * rock)
                r.glee = if (toss > .3f) 1f else 0f
            } else {
                // Two bounces, and into the paws.
                val k = frac(u * 2)
                val fall = 4 * (k - .5f) * (k - .5f)
                val x = 90f
                r.yaw = 16f
                r.tailSide = -1f
                r.hold(Prop.BALL, x, mix(height - 24f, 21f, fall), u * 360f, .92f)
                r.arms(1f, -32f, lap * .7f - 12f * fall, 88f, -2f + 44f * (1 - fall).pow(3))
                r.lookX = .9f
                r.lookY = .9f - 1.2f * fall
                r.lean = 4f - 3f * fall
                r.tall = 1 + .03f * fall
                if (species == Species.chinchilla || species == Species.bunny || species == Species.froglet) r.lift = 17f * hump(k, .1f, .55f)
            }
            Prop.DUCKY -> {
                // It says the same thing every time. That is what's so good about it.
                val squeeze = hump(frac(u * 2), .3f, .52f)
                if (!bat) sitDown(r)
                r.hold(Prop.DUCKY, 0f, lap * .78f, 4f * sin(TAU * u), 1f)
                tuck(r, 36f, 27f)
                val k = r.propSize
                val y = r.propY + .2f * lap * k
                r.propY -= 4f * squeeze
                r.work = squeeze
                if (bat) {
                    r.wing = 1f
                    r.flap = 30f * sin(t * 15f)
                    r.lift = 30f + 5f * sin(t * 2f)
                    r.dangle(0f, 4f * sin(t * 2f))
                }
                if (snake) {
                    r.armR = 1f
                    r.armRX = 26f * k
                    r.armRY = y + .12f * lap * k
                } else r.arms(1f, (37f - 7f * squeeze) * k, y)
                r.lookY = .8f * (1 - squeeze)
                r.headY -= 5f * squeeze
                r.tilt = 5f * sin(TAU * u)
                r.glee = if (squeeze > .15f) 1f else 0f
                r.mouth = squeeze
                r.air(Fizz.DROPS, .5f + .5f * squeeze)
            }
            Prop.FLUTTER -> {
                // Almost. Almost! Almost.
                // From one side to the other over the top of its head, and never in front of its face.
                val over = sin(TAU * u)
                val near = hump(frac(u * 2), .28f, .72f)
                val side = if (over >= 0) 1f else -1f
                val angle = (90f - 78f * over) * KidPainter.RAD
                val far = around(angle, 140f, 122f) * scale
                r.lift = 30f * small * near
                // It doesn't jump along with whoever is after it.
                r.hold(Prop.FLUTTER, cos(angle) * far, -52f * scale - sin(angle) * far + if (snake) 0f else r.lift, 20f * cos(TAU * u), 1f)
                r.lookX = over
                r.lookY = -1f + .5f * abs(over)
                r.yaw = 21f * over
                r.tailSide = -over
                r.tall = 1 + .09f * near - .05f * hump(frac(u * 2), .12f, .3f)
                r.dangle(8f * near, 0f)
                r.headY = -4f
                // One paw after the other, out past the cheek, and both rest while it goes by overhead.
                val reach = ease((abs(over) - .3f) / .6f)
                if (snake) {
                    r.lift = 0f
                    r.tailLift = near
                    r.headY = -22f * near
                    r.headX = 7f * over
                } else if (side > 0) {
                    r.arms(1f, -48f, lap * .5f, mix(48f, 114f * scale, reach), mix(lap * .5f, -24f * scale, reach))
                } else r.arms(1f, mix(-48f, -114f * scale, reach), mix(lap * .5f, -24f * scale, reach), 48f, lap * .5f)
                r.glee = 0f
                r.mouth = .5f + .5f * near
            }
            else -> {
                // It sinks past one cheek, gets blown up again, and nobody minds.
                val fall = min(1f, u / .8f)
                val down = (fall * fall * .7f + fall * .3f) * (1 - ease((u - .82f) / .18f))
                val x = sin(TAU * u * 1.5f) * (1 - .4f * fall)
                val blow = hold(u, .78f, .84f, .93f, 1f)
                r.hold(Prop.LEAF, 146f * scale + 12f * x, mix(-146f * scale, -20f * scale, down), 50f * sin(TAU * u * 2 + 1), 1f)
                r.yaw = 17f
                r.tailSide = -1f
                r.lookX = .9f
                r.lookY = mix(-1f, .5f, down)
                r.tilt = 4f * x + 3f * down
                if (bat) {
                    r.wing = 1f
                    r.flap = 30f * sin(t * 15f)
                    r.lift = 46f + 9f * sin(t * 2f)
                    r.x = 14f * x
                    r.dangle(0f, 4f * sin(t * 2f))
                } else r.lift = 40f * small * abs(sin(TAU * u)) * if (species == Species.chinchilla) 1f else .4f
                // One paw waits underneath, well out of the way of its face.
                if (!snake) r.arms(1f, -36f, lap * .7f, mix(72f, 108f * scale, down), mix(lap * .7f, 24f * scale, down))
                r.puff = blow
                r.mouth = .7f * blow
            }
        }
        murmur(r, t, 1f)
    }

    /** A picture book, or a picture that isn't finished. */
    fun read(r: Rig, u: Float, loop: Int, t: Float) {
        sitDown(r)
        if (bat) hang(r, t, 3f)
        val page = ((u - .74f) / .16f).coerceIn(0f, 1f)
        val turning = hump(u, .72f, .94f)
        val across = ease(page) * (1 - ease((u - .9f) / .1f))
        val wow = hold(u, .42f, .48f, .6f, .68f)
        r.hold(Prop.BOOK, 0f, lap * .9f, 2f * sin(t * 1.1f), 1f)
        if (bat) cling(r, 41f, 41f) else tuck(r, 43f, 41f)
        val k = r.propSize
        val y = r.propY + .15f * lap * k
        r.work = ease(page)
        r.round = loop
        r.arms(1f, 52f * k, y)
        if (snake) {
            // Coils make a good lectern, and the tail turns the pages.
            r.armR = 1f
            r.armRX = mix(60f, -30f, across) * k
            r.armRY = r.propY - 19f * turning * k
        } else {
            r.armRX = mix(52f, -26f, across) * k
            r.armRY = y - 19f * turning * k
        }
        // Along every line, and back to the start of the next one.
        val line = frac(u / .72f * 3)
        r.lookX = mix(-.85f, .85f, if (u < .72f) ease(line / .82f) * (1 - ease((line - .85f) / .15f)) else ease((u - .72f) / .05f) * (1 - ease(page)))
        r.lookY = .95f
        // A page on its way over stands up, and a chin makes way for it.
        r.headY += if (bat) 7f - 4f * wow else -max(4f * wow, 7.5f * turning)
        r.tilt = mix(-4f, 4f, .5f + .5f * r.lookX) + 3f * wow
        r.mouth = .55f * wow
        r.ears(7f * wow)
        r.air(Fizz.SPARKS, .8f * wow)
        when (species) {
            Species.panda -> {
                r.footLA += 9f * sin(t * 2f)
                r.footRA += 9f * sin(t * 2f + 1)
            }
            Species.puppy -> r.tail += 12f * wow * sin(t * 20f)
            Species.froglet -> r.puff = .7f * wow
            else -> Unit
        }
        murmur(r, t, .7f)
    }

    fun doodle(r: Rig, u: Float, t: Float, seated: Boolean = true) {
        val proud = hold(u, .8f, .87f, .95f, 1f)
        if (seated) {
            sitDown(r)
            if (bat) hang(r, t, 2f)
        }
        val drawn = (u / .78f).coerceIn(0f, 1f)
        val aside = -11f * (1 - proud)
        r.hold(Prop.PAD, aside, lap * .9f, -4f + 8f * proud + 2f * sin(t * 1.2f), 1f)
        val hanging = bat && seated
        if (hanging) cling(r, 43f, 42f) else tuck(r, 42f, 42f)
        val k = r.propSize
        val middle = r.propY
        // Up with it, and with the chin above it.
        val shown = (if (hanging) 7f else 5f) * proud
        r.propY -= shown
        r.work = drawn
        // While everybody admires it, the crayon goes back to where the next one starts.
        val at = if (u > .9f) 0f else drawn
        val hop = ease((at - .52f) / .04f) * if (at < .56f) 1f else 0f
        // The paw is at the other end of the crayon, beside the picture rather than on top of it.
        val tip = mix(crayonX(at), 17f, hop) + 35f
        val x = aside + tip * k
        // Upside down its feet are right behind the paper, and this paw stays off them.
        val y = (middle + (mix(crayonY(at), 18f, hop) + 12f) * k).let { if (hanging) min(it, middle + 42f * k - 16f) else it }
        if (snake) {
            r.armR = 1f
            r.armRX = mix(x - 4f, 44f, proud)
            r.armRY = y
        } else {
            val low = middle + .12f * lap * k - shown
            r.arms(1f, aside - 49f * k, low, mix(x, 49f * k, proud), mix(y, low, proud))
        }
        r.lookX = mix((aside + tip - 28f) / 42f, 0f, proud)
        r.lookY = .95f * (1 - proud)
        r.headY += if (hanging) 6f * (1 - proud) else -4f * proud
        r.tilt = mix(6f + 2f * sin(t * 2f), -5f, proud)
        r.glee = if (proud > .5f) 1f else 0f
        r.mouth = proud
        if (proud > 0f) r.air(Fizz.STARS, proud)
        murmur(r, t, .7f)
        // Nobody has to taste its paper.
        if (snake) r.tongue = 0f
    }

    /** Everybody's favourite, and now and then the other one. */
    fun treat(pick: Int) = when (species) {
        Species.panda, Species.red_panda -> Prop.BAMBOO
        Species.fox -> if (pick % 2 == 0) Prop.BERRY else Prop.APPLE
        Species.bunny -> Prop.CARROT
        Species.bear -> if (pick % 2 == 0) Prop.HONEY else Prop.APPLE
        Species.kitten, Species.penguin, Species.otter -> Prop.FISH
        Species.puppy -> Prop.BISCUIT
        Species.froglet -> if (pick % 2 == 0) Prop.BUG else Prop.BERRY
        Species.bat -> if (pick % 2 == 0) Prop.BERRY else Prop.APPLE
        Species.chinchilla -> if (pick % 2 == 0) Prop.BERRY else Prop.APPLE
        Species.snake -> Prop.SUNBERRY
    }

    /** Four bites: up, chomp, and a good long chew in between. */
    fun snack(r: Rig, u: Float, loop: Int, t: Float, food: Prop, seated: Boolean = true) {
        if (seated) sitDown(r)
        r.round = loop
        if (food == Prop.BUG) {
            // Served at eye level, and eaten from a distance.
            val k = frac(u * 2)
            val snap = hump(k, .36f, .5f)
            val gulp = hump(k, .5f, .8f)
            val side = if (u < .5f) 1f else -1f
            val x = side * (min(130f * scale, 134f) + 7f * sin(t * 3.1f) * (1 - snap))
            val y = -66f * scale + 9f * sin(t * 5.3f) * (1 - snap)
            r.hold(Prop.BUG, x, y, 0f, if (k < .43f) ease(k * 8) else 0f)
            r.tongue = snap
            r.mouth = snap
            val seen = hold(k, 0f, .14f, .5f, .64f)
            r.yaw = 13f * side * seen
            r.lookX = .8f * side * seen
            r.lookY = -.6f * seen
            r.puff = max(.25f, gulp)
            r.glee = if (gulp > .2f) 1f else 0f
            r.headY += 5f * gulp
            r.arms(1f, 42f, height * .9f)
            murmur(r, t, .8f)
            return
        }
        val k = u * 4
        val bite = frac(k)
        val up = hold(bite, .02f, .2f, .34f, .5f)
        val chomp = hump(bite, .18f, .36f)
        val munch = hold(bite, .34f, .42f, .9f, 1f)
        val low = lap * .62f
        // What is left of it goes up to the mouth, top first.
        val left = (floor(k) + ease((bite - .28f) / .2f)) / 4f
        val y = mix(low + .25f * food.high, mouth + 9f * scale - .96f * mix(-food.high, food.high * .72f, left), up)
        r.hold(food, 0f, y, 4f * sin(TAU * u), .96f)
        // The bite is gone once the mouth has closed on it.
        r.work = (floor(k) + if (bite > .27f) 1f else 0f) / 4f
        r.mouth = .85f * hump(bite, .1f, .28f)
        r.chew = munch * sin(t * 15f)
        r.puff = if (species == Species.froglet) .3f * munch else 0f
        r.headY += 5f * chomp + 1.6f * munch * sin(t * 15f)
        r.tilt += 3f * sin(t * 2f) * munch
        r.lookY = .7f * (1 - munch)
        r.glee = if (munch > .3f) 1f else 0f
        r.air(Fizz.CRUMBS, max(chomp, .4f * munch))
        if (food == Prop.HONEY) {
            // One paw holds the pot. The other goes from the pot to the mouth.
            r.propX = -16f
            r.propY = lap * .82f
            r.propTurn = -8f
            r.arms(1f, -43f, lap * .98f, mix(7f, 15f, up), mix(lap * .38f, 9f * scale, up))
            r.tongue = chomp
            r.air(Fizz.HEARTS, .6f * munch)
        } else if (snake) {
            r.armR = 1f
            r.armRX = 16f
            r.armRY = y + 15f
        } else {
            // Both fists on the lower end, and under the chin with the last of it, so that there is still a face to see.
            r.arms(1f, if (species == Species.penguin) 39f else mix(27f, 24f, up * left), max(y + .3f * food.high, (if (species == Species.penguin) 18f else 7f) * scale))
        }
        if (bat) {
            r.sit = 0f
            r.wing = 1f
            r.flap = 26f * sin(t * 14f)
            r.lift = if (seated) 34f + 6f * sin(t * 1.9f) else 8f
            r.dangle(0f, 4f * sin(t * 1.9f))
        }
        when (species) {
            Species.bunny, Species.chinchilla -> r.nose += munch * sin(t * 30f)
            Species.otter -> r.wave += .6f
            Species.penguin -> r.tilt -= 15f * hump(bite, .3f, .6f)
            else -> Unit
        }
        murmur(r, t, .8f)
    }

    /** Nose to the glass and back to us. Every so often a look over the shoulder, to see who else has seen it. */
    fun watch(r: Rig, u: Float, loop: Int, t: Float, open: Boolean) {
        val side = if (loop % 2 == 0) 1f else -1f
        val glance = hold(u, GLANCE, GLANCED, .84f, .95f)
        // Straight ahead at either end, so that it can look back over the other shoulder next time.
        val some = hold(u, 0f, .12f, .93f, 1f)
        r.yaw = side * mix(180f - 12f * some, 52f, glance)
        r.tailSide = side * mix(.8f * some, -.9f, glance)
        r.headX = 7f * sin(TAU * u) * (1 - glance)
        r.headY = -4f - 3f * sin(TAU * u * 2) * (1 - glance)
        r.tilt = mix(8f * sin(TAU * u), 5f * side, glance)
        r.glee = if (glance > .7f && u < .82f) 1f else 0f
        r.mouth = .7f * glance
        r.lookX = -.4f * side * some
        r.lookY = -.3f
        if (open) r.headY -= 3f
        if (snake) {
            r.headY -= 14f
            r.tailLift = .4f
        } else if (species != Species.penguin) r.arms(.9f * (1 - glance), 72f, 13f)
        val perk = hump(frac(u * 2.5f), .2f, .5f)
        when (species) {
            Species.kitten, Species.otter -> r.wave += .9f
            Species.fox, Species.red_panda -> r.tail = 15f * sin(TAU * u * 2)
            Species.puppy -> r.tail = 16f * sin(t * 15f)
            Species.bunny -> r.earL -= 16f * perk
            Species.penguin -> {
                r.lean = 5f * sin(TAU * u * 2)
                r.arms(.6f, 66f, 20f - 15f * perk)
            }
            Species.froglet -> r.puff = perk
            Species.bear, Species.panda -> r.lean = 3f * sin(TAU * u * 2)
            Species.bat -> {
                r.wing = 1f
                r.flap = 26f * sin(t * 13f)
                r.lift = 44f + 8f * sin(TAU * u)
                r.dangle(0f, 3f * sin(t * 2f))
                r.arms(0f, 0f, 0f)
            }
            else -> Unit
        }
        r.ears(7f * perk)
        murmur(r, t, .7f)
    }

    /** First the long stretch everybody does, then the part that nobody else would think of. */
    fun groom(r: Rig, u: Float, loop: Int, t: Float) {
        r.round = loop
        val stretch = hold(u, .04f, .16f, .28f, .4f)
        val wash = hold(u, .44f, .54f, .88f, .98f)
        val k = ((u - .46f) / .5f).coerceIn(0f, 1f)
        r.toes = 1f
        r.tall = 1 + .1f * stretch
        r.wide = 1 - .05f * stretch
        r.mouth = 1.05f * hump(u, .12f, .36f)
        r.lids = max(r.lids, stretch)
        r.headY = -5f * stretch
        r.tilt = 7f * stretch
        val side = if (loop % 2 == 0) 1f else -1f
        when (species) {
            Species.panda -> {
                // Against the grain, where it can't quite reach.
                r.arms(max(stretch, wash), mix(-98f, -26f + 8f * sin(t * 15f), wash), mix(-34f, lap, wash), mix(98f, 78f, wash), mix(-34f, -24f + 9f * sin(t * 15f), wash))
                r.sit = wash
                r.lean = 9f * stretch + 5f * wash * sin(t * 7.5f)
                r.glee = if (wash > .5f) 1f else 0f
            }
            Species.red_panda -> {
                // The tail is brought round to the front and done properly, ring by ring.
                r.sit = wash
                r.arms(max(stretch, wash), mix(-98f, -33f, wash), mix(-38f, lap * .36f + 11f * sin(TAU * k * 3), wash), mix(98f, 34f, wash), mix(-38f, lap * .86f - 11f * sin(TAU * k * 3), wash))
                r.reach = wash
                r.headY += wash * (8f + 4f * sin(TAU * k * 3))
                r.tilt += 9f * wash
                r.tongue = wash * max(0f, sin(TAU * k * 3))
                r.lids = max(r.lids, .7f * wash)
            }
            Species.fox -> {
                // A bow, a shake from the nose down, and the coat is as good as new.
                val shake = hump(u, .5f, .86f)
                r.headY += 20f * stretch
                r.tall = 1 - .14f * stretch
                r.arms(stretch, 40f, height * .94f)
                r.roll = 0f
                r.lean = 7f * shake * sin(t * 38f)
                r.tilt += -14f * shake * sin(t * 38f - .9f)
                r.ears(20f * shake * sin(t * 38f - 1.6f))
                r.tail = -24f * stretch + 24f * shake * sin(t * 38f - 2.2f)
                r.lids = max(r.lids, if (shake > .2f) 1f else 0f)
                r.air(Fizz.SPARKS, hump(u, .8f, 1f))
            }
            Species.bunny -> {
                // One ear at a time, pulled down and combed from top to tip.
                val comb = sin(TAU * k * 3)
                val near = (-52f + 23f * comb) * scale
                r.arms(max(stretch, wash), mix(-98f, if (side < 0) -80f else -27f, wash), mix(-34f, if (side < 0) near else lap * .7f, wash),
                    mix(98f, if (side > 0) 80f else 27f, wash), mix(-34f, if (side > 0) near else lap * .7f, wash))
                if (side > 0) r.earR += wash * (34f + 7f * comb) else r.earL -= wash * (52f + 7f * comb)
                r.tilt += side * 11f * wash
                r.sit = .8f * wash
                r.lids = max(r.lids, .75f * wash)
            }
            Species.bear -> {
                // There must be a tree here somewhere. Up, down, and a sigh.
                val rub = sin(TAU * k * 4)
                r.arms(max(stretch, wash * .9f), mix(-99f, -40f, wash), mix(-32f, lap * .8f, wash), mix(99f, 40f, wash), mix(-32f, lap * .8f, wash))
                r.tall = r.tall - .07f * wash * (.5f - .5f * rub)
                r.wide = r.wide + .04f * wash * (.5f - .5f * rub)
                r.lean = 4f * wash * sin(TAU * k * 2)
                r.glee = if (wash > .4f) 1f else 0f
            }
            Species.kitten -> {
                // Lick the paw, and over the ear with it.
                val lick = hump(frac(k * 3), 0f, .46f)
                val wipe = hump(frac(k * 3), .44f, 1f)
                r.sit = max(.6f * wash, 0f)
                r.headY += 16f * stretch + 5f * wash
                r.tall = 1 - .13f * stretch
                r.arms(max(stretch, wash), -40f, mix(height * .94f, lap * .9f, wash), 40f, height * .94f)
                // Out under the cheek first, and then up along the edge of it to the ear. The eye stays clear.
                val px = mix(17f, 101f * scale, ease(wipe * 1.3f))
                val py = mix(4f, -76f * scale, ease((wipe - .36f) / .64f))
                r.elbow = 26f * wash
                if (side > 0) {
                    r.armRX = mix(40f, px, wash)
                    r.armRY = mix(height * .94f, py, wash)
                } else {
                    r.armLX = mix(-40f, -px, wash)
                    r.armLY = mix(height * .94f, py, wash)
                    r.armRX = mix(40f, 40f, wash)
                    r.armRY = mix(height * .94f, lap * .9f, wash)
                }
                r.tongue = wash * lick
                if (side > 0) r.earR += 23f * wash * wipe else r.earL -= 23f * wash * wipe
                r.tilt += side * 8f * wash
                r.lids = max(r.lids, .8f * wash)
                r.wave = 1.2f
            }
            Species.puppy -> {
                // Something behind the ear. The foot knows.
                val scratch = wash * sin(t * 34f)
                r.headY += 20f * stretch
                r.tall = 1 - .15f * stretch
                r.arms(stretch, 42f, height * .93f)
                r.sit = wash
                r.tilt += 17f * wash + 2f * scratch
                r.lean = -6f * wash
                // Once it sits, the whole leg comes up and round to just under the ear.
                val up = ease((wash - .5f) * 2)
                r.scratch = up
                r.footRX = (102f * scale - if (baby) 25f else if (stage == Stage.big_kid) 41f else 46f) * up
                r.footRY = (304f - .85f * height + 9f * scale - if (baby) 300f else 285f) * up + 8f * scratch * up
                r.footRA = -38f * up + 12f * scratch * up
                r.earR += -11f * wash + 11f * scratch
                r.tail = 24f * stretch * sin(t * 20f)
                r.glee = if (wash > .4f) 1f else 0f
                r.tongue = .7f * wash
                r.mouth = max(r.mouth, .6f * wash)
            }
            Species.penguin -> {
                // Under the flipper, feather by feather.
                val nibble = sin(t * 17f)
                val under = mix(-26f, .42f * height + if (baby) 18f else 8f, wash)
                r.arms(max(stretch, .9f * wash), -96f, under, 96f, under)
                r.yaw = side * 42f * wash
                r.tilt += side * (25f * wash + 3f * nibble * wash)
                r.headX = side * 17f * wash
                r.headY += 12f * wash
                r.lids = max(r.lids, .8f * wash)
                r.lean = -side * 4f * wash
            }
            Species.otter -> {
                // Both cheeks at once, very fast.
                val rub = sin(t * 21f)
                r.arms(max(stretch, wash), mix(-98f, -58f - 6f * rub, wash), mix(-36f, (-8f - 9f * rub) * scale, wash), mix(98f, 58f - 6f * rub, wash), mix(-36f, (-8f + 9f * rub) * scale, wash))
                r.sit = .9f * wash
                r.prop = Prop.NONE
                r.tilt += 5f * wash * rub
                r.glee = if (wash > .4f) 1f else 0f
                r.air(Fizz.DROPS, .7f * wash)
            }
            Species.froglet -> {
                // Both legs as far as they go, which is far. Then the eyes, which have no lids to speak of.
                val wipe = sin(TAU * k * 3)
                r.lift = 30f * stretch
                r.footLY = 30f * stretch
                r.footRY = 30f * stretch
                r.footLX = -15f * stretch
                r.footRX = 15f * stretch
                r.footLA = 25f * stretch
                r.footRA = 25f * stretch
                r.arms(max(stretch, wash), mix(-98f, -72f, wash), mix(-44f, (-86f + 21f * wipe) * scale, wash), mix(98f, 72f, wash), mix(-44f, (-86f - 21f * wipe) * scale, wash))
                r.sit = wash
                r.lids = if (wash > .3f) 1f else r.lids
                r.puff = wash * (.5f + .5f * wipe)
                r.air(Fizz.DROPS, .5f * wash)
            }
            Species.bat -> {
                // Head down, one wing at a time, to the very last finger.
                hang(r, t, 3f)
                r.tall = 1f
                r.wide = 1f
                r.wing = max(stretch, wash)
                r.flap = -12f * stretch + 15f * wash * sin(TAU * k * 2)
                r.arms(max(stretch, .8f * wash), -62f, 2f, 62f, 2f)
                r.yaw = 27f * wash * sin(TAU * k)
                r.tongue = wash * max(0f, sin(t * 9f))
                r.tilt += 8f * wash * sin(TAU * k)
            }
            Species.chinchilla -> {
                // Round and round in the dust until nothing can be seen of it.
                val spin = ((u - .42f) / .5f).coerceIn(0f, 1f)
                val roll = ease(spin)
                val ball = hold(u, .38f, .48f, .86f, .96f)
                r.sit = ball
                r.headY += 13f * ball
                r.roll = if (spin <= 0f || spin >= 1f) 0f else 720f * roll * side
                r.lift = 12f * ball * abs(sin(TAU * roll * 2))
                r.x = 20f * sin(TAU * roll) * side
                r.arms(max(stretch, ball), mix(-96f, -34f, ball), mix(-30f, lap * .5f, ball), mix(96f, 34f, ball), mix(-30f, lap * .5f, ball))
                r.glee = if (ball > .3f) 1f else 0f
                r.ears(-9f * ball)
                r.air(Fizz.DUST, max(ball, hump(u, .84f, 1f)))
            }
            Species.snake -> {
                // All the way up, a long S, and the shiver that runs from there down to the tip.
                val bend = sin(TAU * k)
                r.tall = 1f + .06f * stretch
                r.wide = 1f
                r.headY = -31f * stretch - 15f * wash
                r.headX = 21f * bend * wash
                r.tilt = 7f * stretch - 13f * bend * wash
                r.tailLift = max(stretch, .6f * wash)
                r.tail = 15f * wash * sin(t * 19f) * (1 - k)
                r.lids = max(r.lids, .8f * wash)
                r.air(Fizz.SPARKS, wash)
            }
        }
        murmur(r, t, .5f)
    }

    /** Nothing at all, done properly. */
    fun lounge(r: Rig, u: Float, loop: Int, t: Float) {
        r.round = loop
        val swing = sin(TAU * u * 2)
        r.air(Fizz.NOTES, .9f)
        r.toes = 1f
        r.breath = sin(t * 1.7f)
        r.on(Ground.CUSHION)
        when (species) {
            Species.panda -> {
                r.form = Form.RECLINE
                r.arms(1f, -15f + 5f * swing, 2f, 32f, 4f)
                r.footLA = 12f * swing
                r.footRA = -12f * swing
                r.lids = .45f
                r.headY = 2f * swing
                r.hold(Prop.BAMBOO, 4f, 0f, 24f + 5f * swing, .76f)
            }
            Species.red_panda -> {
                // The best pillow is one you've grown yourself.
                r.sit = 1f
                r.reach = 1f
                r.arms(1f, -35f, lap * .34f, 37f, lap * .95f)
                r.headX = 9f
                r.headY = 7f
                r.tilt = 12f + 3f * swing
                r.lean = 3f * swing
                r.glee = 1f
            }
            Species.fox -> {
                r.form = Form.CURL
                r.reach = .25f
                r.headY = -4f + 2f * swing
                r.tilt = 5f * swing
                r.lids = .4f
                r.earL += 9f * max(0f, swing)
                r.earR += 9f * max(0f, -swing)
            }
            Species.bunny -> {
                r.form = Form.CURL
                r.earL = 11f * swing - 5f
                r.earR = 11f * swing
                r.headY = -3f + 2f * swing
                r.tilt = 4f * swing
                r.glee = if (u in .3f.. .7f) 1f else 0f
            }
            Species.bear -> {
                val pat = abs(sin(TAU * u * 2))
                r.form = Form.RECLINE
                r.arms(1f, -14f, 3f - 10f * pat, 32f, 3f - 10f * (1 - pat))
                r.footLA = 8f * swing
                r.footRA = 8f * swing
                r.glee = 1f
                r.mouth = .35f * pat
            }
            Species.kitten -> {
                // Somebody has to make the biscuits.
                val knead = sin(TAU * u * 3)
                r.sit = .7f
                r.arms(1f, -29f, height * .86f - 9f * knead, 29f, height * .86f + 9f * knead)
                r.lean = 2.4f * knead
                r.headY = 7f + 2f * abs(knead)
                r.tilt = 3f * knead
                r.lids = .72f
                r.wave = 1f
                r.air(Fizz.HEARTS, .7f)
            }
            Species.puppy -> {
                r.form = Form.CURL
                r.headY = 1f + 1.5f * swing
                r.tilt = 9f * sin(TAU * u)
                r.earR += 15f * max(0f, sin(TAU * u))
                r.earL += 15f * max(0f, -sin(TAU * u))
                r.tail = 23f * abs(sin(t * 7f))
                r.lookX = sin(TAU * u)
            }
            Species.penguin -> {
                val clap = .5f + .5f * sin(TAU * u * 4)
                r.sit = 1f
                r.lean = 7f * swing
                r.tilt = 5f * swing
                r.arms(1f, 26f + 46f * clap, 25f - 7f * clap)
                r.glee = 1f
            }
            Species.otter -> {
                r.form = Form.RECLINE
                r.hold(Prop.PEBBLE, 8f, -6f + 2f * swing, 6f * swing, .8f)
                r.arms(1f, -17f, 0f, 34f, 1f)
                r.footLA = 14f * swing
                r.footRA = -14f * swing
                r.lids = .35f
                r.wave = 1f
                r.on(Ground.RIPPLES)
            }
            Species.froglet -> {
                // The whole song is one note. It's a very good note.
                val sing = .5f - .5f * cos(TAU * u * 3)
                r.sit = 1f
                r.tall = .92f
                r.headY = 7f - 4f * sing
                r.arms(1f, 27f, height * .93f)
                r.puff = sing
                r.lids = .5f
                r.lean = 2f * swing
                r.on(Ground.LILY)
            }
            Species.bat -> {
                hang(r, t, 8f)
                r.wrap = 1f
                r.lids = .45f
                r.glee = if (u in .4f.. .7f) 1f else 0f
            }
            Species.chinchilla -> {
                // Looks like a cushion on a cushion. Vibrates.
                r.form = Form.CURL
                r.headY = -2f + 2f * swing
                r.headX = .7f * sin(t * 47f)
                r.tilt = 4f * swing
                r.lids = .6f
                r.ears(6f * swing)
                r.reach = .6f
            }
            Species.snake -> {
                // Somebody hums, and it can't help itself.
                r.headX = 19f * sin(TAU * u * 2)
                r.headY = -11f + 5f * cos(TAU * u * 4)
                r.tilt = -9f * cos(TAU * u * 2)
                r.tailLift = .5f + .5f * sin(TAU * u * 2)
                r.glee = if (u in .5f.. .9f) 1f else 0f
            }
        }
        murmur(r, t, .6f)
    }

    // -- Fast asleep --------------------------------------------------------------------------

    /** Nobody sleeps like anybody else. A few things go on: breath, a dream, an ear that is never quite off duty. */
    fun sleep(r: Rig, t: Float) {
        r.clear()
        val breath = sin(t * when (species) { Species.bear -> 1.05f; Species.chinchilla, Species.froglet -> 2.5f; else -> 1.6f })
        val dream = hump(frac(t / 7.3f + .1f), .62f, .9f)
        r.pose = Pose.sleep
        r.lids = 1f
        r.dozing = 1f
        r.breath = breath
        r.air(Fizz.SNORES)
        r.headY = 1.4f * breath
        r.aura = 0f
        when (species) {
            Species.panda -> {
                r.form = Form.RECLINE
                r.arms(1f, -22f, 5f, 37f, 9f)
                r.footLA = 5f * breath + 9f * dream
                r.footRA = -4f * breath
                r.mouth = .22f + .14f * breath
            }
            Species.red_panda -> {
                r.form = Form.CURL
                r.reach = 1f
                r.tail = 1.6f * breath + 7f * dream * sin(t * 9f)
            }
            Species.fox -> {
                // The nose goes under the tail, or it gets cold.
                r.form = Form.CURL
                r.reach = 1f
                r.tail = 1.5f * breath
                r.earL = -13f * dream * max(0f, sin(t * 11f))
            }
            Species.bunny -> {
                r.form = Form.CURL
                r.earL = -62f
                r.earR = 38f + 2f * breath
                r.nose = dream * sin(t * 22f)
            }
            Species.bear -> {
                // One breath of this is three of anybody else's.
                r.form = Form.CURL
                r.headY = 3f * breath
                r.mouth = .18f + .2f * max(0f, breath)
                r.puff = max(0f, breath)
            }
            Species.kitten -> {
                r.form = Form.CURL
                r.reach = 1f
                r.tail = 1.5f * breath + 5f * dream * sin(t * 5f)
                r.earR = 15f * dream * max(0f, sin(t * 13f))
            }
            Species.puppy -> {
                // Chasing something. Nearly has it.
                r.form = Form.CURL
                r.footRA = 15f * dream * sin(t * 23f)
                r.ears(6f)
                r.tail = 14f * dream * sin(t * 13f)
                r.mouth = .1f
            }
            Species.penguin -> {
                // Standing up, head under a flipper, like its grandparents.
                // The wing is a pillow for its cheek, and the face stays out of it.
                r.lean = 2.2f * sin(t * .8f)
                r.yaw = if (baby) 15f else 20f
                r.tilt = (if (baby) 11f else 15f) + breath
                r.headX = if (baby) 6f else 10f
                r.headY = (if (baby) 4f else 8f) + 1.4f * breath
                r.armR = 1f
                r.armRX = 112f
                r.armRY = .36f * height + 8f
            }
            Species.otter -> {
                r.form = Form.RECLINE
                r.hold(Prop.PEBBLE, 8f, -6f, 4f * breath, .8f)
                r.arms(1f, -17f, 0f, 34f, 1f)
                r.lean = 2.6f * sin(t * 1.1f)
                r.footLA = 4f * breath
                r.footRA = -4f * breath
                r.wave = .5f
                r.on(Ground.RIPPLES)
            }
            Species.froglet -> {
                // As flat as a leaf, on a leaf.
                r.sit = 1f
                r.tall = .87f
                r.wide = 1.05f
                r.headY = 17f + 1.2f * breath
                r.arms(1f, 30f, height * .94f)
                r.puff = .3f + .3f * breath
                r.on(Ground.LILY)
            }
            Species.bat -> {
                hang(r, t, 3.4f)
                r.wrap = 1f
                r.earL = -5f + 9f * dream * sin(t * 15f)
                r.earR = 5f
                r.headY = 1.4f * breath
            }
            Species.chinchilla -> {
                r.form = Form.CURL
                r.reach = 1f
                r.ears(22f)
                r.nose = dream * sin(t * 25f)
            }
            Species.snake -> {
                r.form = Form.BASK
                r.tilt = -9f
                r.tongue = .7f * hump(frac(t / 6.1f), .5f, .56f)
                r.tail = 1.5f * breath + 7f * dream * sin(t * 6f)
            }
        }
    }

    // -- In the egg ---------------------------------------------------------------------------

    fun egg(r: Rig, play: EggPlay, u: Float, loop: Int, t: Float) {
        r.round = play.ordinal
        r.work = 0f
        when (play) {
            EggPlay.ROCK -> {
                r.lean = 6f * sin(TAU * u)
                r.x = 9f * sin(TAU * u)
            }
            EggPlay.GLOW -> {
                // Lub-dub.
                val heart = hump(u, .08f, .3f) + .7f * hump(u, .32f, .52f)
                r.breath = heart
                r.wide = 1 + .025f * heart
                r.tall = 1 + .025f * heart
                r.air(Fizz.HEARTS, .8f * hump(u, .1f, .95f))
            }
            EggPlay.PEEK -> {
                // Two wiggles, and somebody has a look at who's there.
                val wiggle = hump(u, .04f, .2f) * sin(u * 110f) + hump(u, .24f, .4f) * sin(u * 110f)
                r.lean = 9f * wiggle
                r.work = hold(u, .46f, .54f, .86f, .93f)
                r.lookX = sin((u - .5f) * 15f)
                r.lids = if (hump(u, .66f, .71f) > 0f) 1f else 0f
            }
            EggPlay.CHIME -> {
                val hop = abs(sin(TAU * u))
                r.lift = 22f * hop
                r.tall = 1 - .1f * (1 - hop).pow(3) + .05f * hop
                r.wide = 1 + .07f * (1 - hop).pow(3) - .03f * hop
                r.lean = 4f * sin(TAU * u * .5f) * if (loop % 2 == 0) 1f else -1f
                r.air(Fizz.NOTES, .9f)
            }
        }
        if (play != EggPlay.GLOW) r.breath = .35f * (.5f + .5f * sin(t * 2.4f))
    }

    /**
     * Somebody has both hands around the shell. Whatever it was doing, it comes back down to the straw for this, glows,
     * and leans into it one way and the other. [merry] is a little quicker about it.
     */
    fun snuggle(r: Rig, merry: Boolean, t: Float) {
        r.round = EggPlay.GLOW.ordinal
        val beat = frac(t / if (merry) .8f else 1.15f)
        val heart = hump(beat, 0f, .34f) + .7f * hump(beat, .34f, .68f)
        r.breath = .5f + .5f * heart
        r.wide = 1 + .03f * heart
        r.tall = 1 + .02f * heart
        r.lean = (if (merry) 7f else 5f) * sin(t * if (merry) 8.5f else 3.6f)
        r.x = 1.5f * r.lean
        r.air(Fizz.HEARTS, .9f)
    }

    // -- Answers ------------------------------------------------------------------------------

    /**
     * Something in the room moved. Everybody looks, and everybody has a face for it. On top of whatever is going on:
     * [much] goes up to 1 and back, [dir] and [high] are where it came from in the picture, and [age] counts seconds.
     */
    fun notice(r: Rig, dir: Float, high: Float, much: Float, age: Float) {
        if (much <= 0f) return
        // Whoever is upside down has its own left and right, and its own up and down.
        val turn = r.roll * KidPainter.RAD
        val across = across(turn, dir, high)
        val down = (high * cos(turn) - dir * sin(turn)).coerceIn(-1f, 1f)
        // Asleep, but not deaf.
        val awake = 1 - r.dozing
        val g = much * awake
        val side = 9f * (4 * across).coerceIn(-1f, 1f)
        r.ears(side * (much - g))
        if (g <= 0f) return
        val prick = side * g
        val start = hump(age, 0f, .42f) * awake
        // Not from behind: whoever looks out of the window turns round for this.
        r.yaw = mix(r.yaw, 25f * across, g)
        r.lookX = mix(r.lookX, across, g)
        r.lookY = mix(r.lookY, down, g)
        // With its eyes open, however much fun it was having.
        r.glee *= 1 - g
        r.headY -= 4f * g
        if (r.form != Form.UPRIGHT) {
            r.ears(9f * g)
            return
        }
        // The rest takes both feet on the floor, and comes and goes with them.
        val tipped = abs(r.roll) % 360f
        val feet = 1 - ease(min(tipped, 360f - tipped) / 60f)
        r.ears(prick * (1 - feet))
        if (feet > 0f) reply(r, dir, g * feet, start * feet, age)
    }

    private fun across(turn: Float, dir: Float, high: Float) = (dir * cos(turn) + high * sin(turn)).coerceIn(-1f, 1f)

    /** How far somebody turned over by [roll] turns its face to see what is over there. */
    fun glance(roll: Float, dir: Float, high: Float) = 25f * across(roll * KidPainter.RAD, dir, high)

    /** To each its own face for it, for somebody who stands. */
    private fun reply(r: Rig, dir: Float, g: Float, start: Float, age: Float) {
        // Paws are free once there is nothing left in them, and only as far as what they held has gone.
        val free = if (r.prop == Prop.NONE) g * r.propSize.coerceIn(0f, 1f) else 0f
        when (species) {
            Species.panda -> {
                r.lean += 7f * dir * g
                r.footLY -= 9f * g * if (dir > 0) 1f else 0f
                r.footRY -= 9f * g * if (dir < 0) 1f else 0f
            }
            Species.red_panda -> {
                // Arms up. Just in case.
                r.raise(free, 96f, -40f * scale)
                r.tail -= 24f * g
                r.tall += .05f * g
            }
            Species.fox -> {
                r.ears(8f * g)
                r.tall -= .08f * g
                r.headX += 9f * dir * g
                r.tail += 15f * g * sin(age * 12f)
            }
            Species.bunny -> {
                r.lift += 24f * start
                r.earL += -13f * g
                r.earR += -25f * g
                r.nose += g * sin(age * 30f)
            }
            Species.bear -> {
                r.tilt += 10f * dir * g
                r.headX += 7f * dir * g
            }
            Species.kitten -> {
                r.ears(9f * g)
                r.tail -= 18f * g
                r.wave += .8f * g
                r.lift += 9f * start
            }
            Species.puppy -> {
                // Head on one side. Could it be a walk?
                r.tilt += 18f * dir * g
                r.ears(13f * g)
                r.tail += 26f * g * sin(age * 30f)
            }
            Species.penguin -> {
                r.raise(free, 88f, -2f + 9f * sin(age * 26f))
                r.lean += 6f * dir * g
            }
            Species.otter -> {
                r.tall += .08f * g
                r.headX += 6f * dir * g
                r.wave += g
            }
            Species.froglet -> {
                r.puff = max(r.puff, g)
                r.lift += 17f * start
                r.tongue = max(r.tongue, 0f)
            }
            Species.bat -> {
                r.ears(13f * g * sin(age * 24f))
                // Nobody gets off the floor in a blanket.
                r.lift += 13f * start * (1 - 2 * r.wrap).coerceIn(0f, 1f)
            }
            Species.chinchilla -> {
                r.lift += 34f * start
                r.ears(10f * g)
                r.nose += g * sin(age * 32f)
            }
            Species.snake -> {
                r.headY -= 17f * g
                r.headX += 11f * dir * g
                r.tongue = max(r.tongue, g * abs(sin(age * 11f)))
            }
        }
    }

    // -- Games --------------------------------------------------------------------------------

    /** Hiding, badly. Something always gives it away. */
    fun peek(r: Rig, t: Float) {
        val bob = sin(t * 3.4f)
        r.toes = 1f
        // Both paws are busy, so whatever they had is put down.
        r.prop = Prop.NONE
        r.glee = 0f
        if (!snake && !bat) r.arms(1f, 53f, -27f * height / 100f)
        r.headY += 2f * bob
        when (species) {
            Species.panda -> r.lean += 4f * bob
            Species.red_panda -> {
                r.tail = -24f + 9f * sin(t * 5f)
                r.ears(5f * bob)
            }
            Species.fox -> {
                r.ears(7f * sin(t * 6f))
                r.tail = 15f * sin(t * 4f)
            }
            Species.bunny -> {
                // The ears never understood this game.
                r.earL += -13f + 13f * sin(t * 5f)
                r.earR += -13f - 13f * sin(t * 5f)
                r.nose = sin(t * 24f)
            }
            Species.bear -> r.wide = 1 + .02f * bob
            Species.kitten -> {
                r.ears(-8f)
                r.wave = 1.6f
                r.x += 3f * sin(t * 19f) * hump(frac(t / 1.6f), .3f, .8f)
            }
            Species.puppy -> {
                r.tail = 28f * sin(t * 25f)
                r.x += 2f * sin(t * 25f)
            }
            Species.penguin -> {
                r.arms(1f, 70f, -33f - 11f * bob)
                r.lean += 5f * bob
            }
            Species.otter -> {
                r.nose = sin(t * 18f)
                r.wave = 1.4f
            }
            Species.froglet -> r.puff = .5f + .5f * bob
            Species.bat -> {
                // Behind its own wings, which would work if it weren't for the ears.
                r.arms(0f, 0f, 0f)
                r.wrap = .94f + .06f * bob
                r.headY += -4f + 2f * bob
                r.ears(9f * sin(t * 7f))
            }
            Species.chinchilla -> {
                r.nose = sin(t * 27f)
                r.ears(9f * sin(t * 4f))
                r.lift = 9f * abs(sin(t * 7f))
            }
            Species.snake -> {
                r.hide = 1f
                r.headY += 12f + 3f * bob
                r.tongue = flick(t, 1.1f)
                r.tail = 6f * sin(t * 6f)
            }
        }
    }

    /** Something exciting is in the air, and comes closer. [lively] is how exciting. */
    fun follow(r: Rig, t: Float, x: Float, y: Float, lively: Float) {
        r.prop = Prop.NONE
        r.arms(0f, 0f, 0f)
        r.toes = 1f
        r.yaw = 19f * x
        r.lookX = x
        r.lookY = y
        r.tilt = 4f * x
        r.headY = -3f + 2f * sin(t * 3f)
        val high = max(0f, -y)
        when (species) {
            Species.panda -> r.lean = 4f * sin(t * 3f) * lively
            Species.red_panda -> {
                r.arms(high * lively, 92f, -30f * scale)
                r.tail = -17f * lively + 7f * sin(t * 5f)
            }
            Species.fox -> {
                r.tall = 1 - .07f * lively
                r.x = 2.4f * sin(t * 21f) * lively
                r.tail = 15f * sin(t * 7f)
                r.ears(6f)
            }
            Species.bunny -> {
                r.ears(-9f + 7f * sin(t * 6f))
                r.lift = 9f * abs(sin(t * 6f)) * lively
            }
            Species.bear -> {
                r.arms(lively, 27f, lap * .5f)
                r.lean = 3f * sin(t * 2f)
            }
            Species.kitten -> {
                r.headY += 5f
                r.x = 2.6f * sin(t * 23f) * lively * hump(frac(t / 1.9f), .3f, .9f)
                r.wave = 1.7f
            }
            Species.puppy -> {
                r.tail = 27f * sin(t * 25f)
                r.lift = 8f * abs(sin(t * 8f)) * lively
                r.ears(-10f * abs(sin(t * 8f - .6f)) * lively)
                r.tongue = .8f
                r.mouth = .6f
            }
            Species.penguin -> {
                r.arms(1f, 82f, 7f + 13f * sin(t * 15f) * lively)
                r.lean = 5f * sin(t * 5f)
            }
            Species.otter -> {
                r.arms(1f, 22f, lap * .3f)
                r.wave = 1.3f
                r.tall = 1 + .04f * lively
            }
            Species.froglet -> {
                r.puff = .5f + .5f * sin(t * 4f)
                r.tall = 1 - .07f * lively
                r.sit = .5f
            }
            Species.bat -> {
                r.ears(9f * sin(t * 9f))
                r.wing = lively
                r.flap = 27f * sin(t * 14f)
                r.lift = 15f * lively + 4f * sin(t * 3f)
            }
            Species.chinchilla -> {
                r.lift = 15f * abs(sin(t * 7f)) * lively
                r.ears(7f * sin(t * 7f))
                r.nose = sin(t * 26f)
                r.arms(.8f, 28f, lap * .6f)
            }
            Species.snake -> {
                r.headY = -15f * (.4f + .6f * high) + 2f * sin(t * 3f)
                r.headX = 11f * x
                r.tailLift = .5f * lively + .3f * sin(t * 4f)
                r.tongue = flick(t, 1.2f)
            }
        }
        murmur(r, t, lively)
    }

    /** Both arms, or whatever there is instead, to where a star just was. */
    fun snatch(r: Rig, t: Float, x: Float) {
        follow(r, t, x, -1f, 1f)
        val jump = abs(sin(t * 7f))
        r.mouth = 1f
        r.glee = if (species == Species.bear || species == Species.penguin || species == Species.froglet) 1f else 0f
        when (species) {
            Species.snake -> {
                r.tailLift = 1f
                r.headY = -25f
                r.tail = 11f * sin(t * 14f)
            }
            Species.bat -> r.lift = 21f + 9f * jump
            Species.froglet -> {
                r.sit = 0f
                r.lift = 27f * jump
                r.tongue = .0f
                r.arms(1f, 98f, -32f)
            }
            Species.penguin -> {
                r.arms(1f, 94f, -8f - 12f * jump)
                r.lift = 9f * jump
            }
            else -> {
                r.lift = (if (species == Species.bunny || species == Species.chinchilla) 29f else 17f) * jump
                // Around a face, and a baby is mostly face.
                if (baby) r.arms(1f, 112f, -24f) else r.arms(1f, 101f, -42f * scale)
                r.tall = 1 + .06f * jump
            }
        }
    }

    /**
     * The same animal by itself in a picture frame, or on a page where somebody is choosing one: a little nothing, and
     * then the one thing nobody else does.
     */
    fun show(r: Rig, mood: Mood, t: Float, room: Float) {
        val every = quirk + 2.1f
        val u = (frac(t / every) * every - 1.1f) / quirk
        if (u <= 0f || u >= 1f) {
            rest(r, mood, t)
            hover(r, t, 12f)
            return
        }
        val dir = if (floor(t / every).toInt() % 2 == 0) 1f else -1f
        fresh(r, mood, t)
        quirk(r, u, dir, t, room)
        // It comes back from wherever that took it, as there is nobody here to walk it home.
        r.x += quirkReach * room * (quirkCarry(u) - .5f) * dir * hold(u, 0f, .2f, .8f, 1f)
        rest(still, mood, t)
        hover(still, t, 12f)
        r.mix(still, hold(u, 0f, .07f, .93f, 1f))
    }

    companion object {
        /** Far enough up that a sleeping bat is all there. */
        const val HANG = 40f
        /** When whoever watches the window begins to look back over its shoulder, and when it does. */
        const val GLANCE = .58f
        const val GLANCED = .68f
        /** How far a ball of yarn rolls to either side. */
        const val YARN = 66f
        /** What a pebble leaves free around a head, in the head's own units, and how far below its middle that begins, in degrees. */
        const val PEBBLE_X = 124f
        const val PEBBLE_Y = 120f
        private const val LOW = -40f

        /** The block that is being put on top: from the floor in front, up, over, and down onto the other two. */
        fun blockX(u: Float) = mix(46f, TOWER, ease((u - .12f) / .3f))

        fun blockY(u: Float) = mix(288f, 226f, ease((u - .08f) / .22f)) - 13f * hump(u, .1f, .46f)

        const val TOWER = 104f

        /** Where the crayon is on the pad: once around the sun, along its rays, and a flower. */
        fun crayonX(k: Float): Float = when {
            k < .34f -> -14f + 9f * cos(k / .34f * TAU)
            k < .56f -> -14f + 17f * cos((k - .34f) / .22f * TAU)
            k < .78f -> 17f + 2f * sin((k - .56f) * 40f)
            else -> 17f + 8f * cos((k - .78f) / .22f * TAU)
        }

        fun crayonY(k: Float): Float = when {
            k < .34f -> -4f + 9f * sin(k / .34f * TAU)
            k < .56f -> -4f + 17f * sin((k - .34f) / .22f * TAU)
            k < .78f -> mix(18f, 0f, (k - .56f) / .22f)
            else -> -7f + 8f * sin((k - .78f) / .22f * TAU)
        }
    }
}

/** What there is to do before there is anybody to do it. Names may be persisted. */
enum class EggPlay { ROCK, GLOW, PEEK, CHIME }
