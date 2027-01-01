package dev.dyna.kinling.art

import dev.dyna.kinling.net.*
import kotlin.math.*

/** What there is to do in a room when nobody asks for anything. Names may be persisted. */
enum class HangoutActivity {
    WANDER,
    PLAY_GAME,
    PLAY_TOY,
    DOODLE_READ,
    SNACK,
    WINDOW_WATCH,
    GROOM_STRETCH,
    LOUNGE_VIBE,
}

/**
 * Decides what a kid is up to. An activity is a walk to a good place for it and then three to six rounds of the thing
 * itself, and the next one is always a different one. The same kid in the same room has the same afternoon every time:
 * all of it follows from the seed and the time, and looking at it costs nothing but arithmetic.
 *
 * Across, 0 is the middle of the room and [reach] is as far as it goes to either side, in the portrait's own units.
 * Depth runs from 0 at the wall to 1 at the front of the rug.
 */
internal class HangoutDirector(val species: Species, val stage: Stage, private val seed: Int) {
    val motion = SpeciesMotion(species, stage)
    var room = Room.nursery
        private set
    var mood = Mood.happy
        private set
    var light = Daylight.Afternoon
        private set
    /** What the family put in the corner. */
    var corner = RoomToy.CLASSIC
        private set
    var reach = 290f
        private set

    /** Counts activities, and [step] counts the legs of a stroll. */
    var turn = 0
        private set
    var step = 0
        private set
    var activity = HangoutActivity.WANDER
        private set
    /** Rounds of the same thing, or legs of a stroll, and how long each takes. */
    var loops = 3
        private set
    var cycle = 1f
        private set
    /** Which book, which snack, which toy. */
    var pick = 0
        private set
    var toy = Prop.BALL
        private set
    var snack = Prop.APPLE
        private set
    /** Otherwise it draws. */
    var reads = true
        private set
    /** At the end of this leg comes the thing nobody else does. Otherwise it's only a look around. */
    var quirky = false
        private set
    /** Where it is heading: 1 is right. */
    var dir = 1f
        private set
    /** Which way the thing at the end of it goes. */
    var way = 1f
        private set
    /** In how many steps, hops or wing beats. None at all if it's already there. */
    var strides = 0
        private set
    var start = 0f
        private set
    var arrive = 0f
        private set
    var end = 0f
        private set
    private var fromX = 0f
    private var fromDepth = 1f
    private var toX = 0f
    private var toDepth = 1f
    private var origin = 0f
    private var originX = 0f
    private val weights = FloatArray(HangoutActivity.entries.size)
    private var last = -1
    private var earlier = -1

    /** Somebody with a mind of its own, in [room]. What it's doing now it finishes first. */
    fun mind(room: Room, mood: Mood, light: Daylight, corner: RoomToy = RoomToy.CLASSIC) {
        this.room = room
        this.mood = mood
        this.light = light
        this.corner = corner
    }

    /** How much floor there is. Whoever stands where there isn't any now comes back at the next step. */
    fun within(reach: Float) {
        this.reach = reach
        toX = toX.coerceIn(-reach, reach)
        fromX = fromX.coerceIn(-reach, reach)
    }

    /** Starts over at [t], from [x]. Outside of [reach] it comes in through the door. */
    fun begin(t: Float, x: Float = 0f, depth: Float = 1f) {
        origin = t
        originX = x
        turn = 0
        step = 0
        last = -1
        earlier = -1
        toX = x
        toDepth = depth
        quirky = false
        choose(t)
    }

    /** Up to [t]. Back in time works too, by starting over. */
    fun advance(t: Float) {
        if (t < start) begin(min(t, origin), originX)
        while (t >= end) next()
    }

    /** Hours of counting would leave too few digits for a smooth wing beat. */
    fun rewind(by: Float) {
        start -= by
        arrive -= by
        end -= by
        origin = start
        originX = fromX
    }

    val resting get() = strides == 0

    /** Somebody who is already there has no way to go, even when asked about a moment before it began. */
    fun travelling(t: Float) = strides > 0 && t < arrive

    /** Strides so far. */
    fun stride(t: Float) = ((t - start) / motion.beat).coerceIn(0f, strides.toFloat())

