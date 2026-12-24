package org.librefret.app.audio

import org.librefret.app.music.Drum
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

fun click(hz: Double, sampleRate: Int) = synthesize(0.05, sampleRate) { t -> sin(2 * PI * hz * t) * exp(-t * 90) }

fun drumKit(sampleRate: Int): Map<Drum, FloatArray> {
    val random = Random(1)
    var previous = 0.0
    return mapOf(
        // The pitch drops from 160 to 48 Hz; the phase is the integral of that curve.
        Drum.KICK to synthesize(0.35, sampleRate) { t ->
            sin(2 * PI * (48 * t + 112 / 30.0 * (1 - exp(-t * 30)))) * exp(-t * 11) * 1.3
        },
        Drum.SNARE to synthesize(0.2, sampleRate) { t ->
            random.nextDouble(-1.0, 1.0) * exp(-t * 22) * 0.7 + sin(2 * PI * 185 * t) * exp(-t * 28) * 0.5
        },
        // The difference between neighbouring samples leaves only the highs.
        Drum.HAT to synthesize(0.06, sampleRate) { t ->
            val noise = random.nextDouble(-1.0, 1.0)
            ((noise - previous) * exp(-t * 80) * 0.3).also { previous = noise }
        },
    )
}

private inline fun synthesize(seconds: Double, sampleRate: Int, wave: (Double) -> Double) =
    FloatArray((seconds * sampleRate).toInt()) { wave(it / sampleRate.toDouble()).toFloat() }
