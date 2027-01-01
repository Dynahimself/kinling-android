package dev.dyna.kinling.art

import androidx.compose.runtime.*
import dev.dyna.kinling.net.*
import kotlin.math.*

/**
 * One kid, busy with its own life. A [HangoutDirector] says what and where, a [SpeciesMotion] says how that looks, and
 * this is where the rest of the world gets a word in: whoever pets it, feeds it or plays with its curtains is answered on
 * the spot, and then it goes on with what it was doing.
 *
 * Nothing here is made while a frame is drawn, and only the [caption] can make anybody compose.
 */
class Hangout(private val species: Species, private val stage: Stage, private val seed: Int) {
    internal val director = HangoutDirector(species, stage, seed)
    private val motion = director.motion
    private val silhouette = Silhouette(species, stage)
    internal val rig = Rig()
    private val from = Rig()
    private val halfway = Rig()
    /** What it would look like if nothing in the room had moved, for as long as it [minds] that something did. */
    private val calm = Rig()
    private var minds = false
    /** How far round its face had come by itself, without starting over behind its back. */
    private var facing = 0f
    /** Where it looks instead, and how much of its attention that has: [much] of it when somebody tapped again, and where from. */
    private var target = 0f
    private var much = 0f
    private var heard = 0f
    private var dir = 0f
    private var high = 0f
    private var muchBefore = 0f
    private var dirBefore = 0f
    private var highBefore = 0f
    private var since = -1f
    private var lasts = .34f
    /** How far the walls have moved it from where it is, and how far they had when it began to do something else. */
    internal var nudge = 0f
        private set
    private var nudged = 0f
    /** How far outside it was when somebody wanted it in here, and how much of that it has come in since. */
    private var slip = 0f
    private var slid = 0f

    private var room: Room? = null
    private var pose = Pose.idle
    private var mood = Mood.happy
    private var asleep = false
    private var held = false
    private var hello = true

    private var now = -1f
    /** Its own time, which waits while somebody else has its attention. */
    private var own = 0f
    private var scene = 0
    /** How much of its mood there is space for around its head. */
    private var clear = 0f
    private var play = EggPlay.ROCK
    private var eggTurn = -1
    private var eggEnd = 0f
    private var eggStart = 0f

    private var width = 0f
    private var height = 0f
    private var unit = 1f
    private var back = 0f
    private var front = 0f

    /** Where its feet are in the picture, and how large it is there. */
    internal var x = 0f
        private set
    internal var y = 0f
        private set
    internal var size = 1f
        private set

    /** What it's up to, in two or three words. */
    var caption by mutableStateOf("")
        private set
    /** Everything [caption] could ever be for this one, so whoever writes it down knows how much room that takes. */
    internal val vocabulary = director.vocabulary + (ANSWERS + HangoutDirector.asleep(species) + SNUGGLED + EggPlay.entries.map(HangoutDirector::inside))

    /** What the kid is like by now. [held] is for as long as somebody has its attention, and [kid] then says how it looks. */
    internal fun mind(room: Room, light: Daylight, kid: Portrait, held: Boolean, corner: RoomToy = RoomToy.CLASSIC) {
        val moved = this.room != null && this.room != room && stage != Stage.egg
        // Where everybody sees it now, and that is where it stays if it has to.
        val there = across()
        val depth = depth()
        this.room = room
        pose = kid.pose
        mood = kid.mood
        asleep = kid.pose == Pose.sleep
        this.held = held
        silhouette.gear = kid.accessory
        director.mind(room, kid.mood, light, corner)
        if (moved && !asleep) {
            hello = false
            if (held) stay(there, depth)
            else {
                // Through the door, from the side it had been on.
                val side = if (there > 0) 1f else -1f
                slip = 0f
                director.begin(own, side * (director.reach + 190f), .3f)
                scene = -1
            }
        } else if ((held || asleep) && !still && abs(director.x(own)) > director.reach + 1f) stay(there, depth)
        if (caption.isEmpty()) caption = words()
    }

    /** Nobody is kept waiting outside the door. Its day goes on from here afterwards, and it comes in the rest of the way meanwhile. */
    private fun stay(there: Float, depth: Float) {
        val inside = there.coerceIn(-director.reach, director.reach)
        director.begin(own, inside, depth)
        slip = there - inside
        slid = 0f
    }