    /** Which round, and how far into it. */
    fun loop(t: Float) = if (activity == HangoutActivity.WANDER) step else ((t - arrive) / cycle).toInt().coerceIn(0, loops - 1)

    fun along(t: Float) = if (activity == HangoutActivity.WANDER) ((t - arrive) / (end - arrive)).coerceIn(0f, 1f) else frac(((t - arrive) / cycle).coerceIn(0f, loops - .001f))

    private val leap get() = if (quirky) motion.quirkReach * size(toDepth) * way else 0f

    fun x(t: Float): Float {
        if (!travelling(t)) return toX + if (quirky) leap * motion.quirkCarry(along(t)) else 0f
        val s = stride(t)
        return mix(fromX, toX, (floor(s) + motion.carry(frac(s))) / strides)
    }

    fun depth(t: Float) = if (travelling(t)) mix(fromDepth, toDepth, ease(stride(t) / strides)) else toDepth

    // -- What next ----------------------------------------------------------------------------

    private fun next() {
        val t = end
        toX += leap
        if (activity == HangoutActivity.WANDER && step < loops - 1) {
            step++
            stroll(t)
            return
        }
        turn++
        step = 0
        choose(t)
    }

    private fun roll(salt: Int) = dice(seed + room.ordinal * 7919 + light.ordinal * 104729 + mood.ordinal * 1299709, turn * 8 + step, salt)

    private fun choose(t: Float) {
        weigh()
        var total = 0f
        for (w in weights) total += w
        var at = roll(1) * total
        var chosen = -1
        for (i in weights.indices) {
            if (weights[i] <= 0f) continue
            chosen = i
            at -= weights[i]
            if (at < 0f) break
        }
        earlier = last
        last = chosen
        activity = HangoutActivity.entries[chosen]
        pick = (roll(2) * 12).toInt()
        toy = motion.toy(room, pick)
        snack = motion.treat(pick)
        reads = if (corner == RoomToy.ART_EASEL) pick % 4 == 0
            else light == Daylight.Night || light == Daylight.Evening && pick % 4 != 0 || pick % 2 == 0
        if (activity == HangoutActivity.WANDER) {
            loops = 3 + (roll(3) * 2).toInt()
            stroll(t)
            return
        }
        quirky = false
        cycle = when (activity) {
            HangoutActivity.PLAY_GAME -> 3.2f
            HangoutActivity.PLAY_TOY -> when (toy) {
                Prop.BLOCKS -> 4.2f
                Prop.YARN -> 2.7f
                Prop.LEAF -> 3.9f
                Prop.FLUTTER -> 3.5f
                else -> 3f
            }
            HangoutActivity.DOODLE_READ -> 4.1f
            HangoutActivity.SNACK -> if (snack == Prop.BUG) 3.2f else 4.3f
            HangoutActivity.WINDOW_WATCH -> 3.7f
            HangoutActivity.GROOM_STRETCH -> 4.2f
            else -> 3.6f
        }
        loops = ((10.4f + 7f * roll(3)) / cycle).roundToInt().coerceIn(3, 6)
        // The best place for it, give or take a paw.
        val side = if (roll(4) < .5f) -1f else 1f
        val loose = (roll(5) - .5f) * .16f
        val x: Float
        val depth: Float
        when (activity) {
            HangoutActivity.WINDOW_WATCH -> {
                x = if (room == Room.backyard) .34f * side else 0f
                depth = if (room == Room.backyard) .3f else 0f
            }
            HangoutActivity.SNACK -> {
                x = if (room == Room.kitchen) .5f else .36f * side
                depth = .6f
            }
            HangoutActivity.PLAY_TOY -> {
                x = if (room == Room.bath) -.3f else .3f * side
                depth = .9f
            }
            HangoutActivity.DOODLE_READ -> {
                x = -.46f
                depth = .62f
            }
            HangoutActivity.PLAY_GAME -> {
                x = .46f
                depth = .66f
            }
            HangoutActivity.LOUNGE_VIBE -> {
                x = .1f * side
                depth = .96f
            }
            else -> {
                x = .22f * side
                depth = .8f
            }
        }
        head(t, (beside(x) + loose) * reach, depth, if (corner == RoomToy.CLASSIC) reach else CLEAR * reach)
        end = arrive + loops * cycle
    }

