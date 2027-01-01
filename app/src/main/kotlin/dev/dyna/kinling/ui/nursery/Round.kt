package dev.dyna.kinling.ui.nursery

import androidx.compose.runtime.*
import dev.dyna.kinling.art.Motion
import dev.dyna.kinling.audio.*
import dev.dyna.kinling.net.*
import kotlin.math.*
import kotlin.random.Random

/**
 * Where everything stands in Block Tower. Blocks swing, land, lean and tumble in a lane of their own, which
 * begins where the kid ends and ends where the growth chart begins, so nothing ever covers a face or a tick.
 */
internal object Yard {
    /** The kid's square. */
    const val KID_X = -8f
    const val KID_Y = 213f
    const val KID = 92f
    const val LEFT = 86f
    const val CENTER = 194f
    const val RIGHT = 302f
    /** The chart, and how far its little flag points back toward the lane. */
    const val CHART = 314f
    const val CHART_WIDTH = 20f
    const val FLAG = 10f
    /** Half the cushion. */
    const val CUSHION = 56f
    /** An 88 × 26 block, drawn this large. Its halves include the outline. */
    const val WOOD = .84f
    const val HALF = 38.2f
    const val TALL = 12.1f
    const val STEP = 26f * WOOD
    const val SWING = 62f
    /** As far from the middle as a leaning block's center ever gets. */
    const val LEAN = 63f
    /** The middle of the cloud and the lowest point of its outline. */
    const val CLOUD = 22f
    const val CLOUD_END = 35.6f
}

/**
 * One round of a mini-game on a 340 × 320 board. Drawing only reads it, and time only moves in [tick].
 * Taps, rounds and whole seconds change the HUD, and nothing here allocates while a frame is playing.
 */
internal class Round(val game: Game, motion: Motion = Motion.LIVELY, seed: Int = 7) {
    val juice = Juice(motion, seed)
    val still = motion == Motion.STILL
    private val random = Random(seed)
    var playing by mutableStateOf(false)
        private set
    var finished by mutableStateOf(false)
        private set
    var score by mutableIntStateOf(0)
        private set
    /** Which peek we're on. */
    var count by mutableIntStateOf(1)
        private set
    /** Kids found, blocks standing or stars caught, whatever they were worth. */
    var caught by mutableIntStateOf(0)
        private set
    var streak by mutableIntStateOf(0)
        private set
    var seconds by mutableIntStateOf(15)
        private set
    var cue by mutableStateOf("Ready?")
        private set
    /** Moves with every frame, played or celebrated. Reading it is what redraws the board. */
    var frame by mutableFloatStateOf(0f)
        private set
    var time = 0f
        private set
    private var best = 0
    private var start = 0f
    val age get() = time - start
    val elapsed get() = time.roundToInt()

    fun begin() {
        playing = true
        cue =
            when (game) {
                Game.peek_a_boo -> "Shhh…"
                Game.block_tower -> "Aim for the cushion"
                else -> "Gather the lights"
            }
    }

    private fun end(): Cue {
        playing = false
        finished = true
        if (game != Game.block_tower) cue = if (score > 0) "We did it!" else "Big hugs!"
        if (score == 0) return Cue.Chime
        juice.confetti()
        return Cue.Fanfare
    }

    /** Advances one frame, and returns the sound it makes, if any. After the last tap it only settles the confetti. */
    fun tick(delta: Float): Cue? {
        frame += delta
        juice.step(delta)
        if (playing) time += delta
        return when (game) {
            Game.peek_a_boo -> peek(delta)
            Game.block_tower -> tower(delta)
            else -> sky(delta)
        }
    }

    fun tap(x: Float, y: Float): Cue? {
        if (!playing) return null
        return when (game) {
            Game.peek_a_boo -> spy(x)
            Game.block_tower -> drop()
            else -> reach(x, y)
        }
    }

    /** One key or one screen reader action, aimed where a finger would go. */
    fun act(): Cue? =
        when (game) {
            Game.peek_a_boo -> tap(hideX(spot), 180f)
            Game.star_catch -> tap(wandX, wandY)
            else -> tap(170f, 160f)
        }

    // -- Peek-a-Boo ---------------------------------------------------------------------------

    /** How far the left edge, the middle and the right edge of the curtains are drawn. */
    val gaps = Array(3) { Bounce(150f, 15f) }
    private val spots = IntArray(6)
    private val decoys = IntArray(6)
    private var foundAt = -1f
    private var teased = false

