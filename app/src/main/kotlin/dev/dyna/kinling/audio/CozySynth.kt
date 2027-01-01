package dev.dyna.kinling.audio

import kotlin.math.*

enum class Cue {
    Chime,
    Giggle,
    Drop,
    Lullaby,
    // One rung of a pentatonic ladder each, so a streak climbs and never sounds wrong.
    Combo1,
    Combo2,
    Combo3,
    Combo4,
    Combo5,
    Combo6,
    Clack,
    Perfect,
    Star,
    Comet,
    Rustle,
    Tumble,
    Coins,
    Fanfare,
    // What the things in a room say when somebody touches them.
    Breeze,
    Cuckoo,
    Kettle,
    Squeak,
    Bubbles,
    // And what stands in the corner.
    Blip,
    Brush,
    Clink,
    Pouf,
}

/** The rung for a [streak], counting from one. It stays on top once it gets there. */
fun rung(streak: Int) = Cue.entries[Cue.Combo1.ordinal + (streak - 1).coerceIn(0, 5)]

object CozySynth {
    const val rate = 24000
    private val ladder = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 880.0, 1046.5)

    /** A struck bar: a clear tone, a quick glassy overtone and a soft knock at the front. */
    private fun bell(t: Double, pitch: Double, decay: Double): Double {
        if (t < 0) return 0.0
        val phase = 2 * PI * pitch * t
        return (sin(phase) + .3 * sin(phase * 2.76) * exp(-decay * 2.2 * t) + .12 * sin(phase * 5.4) * exp(-decay * 5 * t)) *
            exp(-decay * t) * min(1.0, t / .003)
    }

    private fun wood(t: Double, pitch: Double): Double {
        if (t < 0) return 0.0
        val phase = 2 * PI * pitch * t
        return (sin(phase) * exp(-42 * t) + .55 * sin(phase * 2.41) * exp(-70 * t) + .28 * sin(phase * 4.7) * exp(-120 * t)) *
            min(1.0, t / .0015)
    }

    // The same hush every time. A clip never depends on when it was made.
    private fun hush(i: Int) = sin(i * 12.9898).let { v -> (v * 43758.5453).let { it - floor(it) } * 2 - 1 }

    fun render(cue: Cue): ShortArray {
        val seconds =
            when (cue) {
                Cue.Chime -> .54
                Cue.Giggle -> .48
                Cue.Drop -> .26
                Cue.Lullaby -> 1.45
                Cue.Clack -> .2
                Cue.Perfect -> .72
                Cue.Star -> .5
                Cue.Comet -> .86
                Cue.Rustle -> .24
                Cue.Tumble -> .84
                Cue.Coins -> .7
                Cue.Fanfare -> 1.35
                Cue.Breeze -> 1.1
                Cue.Cuckoo -> .86
                Cue.Kettle -> .8
                Cue.Squeak -> .38
                Cue.Bubbles -> .62
                Cue.Blip -> .46
                Cue.Brush -> .52
                Cue.Clink -> .66
                Cue.Pouf -> .42
                else -> .5
            }
        val frames = (rate * seconds).toInt()
        var soft = 0.0
        return ShortArray(frames) { i ->
            val t = i.toDouble() / rate
            val phase = t * 2 * PI
            val wave =
                when (cue) {
                    Cue.Chime ->
                        (sin(phase * 784) +
                            .24 * sin(phase * 1570) * exp(-9 * t) +
                            .12 * sin(phase * 3111) * exp(-29 * t)) * exp(-9 * t)
                    Cue.Giggle -> {
                        val u = t % .16
                        val a = 2 * PI * (u * (448 + floor(t / .16) * 62) + u * u * 1050)
                        (sin(a) + .22 * sin(2 * a)) * sin(PI * u / .16).pow(2) * .62
                    }
                    Cue.Drop -> sin(phase * (340 + 2350 * t)) * exp(-18 * t)
                    Cue.Lullaby ->
                        (sin(phase * 293.66) +
                            sin(phase * 369.99) +
                            sin(phase * 440) +
                            .62 * sin(phase * 659.25)) * exp(-2.9 * t) * .32
                    Cue.Clack -> wood(t, 410.0) + .5 * wood(t - .028, 548.0)
                    Cue.Perfect ->
                        .5 * wood(t, 440.0) + .62 * bell(t - .03, 783.99, 6.0) + .56 * bell(t - .11, 1174.66, 6.0)
                    Cue.Star ->
                        .6 * bell(t, 1046.5, 9.0) + .5 * bell(t - .055, 1318.51, 9.0) + .46 * bell(t - .11, 1567.98, 8.0)
                    Cue.Comet -> {
                        // Up the whole scale in one breath.
                        var sum = 0.0
                        for (n in 0..5) sum += .42 * bell(t - n * .058, ladder[n] * 1.5, 7.0)
                        sum
                    }
                    Cue.Rustle -> {
                        soft += (hush(i) - soft) * .2
                        soft * 1.5 * sin(PI * t / seconds).pow(2)
                    }
                    Cue.Tumble -> {
                        var sum = 0.0
                        for (n in 0..6) sum += (.95 - n * .1) * wood(t - n * (.115 - n * .006), 470.0 - n * 37 + n % 2 * 90)
                        sum
                    }
                    Cue.Coins ->
                        .55 * bell(t, 1975.53, 15.0) + .55 * bell(t - .075, 2637.02, 9.0) + .3 * bell(t - .19, 2637.02, 9.0)
                    Cue.Fanfare ->
                        .4 * bell(t, 523.25, 5.0) + .4 * bell(t - .12, 659.25, 5.0) + .4 * bell(t - .24, 783.99, 5.0) +
                            .42 * bell(t - .4, 1046.5, 3.2) + .24 * bell(t - .4, 659.25, 3.2) + .2 * bell(t - .4, 783.99, 3.2) +
                            .16 * bell(t - .52, 2093.0, 6.0)
                    Cue.Breeze -> {
                        // The same hush as a rustle, opening up and closing again like a gust does.
                        val swell = sin(PI * t / seconds).pow(1.6)
                        soft += (hush(i) - soft) * (.025 + .085 * swell)
                        soft * 1.9 * swell + .035 * sin(phase * 660 + 5 * sin(phase * 1.7)) * swell
                    }
                    Cue.Cuckoo -> {
                        // A minor third down, on a little wooden pipe.
                        val second = t >= .36
                        val u = if (second) t - .36 else t
                        val a = 2 * PI * (if (second) 659.25 else 783.99) * u
                        val long = if (second) .42 else .27
                        val blow = min(1.0, u / .025) * (1 - u / long).coerceAtLeast(0.0).pow(.7)
                        (sin(a) + .2 * sin(2 * a) + .07 * sin(3 * a)) * .62 * blow + .3 * wood(t, 620.0)
                    }
                    Cue.Kettle -> {
                        // Climbs to its note, trembles there and is taken off the heat.
                        val a = 2 * PI * (1480 * t + 620 * (exp(-9 * t) - 1) / 9) + .9 * sin(phase * 17)
                        val blow = min(1.0, t / .09) * (1 - t / seconds).pow(.8)
                        (.3 * sin(a) + .1 * sin(a * 1.5) + .05 * hush(i)) * blow
                    }
                    Cue.Squeak -> {
                        val second = t >= .17
                        val u = if (second) t - .17 else t
                        val long = if (second) .2 else .13
                        val k = (u / long).coerceAtMost(1.0)
                        val a = 2 * PI * ((if (second) 980 else 860) * u + 560 * long / PI * (1 - cos(PI * k)))
                        (sin(a) + .34 * sin(2 * a) + .16 * sin(3 * a)) * .5 * sin(PI * k).pow(.7)
                    }
                    Cue.Bubbles -> {
                        var sum = 0.0
                        for (n in 0..5) {
                            val u = t - n * (.088 - n * .004)
                            if (u > 0) sum += (.72 - n * .07) * sin(2 * PI * ((330 + n * 74) * u + 1500 * u * u)) * exp(-25 * u) * min(1.0, u / .005)
                        }
                        sum
                    }
                    Cue.Blip -> {
                        // Three steps up, as rounded as a square wave can be.
                        val n = min(3, (t / .085).toInt())
                        val a = phase * (523.25 * doubleArrayOf(1.0, 1.25, 1.5, 2.0)[n])
                        (sin(a) + .3 * sin(3 * a) + .12 * sin(5 * a)) * .5 * exp(-7 * max(0.0, t - .255))
                    }
                    Cue.Brush -> {
                        // Two strokes over rough paper, and a drop of water.
                        val u = (t % .2) / .2
                        soft += (hush(i) - soft) * (.3 + .2 * u)
                        (if (t < .4) soft * 1.3 * sin(PI * u).pow(2) else 0.0) + .34 * bell(t - .3, 1174.66, 12.0)
                    }
                    Cue.Clink ->
                        .5 * bell(t, 1864.66, 13.0) + .42 * bell(t - .13, 2217.46, 12.0) + .32 * bell(t - .26, 1864.66, 10.0) + .16 * wood(t, 820.0)
                    Cue.Pouf -> {
                        // Air leaves a very soft thing.
                        soft += (hush(i) - soft) * (.05 + .1 * exp(-9 * t))
                        soft * 2.6 * exp(-7 * t) + .8 * sin(phase * (150 - 130 * t)) * exp(-15 * t)
                    }
                    else -> {
                        val pitch = ladder[cue.ordinal - Cue.Combo1.ordinal]
                        .8 * bell(t, pitch, 8.0) + .26 * bell(t - .05, pitch * 2, 9.0)
                    }
                }
            val attack = min(1.0, t / if (cue == Cue.Lullaby) .065 else .006)
            val release = min(1.0, (frames - 1 - i) / 650.0)
            (wave * attack * release * 10500).roundToInt().toShort()
        }
    }
}