    /** Something in the corner would hide whoever sits down behind it. Its friends sit next to it, the others across the room. */
    private fun beside(x: Float) = if (corner == RoomToy.CLASSIC || x <= .1f) x else if (activity == corner.loves) .1f else -x

    /** One leg of a stroll, usually to the side with more room, and something at the end of it. */
    private fun stroll(t: Float) {
        val here = toX / reach
        val right = if (abs(here) > .3f) here < 0 else roll(4) < .5f
        val x = (if (right) 1f else -1f) * (.16f + .76f * roll(5))
        quirky = false
        head(t, x * reach, roll(6))
        quirky = step == loops - 1 || roll(7) < .5f
        way = dir
        // Nobody turns a somersault with its nose against the wall.
        val roomy = reach - min(45f, .25f * reach)
        if (quirky && abs(toX + leap) > roomy) {
            // No room that way, so the other way round.
            way = -way
            if (abs(toX + leap) > roomy) quirky = false
        }
        cycle = if (quirky) motion.quirk else 1.3f + .8f * roll(8)
        end = arrive + cycle
    }

    /** Whole strides only, or its feet would have to slide for the rest. */
    private fun head(t: Float, x: Float, depth: Float, most: Float = reach) {
        fromX = toX
        fromDepth = toDepth
        toDepth = near(x, depth)
        start = t
        val one = motion.stride * (size(fromDepth) + size(toDepth)) / 2
        val entering = abs(fromX) > reach
        strides = (abs(x - fromX) / one).roundToInt()
        if (abs(x - fromX) > 1f) dir = if (x > fromX) 1f else -1f
        if (entering) {
            // Coming in takes at least one. Where the floor is narrower than a hop is long, the last one is cut to fit.
            strides = max(1, strides)
            toX = (fromX + dir * strides * one).coerceIn(-reach, most)
        } else {
            while (strides > 0 && abs(fromX + dir * strides * one) > reach) strides--
            // Whole steps again: one less on the way to the corner, and one more on the way out of it.
            if (dir > 0) while (strides > 0 && fromX + strides * one > most) strides--
            if (fromX > most && strides == 0) {
                strides = 1
                dir = -1f
            }
            val leaving = dir < 0 && fromX > most
            if (leaving) while (fromX - strides * one > most && fromX - (strides + 1) * one >= -reach) strides++
            if (strides == 1 && !leaving && abs(toDepth - fromDepth) < .3f) strides = 0
            // Where a single hop is longer than the way to the wall, the one out of the corner is cut to fit as well.
            toX = (fromX + dir * strides * one).coerceIn(-reach, reach)
        }
        if (strides == 0) toDepth = fromDepth
        arrive = t + strides * motion.beat
    }

    /** The corners in front belong to the buttons, so whoever goes there stays near the wall. */
    private fun near(x: Float, depth: Float) = min(depth, 1 - .8f * ease((abs(x) / reach - .36f) / .44f))

    /** What it feels like doing, with nothing for what it has only just done. */
    private fun weigh() {
        for (i in weights.indices) weights[i] = if (i == last) 0f else weight(HangoutActivity.entries[i]) * if (i == earlier) .3f else 1f
    }