    init {
        var before = 1
        for (i in 0..5) {
            var at = random.nextInt(3)
            if (at == before) at = (at + 1 + random.nextInt(2)) % 3
            spots[i] = at
            decoys[i] = (at + 1 + random.nextInt(2)) % 3
            before = at
        }
        if (game == Game.peek_a_boo) {
            gaps[1].target = 1f
            gaps[1].settle()
        }
    }

    val spot get() = if (playing) spots[count - 1] else 1
    val found get() = foundAt >= 0f
    val peekDelay get() = .72f + (count * 7 % 5) * .17f
    val window get() = 1.7f - count * .06f
    val open get() = playing && !found && age >= peekDelay && age < peekDelay + window

    fun hideX(spot: Int) = 74f + 96f * spot

    private fun peek(delta: Float): Cue? {
        var sound: Cue? = null
        if (playing) {
            when {
                found -> if (time - foundAt >= .74f) sound = next()
                age >= peekDelay + window -> {
                    streak = 0
                    sound = next()
                }
                open -> if (cue == "Shhh…" || cue == "Wait for the ears…") cue = "Peek now!"
                // The curtain twitches somewhere else first. Only the breeze, or a very small giggle.
                count > 1 && !teased && age >= peekDelay * .42f -> {
                    teased = true
                    if (!still) {
                        gaps[decoys[count - 1]].speed += 4.6f
                        sound = Cue.Rustle
                    }
                }
            }
        }
        for (i in 0..2) {
            gaps[i].target = if (i == spot && (!playing || found || open)) 1f else 0f
            if (still) gaps[i].settle() else gaps[i].step(delta)
        }
        return sound
    }

    private fun next(): Cue? {
        if (count == 6) return end()
        count++
        start = time
        foundAt = -1f
        teased = false
        cue = "Shhh…"
        return null
    }

    private fun spy(x: Float): Cue? {
        if (found) return null
        if (!open) {
            cue = "Wait for the ears…"
            if (teased && abs(x - hideX(decoys[count - 1])) < 60f) juice.say("Just the breeze!", x, 150f, true)
            return null
        }
        val home = hideX(spot)
        if (abs(x - home) > 76f) {
            cue = "Almost! Look again…"
            streak = 0
            juice.say("Not there!", x, 150f, true)
            return Cue.Rustle
        }
        foundAt = time
        caught++
        val quick = age - peekDelay < .85f
        streak = if (quick) streak + 1 else 0
        best = max(best, streak)
        val worth = streak.coerceIn(1, 3)
        score += worth
        cue = "Found me!"
        juice.say(if (streak >= 2) TIMES[worth] else if (quick) "Snuggly Peek!" else "Found me!", home, 104f, true)
        juice.say(PLUS[worth], home + 46f, 150f)
        juice.burst(Bit.Sparkle, home, 182f, 14, 150f, gap = 70f)
        juice.burst(Bit.Heart, home, 182f, 6, 110f, .8f, 62f)
        juice.knock(26f)
        return if (streak >= 2) rung(streak) else Cue.Giggle
    }

    // -- Block Tower --------------------------------------------------------------------------

    val blocks = FloatArray(9)
    val tumbleX = FloatArray(10)
    val tumbleY = FloatArray(10)
    val tumbleAngle = FloatArray(10)
    private val tumbleVx = FloatArray(10)
    private val tumbleVy = FloatArray(10)
    private val tumbleSpin = FloatArray(10)
    var toppled = false
        private set
    private var phase = 0f
    private var pace = 2f
    private var dropAt = -1f
    private var dropX = 0f
    private var landedAt = -1f
    private var neat = 0
    private val lean = Bounce(70f, 5.2f)
    /** One when a block has just landed, then a wobble back to square. */
    val squash = Bounce(420f, 17f)

    val falling get() = dropAt >= 0f
    val fall get() = if (dropAt < 0f) 0f else ((time - dropAt) / .34f).coerceIn(0f, 1f)
    val swing get() = sin(phase)
    val blockX get() = if (falling) dropX else Yard.CENTER + Yard.SWING * swing
    /** The next block grows out from under the cloud, on ropes that are getting longer. */
    val arrival get() = if (landedAt < 0f || still) 1f else ((time - landedAt) / .26f).coerceIn(0f, 1f)
    val grown get() = arrival * (2 - arrival)
    private val hangY get() = Yard.CLOUD_END + 5f + 7f * grown + Yard.TALL * grown
    /** The middle of the block that's hanging or falling. */
    val airY get() = hangY + (blockY(caught) - hangY) * fall * fall
    val tilt get() = swing * -7f * (1 - fall)
    val cloudX get() = Yard.CENTER + (blockX - Yard.CENTER) * .82f
    val height get() = caught