    /** The size of the picture. [inset] is the air above its head, and below its feet [foot] belongs to the small print. */
    internal fun stage(width: Float, height: Float, inset: Float, foot: Float) {
        if (this.width == width && this.height == height || width <= 0f || height <= 0f) return
        this.width = width
        this.height = height
        // A window can be folded down to less than the air above a head. There is still somebody in it.
        unit = min(width, .88f * height - inset).coerceAtLeast(1f) / 340f
        front = min(.5f * height + .5f * inset + 134f * unit, height - foot)
        // In a very wide window the floor starts lower.
        back = max(.775f * height, height / 2 + 93f * RoomArt.zoom(width, height)).coerceAtMost(front)
        director.within((width / 2 / unit - 116f).coerceIn(40f, 330f))
        now = -1f
    }

    /** One more frame. Asked twice for the same one, it only answers once. */
    internal fun settle(time: Float, impulse: RoomImpulse? = null) {
        if (time == now || width <= 0f) return
        val first = now < 0f
        val passed = if (first) 0f else max(0f, time - now)
        now = time
        // Nobody walks in its sleep. An egg never goes anywhere.
        if (!held && (egg || !asleep)) own += passed
        if (slip != 0f) {
            slid += passed * HURRY / abs(slip)
            if (slid >= 1f) slip = 0f
        }
        if (own == 0f && first && hello) director.begin(HELLO)
        val next = scene()
        if (next != scene) {
            if (!first && scene != 0) {
                // An answer goes on from one thing to the next, so it's no part of where it sets out from.
                from.copy(if (minds) calm else rig)
                // Nor does it go round behind its back from there, while its face is on this side.
                if (minds) from.turnPast(target, facing)
                nudged = nudge
                since = time
                lasts = .34f
            }
            scene = next
            words().let { if (it != caption) caption = it }
        }
        val room = rig.form == Form.UPRIGHT && rig.roll == 0f
        clear += ((if (room) hold(frac(time / 11f), .1f, .16f, .38f, .44f) else 0f) - clear) * min(1f, passed * 7f)
        pose(time)
        place()
        var base = rig.x
        if (since >= 0f) {
            val age = time - since
            if (age < 0f || age >= lasts) since = -1f
            else {
                if (rig.form != from.form || abs(rig.roll - from.roll) > 90f) lasts = .56f
                // Where it is going to end up, before it gets there.
                mindTheWalls(rig)
                val to = rig.x - base
                val part = ease(age / lasts)
                // It changes shape in the middle of it, and what it had goes before that and what it wants comes after. There
                // has to be room for all of that by then.
                var most = if (abs(to) > abs(nudged)) to else nudged
                for (i in ON_THE_WAY.indices) asked(ON_THE_WAY[i], base, 0f).let { if (abs(it) > abs(most)) most = it }
                // On the side it goes to, too.
                most += asked(.499f, base, most)
                most += asked(.5f, base, most)
                base = mix(from.x - nudged, base, part)
                rig.mix(from, part)
                rig.x = base + if (part < .5f) mix(nudged, most, ease(2 * part)) else mix(most, to, ease(2 * part - 1))
            }
        }
        if (impulse == null) minds = false else answer(impulse)
        mindTheWalls(rig)
        calm.x = rig.x
        nudge = rig.x - base
    }

    /** How much further the walls would move it, [part] of the way to what it is going to do at [there], if they had moved it by [most]. */
    private fun asked(part: Float, there: Float, most: Float): Float {
        halfway.copy(rig)
        halfway.mix(from, part)
        val x = mix(from.x - nudged, there, part) + most
        halfway.x = x
        mindTheWalls(halfway)
        return halfway.x - x
    }

    private val egg get() = stage == Stage.egg
    private val merry get() = pose == Pose.bounce
    private val greeting get() = hello && own < HELLO

    /** A number for what is going on. Whenever it changes, there's a transition to be made. */
    private fun scene(): Int {
        if (egg) {
            if (held) return if (merry) 91 else 90
            if (eggTurn < 0 || own >= eggEnd) hatchPlans()
            return 100 + eggTurn
        }
        if (asleep) return 1
        if (held) return 2 + pose.ordinal + 20 * mood.ordinal
        if (greeting) return 3000
        // Its own time starts over every hour. Nobody says hello again because of that.
        hello = false
        director.advance(own)
        if (own > 3600f && own - director.start < 1f) {
            val by = director.start
            own -= by
            director.rewind(by)
        }
        return 4000 + (director.turn % 1000) * 16 + director.step * 2 + if (director.travelling(own)) 1 else 0
    }