    fun weight(what: HangoutActivity): Float {
        // Whatever the corner is for comes first, even in a room that was never meant for it.
        val place = PLACES[room.ordinal * 8 + what.ordinal].let { if (what == corner.loves) max(1f, it) * KEEN else it }
        val nature = when (what) {
            HangoutActivity.WANDER -> when (species) {
                Species.puppy, Species.fox -> 1.5f
                Species.bunny, Species.bat, Species.froglet -> 1.35f
                Species.bear, Species.snake -> .8f
                else -> 1f
            }
            HangoutActivity.PLAY_GAME -> if (species == Species.red_panda || species == Species.panda) 1.3f else 1f
            HangoutActivity.PLAY_TOY -> when (species) {
                Species.otter -> 1.9f
                Species.kitten, Species.puppy -> 1.6f
                else -> 1f
            }
            HangoutActivity.DOODLE_READ -> if (species == Species.penguin || species == Species.fox) 1.25f else 1f
            HangoutActivity.SNACK -> if (species == Species.panda || species == Species.bear) 1.6f else 1f
            HangoutActivity.WINDOW_WATCH -> if (species == Species.kitten || species == Species.bat) 1.4f else 1f
            HangoutActivity.GROOM_STRETCH -> when (species) {
                Species.chinchilla -> 1.9f
                Species.kitten, Species.red_panda, Species.penguin -> 1.4f
                else -> 1f
            }
            HangoutActivity.LOUNGE_VIBE -> if (species == Species.snake || species == Species.bear || species == Species.panda || species == Species.otter) 1.5f else 1f
        }
        val feeling = when (what) {
            HangoutActivity.WANDER -> if (mood == Mood.excited || mood == Mood.proud) 1.6f else if (mood == Mood.sleepy) .4f else 1f
            HangoutActivity.PLAY_GAME -> if (mood == Mood.excited) 1.3f else if (mood == Mood.sleepy) .6f else 1f
            HangoutActivity.PLAY_TOY -> if (mood == Mood.excited || mood == Mood.happy) 1.4f else if (mood == Mood.sleepy) .4f else 1f
            HangoutActivity.DOODLE_READ -> if (mood == Mood.curious || mood == Mood.shy || mood == Mood.cozy) 1.5f else 1f
            HangoutActivity.SNACK -> if (mood == Mood.hungry) 3f else 1f
            HangoutActivity.WINDOW_WATCH -> if (mood == Mood.curious) 2f else 1f
            HangoutActivity.GROOM_STRETCH -> if (mood == Mood.messy) 2.6f else if (mood == Mood.proud) 1.4f else 1f
            HangoutActivity.LOUNGE_VIBE -> if (mood == Mood.sleepy) 2.8f else if (mood == Mood.cozy || mood == Mood.clingy) 1.6f else 1f
        }
        val hour = when (light) {
            Daylight.Morning -> if (what == HangoutActivity.GROOM_STRETCH || what == HangoutActivity.SNACK) 1.4f else 1f
            Daylight.Afternoon -> if (what == HangoutActivity.PLAY_TOY || what == HangoutActivity.PLAY_GAME) 1.25f else 1f
            Daylight.Evening -> if (what == HangoutActivity.DOODLE_READ) 1.5f else if (what == HangoutActivity.LOUNGE_VIBE) 1.3f else 1f
            Daylight.Night -> if (what == HangoutActivity.LOUNGE_VIBE) 1.6f else if (what == HangoutActivity.WINDOW_WATCH) 1.5f else if (what == HangoutActivity.WANDER) .7f else 1f
        }
        return place * nature * feeling * hour
    }

    // -- In so many words ---------------------------------------------------------------------

    /** What it's doing, for the corner of the room and for whoever can't see it. Never longer than that corner. */
    fun caption(t: Float) = if (travelling(t)) stroll else word(activity, toy, snack, reads, room, light)

    /** Everything there is to say about this one. */
    val vocabulary get() = Room.entries.flatMap { room -> (0 until 12).flatMap { pick -> HangoutActivity.entries.flatMap { what ->
        listOf(word(what, motion.toy(room, pick), motion.treat(pick), true, room, Daylight.Morning),
            word(what, motion.toy(room, pick), motion.treat(pick), false, room, Daylight.Night))
    } } }.distinct()

