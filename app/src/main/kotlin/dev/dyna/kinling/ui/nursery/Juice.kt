package dev.dyna.kinling.ui.nursery

import dev.dyna.kinling.art.Motion
import kotlin.math.*
import kotlin.random.Random

/** A damped spring in small fixed steps, so one late frame never makes it explode. */
internal class Bounce(private val tension: Float, private val friction: Float, var value: Float = 0f) {
    var speed = 0f
    var target = value
    val resting get() = abs(speed) < .02f && abs(target - value) < .002f

    fun step(delta: Float) {
        if (resting) {
            settle()
            return
        }
        var left = min(delta, 2f)
        while (left > 0f) {
            val dt = min(left, 1 / 120f)
            speed += ((target - value) * tension - speed * friction) * dt
            value += speed * dt
            left -= dt
        }
    }

    fun settle() {
        value = target
        speed = 0f
    }
}

internal enum class Bit { Sparkle, Star, Heart, Confetti, Dust, Ring }

/**
 * Sparkles, popups and bumps for one round. Everything lives in fixed arrays that wrap around, so a
 * wild streak replaces its oldest sparkle instead of asking for memory in the middle of a frame.
 */
internal class Juice(val motion: Motion, seed: Int = 1) {
    val lively = motion == Motion.LIVELY
    private val still = motion == Motion.STILL
    private val random = Random(seed)

    val x = FloatArray(BITS)
    val y = FloatArray(BITS)
    private val vx = FloatArray(BITS)
    private val vy = FloatArray(BITS)
    val angle = FloatArray(BITS)
    private val spin = FloatArray(BITS)
    val size = FloatArray(BITS)
    private val age = FloatArray(BITS)
    private val span = FloatArray(BITS)
    val kind = IntArray(BITS)
    val hue = IntArray(BITS)
    private var next = 0

    val words = arrayOfNulls<String>(POPS)
    val wordX = FloatArray(POPS)
    val wordY = FloatArray(POPS)
    val wordAge = FloatArray(POPS) { DONE }
    val loud = BooleanArray(POPS)
    private var word = 0

    /** The board's own little bump, in board units. */
    val bump = Bounce(520f, 21f)
    var flash = 0f
        private set

    /** What's left of a sparkle, from one to nothing. */
    fun life(i: Int) = if (span[i] <= 0f) 0f else 1 - age[i] / span[i]

    val busy: Boolean
        get() {
            if (flash > 0f || !bump.resting) return true
            for (i in 0 until BITS) if (span[i] > 0f) return true
            for (i in 0 until POPS) if (wordAge[i] < DONE) return true
            return false
        }

    fun emit(bit: Bit, px: Float, py: Float, sx: Float, sy: Float, seconds: Float, scale: Float, color: Int) {
        val i = next
        next = (i + 1) % BITS
        kind[i] = bit.ordinal
        x[i] = px
        y[i] = py
        vx[i] = sx
        vy[i] = sy
        angle[i] = random.nextFloat() * 360
        spin[i] = (random.nextFloat() - .5f) * 420
        size[i] = scale
        age[i] = 0f
        span[i] = seconds
        hue[i] = color
    }

    /** [count] bits flying out of one point, in the board's four party colors. A [gap] keeps them off a face. */
    fun burst(bit: Bit, px: Float, py: Float, count: Int, reach: Float = 120f, scale: Float = 1f, gap: Float = 0f) {
        if (still) return
        val amount = if (lively) count else (count + 2) / 3
        val turn = random.nextFloat() * TAU
        for (i in 0 until amount) {
            val a = turn + i * TAU / amount + (random.nextFloat() - .5f) * .5f
            val v = reach * (.55f + random.nextFloat() * .6f)
            emit(bit, px + cos(a) * gap, py + sin(a) * gap, cos(a) * v, sin(a) * v - reach * .35f, .55f + random.nextFloat() * .4f,
                scale * (.7f + random.nextFloat() * .5f), i % 4)
        }
    }

    /** Two low puffs where wood meets wood. */
    fun puff(px: Float, py: Float, half: Float) {
        if (still) return
        for (i in 0 until if (lively) 8 else 4) {
            val side = if (i % 2 == 0) 1 else -1
            emit(Bit.Dust, px + side * half, py, side * (24f + random.nextFloat() * 46), -6f - random.nextFloat() * 24,
                .4f + random.nextFloat() * .25f, .7f + random.nextFloat() * .7f, 0)
        }
    }

    fun ring(px: Float, py: Float) {
        if (!still) emit(Bit.Ring, px, py, 0f, 0f, .5f, 1f, 0)
    }

    fun confetti() {
        if (still) return
        for (i in 0 until if (lively) 54 else 16)
            emit(if (i % 6 == 0) Bit.Star else Bit.Confetti, random.nextFloat() * 340, -8f - random.nextFloat() * 90,
                (random.nextFloat() - .5f) * 50, 60f + random.nextFloat() * 70, 2f + random.nextFloat() * .9f,
                if (i % 6 == 0) .5f else .8f + random.nextFloat() * .5f, i % 4)
    }

    /** [text] is always a finished string from a table, never one built while playing. */
    fun say(text: String, px: Float, py: Float, big: Boolean = false) {
        val i = word
        word = (i + 1) % POPS
        words[i] = text
        wordX[i] = px.coerceIn(if (big) 86f else 34f, if (big) 254f else 306f)
        wordY[i] = py.coerceIn(42f, 280f)
        wordAge[i] = 0f
        loud[i] = big
    }

    fun knock(force: Float) {
        if (lively) bump.speed += force
    }

    fun flash() {
        if (!still) flash = 1f
    }

    fun step(delta: Float) {
        flash = max(0f, flash - delta * 2.6f)
        bump.step(delta)
        for (i in 0 until POPS) if (wordAge[i] < DONE) wordAge[i] = min(DONE, wordAge[i] + delta)
        for (i in 0 until BITS) {
            if (span[i] <= 0f) continue
            age[i] += delta
            if (age[i] >= span[i]) {
                span[i] = 0f
                continue
            }
            val paper = kind[i] == Bit.Confetti.ordinal
            val drag = exp(-delta * if (paper) 1.1f else 2.4f)
            vx[i] *= drag
            vy[i] = vy[i] * drag + delta * when (kind[i]) {
                Bit.Dust.ordinal -> -8f
                Bit.Ring.ordinal -> 0f
                Bit.Confetti.ordinal -> 95f
                else -> 130f
            }
            x[i] += vx[i] * delta
            y[i] += vy[i] * delta
            angle[i] += spin[i] * delta
        }
    }

    companion object {
        const val BITS = 96
        const val POPS = 5
        /** Seconds a popup stays. */
        const val DONE = 1.05f
        private const val TAU = (2 * PI).toFloat()
    }
}