    /** The same rule in the shell: three to five times, and then something else. */
    private fun hatchPlans() {
        eggTurn++
        val before = if (eggTurn == 0) -1 else play.ordinal
        var next = (dice(seed, eggTurn, 5) * 4).toInt()
        if (next == before) next = (next + 1) % 4
        play = EggPlay.entries[next]
        eggStart = if (eggTurn == 0) 0f else eggEnd
        eggEnd = eggStart + EGG[next] * (3 + (dice(seed, eggTurn, 6) * 3).toInt())
    }

    private fun words() = when {
        egg -> if (held) SNUGGLED else HangoutDirector.inside(play)
        asleep -> HangoutDirector.asleep(species)
        held -> ANSWERS[pose.ordinal]
        greeting -> HELLO_WORD
        else -> director.caption(own)
    }

    private fun pose(t: Float) {
        val loud = room == Room.backyard
        when {
            // While its own time stands still, it has all the more to do with ours.
            egg && held -> {
                rig.clear()
                motion.snuggle(rig, merry, t)
            }
            egg -> {
                val each = EGG[play.ordinal]
                val k = (own - eggStart) / each
                rig.clear()
                motion.egg(rig, play, frac(k), k.toInt(), t)
            }
            asleep -> motion.sleep(rig, t)
            held || greeting -> react(t)
            director.travelling(own) -> {
                motion.fresh(rig, mood, t)
                motion.walk(rig, director.stride(own), director.dir, t)
            }
            else -> {
                val u = director.along(own)
                val loop = director.loop(own)
                if (director.activity != HangoutActivity.WANDER) motion.fresh(rig, mood, t)
                when (director.activity) {
                    HangoutActivity.WANDER ->
                        if (director.quirky) {
                            motion.fresh(rig, mood, t)
                            motion.quirk(rig, u, director.way, t)
                        } else motion.pause(rig, mood, u, director.way, t)
                    HangoutActivity.PLAY_GAME -> motion.game(rig, u, loop, t)
                    HangoutActivity.PLAY_TOY -> motion.play(rig, director.toy, u, loop, t)
                    HangoutActivity.DOODLE_READ -> if (director.reads) motion.read(rig, u, loop + director.pick, t) else motion.doodle(rig, u, t)
                    HangoutActivity.SNACK -> motion.snack(rig, u, loop, t, director.snack)
                    HangoutActivity.WINDOW_WATCH -> motion.watch(rig, u, loop, t, loud)
                    HangoutActivity.GROOM_STRETCH -> motion.groom(rig, u, loop, t)
                    HangoutActivity.LOUNGE_VIBE -> motion.lounge(rig, u, loop, t)
                }
            }
        }
        // A mood shows now and then. Nobody can play in a cloud of hearts.
        if (!egg && !held && !greeting) rig.aura *= clear
    }

    /** Whoever is asked for something stays where it is and answers in its own way. */
    private fun react(t: Float) {
        // What somebody asked for before we came in is long over, and hello is only ever said one way.
        val now = if (held || pose == Pose.idle) pose else Pose.wave
        if (now == Pose.bounce) {
            motion.rest(rig, mood, t, true)
            motion.cheer(rig, t, .8f)
            rig.pose = now
        } else motion.pose(rig, now, mood, t)
        motion.hover(rig, t)
    }

    /** In the middle of the rug, whatever its director has in mind. */
    private val still get() = egg || greeting || asleep && hello

    private fun depth() = if (still) 1f else director.depth(own)

    private fun across() = (if (still) 0f else director.x(own)) + slip * (1 - ease(slid))

    private fun place() {
        val depth = depth()
        size = unit * HangoutDirector.size(depth)
        x = width / 2 + across() * unit
        y = mix(back, front, depth)
    }

    /** However high it jumps and however long it makes itself, all of it stays inside. Only a door is a way out. */
    private fun mindTheWalls(rig: Rig) {
        // The door closes behind it little by little, or it would be shoved as it arrives.
        val out = 2 * (abs(x - width / 2) - director.reach * unit).coerceAtLeast(0f)
        silhouette.keep(rig, (2f - out - x) / size, (width - 2f + out - x) / size, 304f - (y - 3.5f) / size, 304f + (height - 2f - y) / size)
    }