    fun blockY(i: Int) = 269f - i * Yard.STEP

    /** Higher blocks swing further, like a real wobbly tower. */
    fun bend(i: Int): Float {
        val up = (i + 1) / 9f
        return (lean.value + sin(time * 2.1f) * (1 + caught * .5f)) * up * (.5f + .5f * up)
    }

    fun blockAt(i: Int) = (blocks[i] + bend(i)).coerceIn(Yard.CENTER - Yard.LEAN, Yard.CENTER + Yard.LEAN)

    val landing get() = if (caught == 0) Yard.CENTER else blockAt(caught - 1)

    private fun drop(): Cue? {
        if (falling || toppled) return null
        dropX = blockX
        dropAt = time
        return null
    }

    private fun tower(delta: Float): Cue? {
        lean.step(delta)
        squash.step(delta)
        if (still) squash.settle()
        if (toppled && !finished || toppled && juice.busy) scatter(delta)
        if (!playing) return null
        // A pendulum keeps its place as it speeds up. Multiplying time by a new pace would make it jump.
        pace += (2f + caught * .17f - pace) * (1 - exp(-3 * delta))
        if (!falling) phase += pace * delta
        if (toppled) return if (age >= 1.35f) end() else null
        if (fall < 1f) return null
        dropAt = -1f
        landedAt = time
        val target = landing
        val off = dropX - target
        val level = caught
        if (abs(off) > if (level == 0) 50f else 45f) return topple(off)
        val perfect = abs(off) <= 6f
        blocks[level] = (if (perfect) target else dropX) - if (level == 0 && perfect) 0f else bend(level)
        caught++
        neat = if (perfect) neat + 1 else 0
        streak = neat
        best = max(best, neat)
        val worth = if (perfect) min(neat, 2) + 1 else 1
        score += worth
        val top = blockY(level)
        juice.puff(blockAt(level), top + 11f, 36f)
        juice.knock(if (perfect) 34f else 52f)
        if (!still) squash.speed = 11f
        lean.target = pull()
        if (!perfect && !still) lean.speed += off * .9f
        juice.say(PLUS[worth], min(blockAt(level) + 50f, 286f), top)
        if (perfect) {
            juice.say(if (neat >= 2) NEAT[min(neat, 9)] else "Perfect Drop!", blockAt(level), top - 34f, true)
            juice.flash()
            juice.ring(blockAt(level), top)
            juice.burst(Bit.Sparkle, blockAt(level), top, 14, 150f)
        }
        if (caught == 9) {
            score += 5
            cue = "All the way up!"
            juice.say("Sky high! +5", Yard.CENTER, 90f, true)
            return end()
        }
        cue = if (perfect) "Snug as a bug!" else "One more?"
        return if (!perfect) Cue.Clack else if (neat >= 2) rung(neat) else Cue.Perfect
    }

    /** A crooked stack leans toward its heavy side. */
    private fun pull(): Float {
        var sum = 0f
        for (i in 0 until caught) sum += blocks[i]
        return ((sum / caught - blocks[0]) * .5f).coerceIn(-10f, 10f)
    }

    private fun topple(off: Float): Cue {
        toppled = true
        start = time
        cue = "Tiiiimber!"
        streak = 0
        val way = if (off < 0) -1 else 1
        for (i in 0..caught) {
            val missed = i == caught
            tumbleX[i] = if (missed) dropX else blockAt(i)
            tumbleY[i] = blockY(i)
            tumbleAngle[i] = 0f
            // The top flies, the bottom mostly shrugs.
            tumbleVx[i] = way * (if (missed) 70f else -14f - i * 13f) + (random.nextFloat() - .5f) * 46
            tumbleVy[i] = -30f - i * 15f - random.nextFloat() * 40
            tumbleSpin[i] = way * (if (missed) 260f else -40f - i * 26f) + (random.nextFloat() - .5f) * 90
        }
        juice.knock(80f)
        juice.puff(dropX, blockY(caught) + 11f, 26f)
        juice.say("Tiiiimber!", Yard.CENTER, 118f, true)
        return Cue.Tumble
    }

