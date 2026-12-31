package dev.dyna.kinling.audio

import kotlin.math.*

enum class Cue {
    Chime,
    Giggle,
    Drop,
    Lullaby,
}

object CozySynth {
    const val rate = 24000

    fun render(cue: Cue): ShortArray {
        val seconds =
            when (cue) {
                Cue.Chime -> .54
                Cue.Giggle -> .48
                Cue.Drop -> .26
                Cue.Lullaby -> 1.45
            }
        val frames = (rate * seconds).toInt()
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
                }
            val attack = min(1.0, t / if (cue == Cue.Lullaby) .065 else .006)
            val release = min(1.0, (frames - 1 - i) / 650.0)
            (wave * attack * release * 10500).roundToInt().toShort()
        }
    }
}