    /** Something in the room moved, and not by itself. */
    private fun answer(impulse: RoomImpulse) {
        val age = impulse.lastAge
        if (!minds) muchBefore = 0f
        else if (age < heard) {
            // Again, while it was still looking: it goes on from there instead of turning away first.
            muchBefore = much
            dirBefore = dir
            highBefore = high
        }
        heard = age
        val turned = ease(age / TURNS)
        much = if (age < TURNS) mix(muchBefore, 1f, turned) else hold(age, 0f, TURNS, LOOKS, LOOKS + RETURNS)
        if (much <= 0f || egg) {
            minds = false
            return
        }
        calm.copy(rig)
        val zoom = RoomArt.zoom(width, height)
        val dx = width / 2 + (impulse.lastX - 300f) * zoom - x
        // Head down, its eyes are where its chin has come to.
        val eyes = mix(170f, motion.chin - 56f + rig.lift, rig.over)
        val dy = height / 2 + (impulse.lastY - 225f) * zoom - (y - eyes * size)
        dir = (dx / (90f * size)).coerceIn(-1f, 1f).let { if (abs(it) < .25f) .25f * if (it < 0) -1f else 1f else it }
        high = (dy / (110f * size)).coerceIn(-1f, 1f)
        if (muchBefore > 0f) {
            dir = mix(dirBefore, dir, turned)
            high = mix(highBefore, high, turned)
        }
        target = motion.glance(rig.roll, dir, high)
        facing = when {
            !minds -> rig.yaw
            // Nobody sees where its face would be, so that may as well be the short way back. Unless it is about to look over the other shoulder.
            much >= 1f && since < 0f -> if (glancing) rig.yaw else nearest(rig.yaw, target)
            // Somebody at the window turns on past the middle of its back, and whoever looks round from there doesn't change sides for that.
            else -> nearest(rig.yaw, facing)
        }
        minds = true
        rig.yaw = facing
        motion.notice(rig, dir, high, much, age)
        rig.yaw = nearest(rig.yaw, 0f)
    }

    /** At the window, and by the time its face is back there it has begun to look over its shoulder, on the side its yaw says. */
    private val glancing get() = director.activity == HangoutActivity.WINDOW_WATCH && !director.travelling(own) &&
        director.along(own).let { it > SpeciesMotion.GLANCE - RETURNS / director.cycle && it < SpeciesMotion.GLANCED }

    // -- For fingers --------------------------------------------------------------------------

    /** Half as wide as the kid is right now, in the picture. */
    internal val half get() = (if (rig.form == Form.UPRIGHT) 104f else 140f) * size
    internal val middle get() = x + rig.x * size
    /** From its ears to its feet, wherever those are. */
    internal val top get() = y - ((if (rig.form == Form.UPRIGHT || rig.form == Form.BASK) 258f else 200f) + rig.lift) * size
    internal val bottom get() = y + 20f * size - if (rig.roll == 0f) rig.lift * size else 0f

    companion object {
        /** Long enough to be looked at before it gets on with its day. */
        const val HELLO = 3.4f
        private const val HELLO_WORD = "Saying hello"
        private const val SNUGGLED = "Snuggling close"
        /** In the order of the poses. */
        private val ANSWERS = Pose.entries.map {
            when (it) {
                Pose.wave -> HELLO_WORD
                Pose.bounce -> "Jumping for joy"
                Pose.cuddle -> "Cuddling up"
                Pose.eat -> "Eating up"
                Pose.splash -> "Splashing about"
                Pose.draw -> "Drawing a picture"
                Pose.think -> "Having a think"
                Pose.peek -> "Playing peek-a-boo"
                Pose.sleep -> "Fast asleep"
                else -> "All ears"
            }
        }
        /** How long it takes to turn to something, until when it looks at that, and how long it takes to turn back. */
        private const val TURNS = .2f
        private const val LOOKS = 1.5f
        private const val RETURNS = .7f
        /** How fast somebody comes in who is wanted there, in the portrait's units. */
        private const val HURRY = 210f
        private val ON_THE_WAY = floatArrayOf(.34f, .499f, .5f, .66f)
        private val EGG = floatArrayOf(2.8f, 2.3f, 3.6f, 2.4f)
    }
}