    private fun scatter(delta: Float) {
        var left = min(delta, 2f)
        while (left > 0f) {
            val dt = min(left, 1 / 90f)
            left -= dt
            for (i in 0..caught) {
                // A few come to rest on top of the others, so the floor ends up as a pile.
                val floor = 283f - if (i % 3 == 2) Yard.STEP else 0f
                tumbleVy[i] += 690f * dt
                tumbleX[i] += tumbleVx[i] * dt
                tumbleY[i] += tumbleVy[i] * dt
                tumbleAngle[i] += tumbleSpin[i] * dt
                // Wide enough for a block standing on any corner.
                val west = Yard.LEFT + 41f
                val east = Yard.RIGHT - 41f
                if (tumbleX[i] < west || tumbleX[i] > east) {
                    tumbleX[i] = tumbleX[i].coerceIn(west, east)
                    tumbleVx[i] *= -.55f
                }
                val tilt = tumbleAngle[i] * (PI / 180).toFloat()
                val reach = 11f + 26f * abs(sin(tilt))
                if (tumbleY[i] > floor - reach + 11f) {
                    tumbleY[i] = floor - reach + 11f
                    if (tumbleVy[i] > 90f && !still) juice.emit(Bit.Dust, tumbleX[i], floor + 10f, 0f, -10f, .4f, 1f, 0)
                    tumbleVy[i] *= -.36f
                    tumbleVx[i] *= .8f
                    // Falls flat, on whichever face is nearest.
                    val flat = round(tumbleAngle[i] / 180) * 180
                    tumbleSpin[i] = tumbleSpin[i] * .55f + (flat - tumbleAngle[i]) * 1.6f
                }
            }
        }
    }

    // -- Star Catch ---------------------------------------------------------------------------

    private val goneAt = FloatArray(6) { -9f }
    private val turns = IntArray(6)
    private val cometAt = floatArrayOf(3f + random.nextFloat() * 1.6f, 9f + random.nextFloat() * 2f)
    private val cometGone = BooleanArray(2)
    private val westward = random.nextBoolean()
    private var trail = 0f
    private var lastCatch = -9f
    /** A star has only just come down, and there's a paw up in the air for it. */
    val reaching get() = !still && time - lastCatch < .6f
    /** Where the kid is looking, from -1 to 1 each way. */
    val gazeX = Bounce(90f, 13f)
    val gazeY = Bounce(90f, 13f)
    val glow = Bounce(60f, 11f)
    /** A keyboard's fingertip. It stays hidden until an arrow key moves it. */
    var wandX = 170f
        private set
    var wandY = 110f
        private set
    var wand = false
        private set

    fun steer(dx: Float, dy: Float) {
        wand = true
        wandX = (wandX + dx * 30f).coerceIn(16f, 324f)
        wandY = (wandY + dy * 30f).coerceIn(16f, 230f)
    }

    fun starX(i: Int) = 58f + (i % 3) * 111f + 23f * sin(time * .95f + i * 3.3f + turns[i] * 2.1f)

    fun starY(i: Int) = 58f + (i / 3) * 94f + 20f * cos(time * 1.15f + i * 1.8f + turns[i] * 1.3f)

    /** From nothing to full size, with a little overshoot. */
    fun starSize(i: Int): Float {
        val t = ((time - goneAt[i] - .55f) / .32f).coerceIn(0f, 1f)
        if (still) return if (t > 0f) 1f else 0f
        val u = t - 1
        return 1 + 2.7f * u * u * u + 1.7f * u * u
    }

    /** The comet crossing right now, or -1. */
    val comet: Int
        get() {
            for (i in 0..1) if (!cometGone[i] && time >= cometAt[i] && time < cometAt[i] + CROSSING) return i
            return -1
        }

    private fun along(i: Int) = (time - cometAt[i]) / CROSSING

    fun cometX(i: Int): Float {
        val x = -34f + 408f * along(i)
        return if (westward == (i == 0)) 340f - x else x
    }

    fun cometY(i: Int): Float {
        val u = along(i)
        return 34f + 150f * u * u + 24f * sin(u * 3.1f)
    }

    /** Which way it flies: 1 to the right, -1 to the left. */
    fun cometWay(i: Int) = if (westward == (i == 0)) -1f else 1f