    private fun word(what: HangoutActivity, toy: Prop, snack: Prop, reads: Boolean, room: Room, light: Daylight): String {
        return when (what) {
            HangoutActivity.WANDER -> stroll
            HangoutActivity.PLAY_GAME -> when (species) {
                Species.bat -> "Gaming upside down"
                Species.snake -> "Gaming tail first"
                else -> "Playing handheld"
            }
            HangoutActivity.PLAY_TOY -> when (toy) {
                Prop.PEBBLE -> "Juggling a pebble"
                Prop.BLOCKS -> "Stacking blocks"
                Prop.YARN -> "Batting some yarn"
                Prop.DUCKY -> "Squeaking a ducky"
                Prop.FLUTTER -> "Butterfly chasing"
                Prop.LEAF -> "Floating a leaf"
                else -> if (species == Species.puppy || species == Species.snake) "Balancing a ball" else "Bouncing a ball"
            }
            HangoutActivity.DOODLE_READ -> if (reads) "Reading a story" else "Drawing a picture"
            HangoutActivity.SNACK -> when (snack) {
                Prop.BAMBOO -> "Crunching bamboo"
                Prop.APPLE -> "Munching an apple"
                Prop.CARROT -> "Nibbling a carrot"
                Prop.FISH -> "Enjoying a fish"
                Prop.BISCUIT -> "Crunching a treat"
                Prop.BUG -> "Catching a snack"
                Prop.SUNBERRY -> "Tasting sunberries"
                Prop.HONEY -> "Licking up honey"
                else -> "Nibbling a berry"
            }
            HangoutActivity.WINDOW_WATCH -> when {
                light == Daylight.Night -> "Counting stars"
                room == Room.backyard -> "Cloud watching"
                else -> "Window watching"
            }
            HangoutActivity.GROOM_STRETCH -> when (species) {
                Species.panda -> "Scratching an itch"
                Species.red_panda -> "Tail combing"
                Species.fox -> "Big coat shake"
                Species.bunny -> "Ear combing"
                Species.bear -> "Back scratching"
                Species.kitten -> "Face washing"
                Species.puppy -> "Ear scratching"
                Species.penguin -> "Feather preening"
                Species.otter -> "Cheek scrubbing"
                Species.froglet -> "Long leg stretches"
                Species.bat -> "Wing grooming"
                Species.chinchilla -> "Dust-bath rolling"
                Species.snake -> "Long, slow stretch"
            }
            else -> when (species) {
                Species.panda -> "Tummy-up lounging"
                Species.red_panda -> "Fluffy tail hugs"
                Species.fox -> "Curled up cozy"
                Species.bunny -> "Humming a tune"
                Species.bear -> "Patting a full tum"
                Species.kitten -> "Kneading biscuits"
                Species.puppy -> "Flopped on the rug"
                Species.penguin -> "Clapping along"
                Species.otter -> "Floating along"
                Species.froglet -> "Singing one note"
                Species.bat -> "Hanging upside down"
                Species.chinchilla -> "Being a fluff ball"
                Species.snake -> "Swaying to a song"
            }
        }
    }

    private val stroll = when (species) {
        Species.panda -> "Waddling around"
        Species.red_panda -> "Tiptoeing about"
        Species.fox -> "Prancing around"
        Species.bunny -> "Hopping around"
        Species.bear -> "Lumbering about"
        Species.kitten -> "On the prowl"
        Species.puppy -> "Doing zoomies"
        Species.penguin -> "Waddle and slide"
        Species.otter -> "Scampering about"
        Species.froglet -> "Leaping about"
        Species.bat -> "Fluttering around"
        Species.chinchilla -> "Popcorn hopping"
        Species.snake -> "Slithering about"
    }

    companion object {
        /** How large somebody at a depth is, next to somebody right in front. */
        fun size(depth: Float) = .82f + .18f * depth

        /** How much more often a kid does what there is something in the corner for. */
        const val KEEN = 3f
        /** How far to the right the floor is clear when there's something in the corner. */
        const val CLEAR = .22f

        // How each room is used, in the order of the activities.
        private val PLACES = floatArrayOf(
            1.1f, 1.1f, 1.5f, 1.2f, .5f, .9f, .7f, 1f,
            1f, .7f, .8f, .7f, 2.4f, .9f, .6f, .8f,
            1f, .4f, 2f, .3f, .4f, .6f, 2.3f, 1f,
            1.7f, .4f, 1.7f, .7f, .9f, 1.4f, .7f, 1.1f,
        )

        fun asleep(species: Species) = when (species) {
            Species.panda -> "Tummy-up napping"
            Species.red_panda, Species.fox -> "Tucked under a tail"
            Species.bunny -> "Ears down, dozing"
            Species.bear -> "Snoring softly"
            Species.kitten -> "Curled up, purring"
            Species.puppy -> "Dreaming of walks"
            Species.penguin -> "Dozing upright"
            Species.otter -> "Floating asleep"
            Species.froglet -> "Flat on a lily pad"
            Species.bat -> "Hanging upside down"
            Species.chinchilla -> "One sleepy cloud"
            Species.snake -> "Coiled up tight"
        }

        fun inside(play: EggPlay) = when (play) {
            EggPlay.ROCK -> "Rocking gently"
            EggPlay.GLOW -> "Heart aglow"
            EggPlay.PEEK -> "Peeking out"
            EggPlay.CHIME -> "Chiming along"
        }
    }
}
