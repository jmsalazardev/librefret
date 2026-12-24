package org.librefret.app.audio

import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A detected frequency as the nearest note and its distance in cents, from -50 to 50. */
data class Pitch(val hz: Double) {
    private val exact = 69 + 12 * log2(hz / 440)
    val midi = exact.roundToInt()
    val cents = (exact - midi) * 100
    fun centsFrom(target: Int) = (exact - target) * 100
}

private const val LOWEST_HZ = 55
private const val WINDOW = 2048

/** Samples that [detectPitch] needs. */
fun pitchFrame(sampleRate: Int) = WINDOW + sampleRate / LOWEST_HZ + 2

/**
 * McLeod pitch method: the normalized autocorrelation peaks at every multiple of the period, and
 * the first peak almost as high as the best one is the period itself. Null if there is no clear note.
 */
fun detectPitch(samples: FloatArray, sampleRate: Int): Pitch? {
    val longest = sampleRate / LOWEST_HZ
    var energy = 0.0
    for (i in 0 until WINDOW) energy += samples[i] * samples[i]
    if (sqrt(energy / WINDOW) < 0.0015) return null

    val similarity = DoubleArray(longest + 2)
    var shifted = energy
    for (lag in similarity.indices) {
        var product = 0.0
        for (i in 0 until WINDOW) product += samples[i] * samples[i + lag]
        similarity[lag] = if (energy + shifted > 0) 2 * product / (energy + shifted) else 0.0
        shifted += samples[lag + WINDOW] * samples[lag + WINDOW] - samples[lag] * samples[lag]
    }

    // The best point of each positive stretch, after the one around zero.
    val peaks = mutableListOf<Int>()
    var lag = 1
    while (lag <= longest && similarity[lag] > 0) lag++
    while (lag <= longest) {
        if (similarity[lag] <= 0) {
            lag++
            continue
        }
        var best = lag
        while (lag <= longest && similarity[lag] > 0) {
            if (similarity[lag] > similarity[best]) best = lag
            lag++
        }
        if (similarity[best] >= similarity[best - 1] && similarity[best] >= similarity[best + 1]) peaks += best
    }
    val highest = peaks.maxOfOrNull { similarity[it] } ?: return null
    if (highest < 0.85) return null
    val peak = peaks.first { similarity[it] >= highest * 0.93 }

    // A parabola through three points gives the period with a fraction of a sample.
    val (a, b, c) = listOf(similarity[peak - 1], similarity[peak], similarity[peak + 1])
    val shift = if (a - 2 * b + c == 0.0) 0.0 else 0.5 * (a - c) / (a - 2 * b + c)
    return Pitch(sampleRate / (peak + shift))
}