    private fun reach(x: Float, y: Float): Cue? {
        val c = comet
        if (c >= 0 && near(x - cometX(c), y - cometY(c), 46f)) {
            cometGone[c] = true
            return gather(cometX(c), cometY(c), 3)
        }
        var hit = -1
        var closest = 38f * 38f
        for (i in 0..5) {
            if (starSize(i) < .5f) continue
            val dx = x - starX(i)
            val dy = y - starY(i)
            val far = dx * dx + dy * dy
            if (far <= closest) {
                closest = far
                hit = i
            }
        }
        if (hit < 0) return null
        val sx = starX(hit)
        val sy = starY(hit)
        goneAt[hit] = time
        turns[hit]++
        return gather(sx, sy, 1)
    }

    private fun near(dx: Float, dy: Float, reach: Float) = dx * dx + dy * dy <= reach * reach

    private fun gather(x: Float, y: Float, value: Int): Cue {
        streak = if (time - lastCatch <= LINGER) streak + 1 else 1
        lastCatch = time
        best = max(best, streak)
        val times = if (streak >= 8) 3 else if (streak >= 4) 2 else 1
        val worth = value * times
        caught++
        score += worth
        gazeX.target = ((x - 170f) / 130f).coerceIn(-1f, 1f)
        gazeY.target = ((y - 215f) / 130f).coerceIn(-1f, .4f)
        val rose = value > 1
        juice.burst(if (rose) Bit.Heart else Bit.Star, x, y, if (rose) 10 else 5, if (rose) 190f else 130f, if (rose) .9f else .5f)
        juice.burst(Bit.Sparkle, x, y, if (rose) 16 else 9, if (rose) 210f else 150f)
        juice.ring(x, y)
        val step = streak == 4 || streak == 8
        when {
            rose -> juice.say("Rose Comet!", x, y - 30f, true)
            step -> juice.say(TIMES[times], x, y - 32f, true)
        }
        juice.say(PLUS[min(worth, 9)], x, y)
        if (rose) {
            juice.flash()
            juice.knock(30f)
        }
        cue = if (rose) "A rose comet!" else if (times > 1) "What a streak!" else "Got one!"
        return if (rose) Cue.Comet else if (step || streak == 1) Cue.Star else rung(streak - 1)
    }

    private fun sky(delta: Float): Cue? {
        if (playing) {
            val left = ceil(15f - time).toInt().coerceAtLeast(0)
            if (left != seconds) seconds = left
            if (streak > 0 && time - lastCatch > LINGER) streak = 0
            val c = comet
            if (c >= 0) {
                if (time - lastCatch > .5f) {
                    gazeX.target = ((cometX(c) - 170f) / 130f).coerceIn(-1f, 1f)
                    gazeY.target = -.8f
                }
                trail += delta
                if (trail > .045f && !still) {
                    trail = 0f
                    juice.emit(Bit.Sparkle, cometX(c) - cometWay(c) * 14f, cometY(c) - 4f, -cometWay(c) * 26f, 8f, .7f, .42f, 1)
                }
            } else if (time - lastCatch > 2f) {
                gazeX.target = 0f
                gazeY.target = -.35f
            }
        }
        glow.target = if (playing) min(streak, 8) / 8f else if (score > 0) .7f else 0f
        if (still) {
            gazeX.settle()
            gazeY.settle()
            glow.settle()
        } else {
            gazeX.step(delta)
            gazeY.step(delta)
            glow.step(delta)
        }
        return if (playing && time >= 15f) end() else null
    }

    fun result(): GameResult {
        check(finished)
        val run = if (best >= 2) " Best streak: $best." else ""
        val detail =
            when (game) {
                Game.peek_a_boo -> "Found you ${times(caught)} in six rounds of peek-a-boo!$run"
                Game.block_tower ->
                    "Stacked ${if (caught == 1) "1 block" else "$caught blocks"} " +
                        (if (toppled) "before a giggly topple!" else "all the way to the top!") +
                        if (best >= 2) " $best perfect drops in a row." else ""
                else -> "Caught ${if (caught == 1) "1 glowing star" else "$caught glowing stars"} together in 15 seconds.$run"
            }
        return GameResult(game, score, detail)
    }

    private fun times(n: Int) = if (n == 1) "once" else if (n == 2) "twice" else "$n times"

    companion object {
        private const val CROSSING = 2.7f
        /** How long a streak waits for the next star. */
        private const val LINGER = 1.5f
        private val PLUS = Array(10) { "+$it" }
        private val TIMES = Array(4) { "×$it Streak!" }
        private val NEAT = Array(10) { "Perfect ×$it!" }
    }
}
