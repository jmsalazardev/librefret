package org.librefret.app.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sin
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

// An unplugged electric guitar is this quiet. Noise is told apart by its lack of a clear period.
private const val QUIETEST = 0.0003

/** Samples that [detectPitch] needs. */
fun pitchFrame(sampleRate: Int) = WINDOW + sampleRate / LOWEST_HZ + 2

/** Where a level (RMS, 1 is full scale) goes on a meter from 0 to 1: -60 dB is empty, -20 dB is full. */
fun meterPosition(level: Double) = if (level <= 0) 0f else ((20 * log10(level) + 60) / 40).coerceIn(0.0, 1.0).toFloat()

/**
 * Removes the offset and the rumble below the guitar, which microphones pick up and which hide the
 * period of a quiet string. A second order high-pass that keeps its state from one block to the next.
 */
class RumbleFilter(sampleRate: Int) {
    private val w = 2 * PI * LOWEST_HZ / sampleRate
    private val alpha = sin(w) / sqrt(2.0)
    private val gain = (1 + cos(w)) / 2 / (1 + alpha)
    private val a1 = -2 * cos(w) / (1 + alpha)
    private val a2 = (1 - alpha) / (1 + alpha)
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    /** Filters the first [count] samples in place. */
    fun process(samples: FloatArray, count: Int = samples.size) {
        for (i in 0 until count) {
            val x = samples[i].toDouble()
            val y = gain * (x - 2 * x1 + x2) - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            samples[i] = y.toFloat()
        }
    }
}

/**
 * McLeod pitch method: the normalized autocorrelation peaks at every multiple of the period, and
 * the first peak almost as high as the best one is the period itself. Null if there is no clear note.
 */
fun detectPitch(samples: FloatArray, sampleRate: Int): Pitch? {
    val longest = sampleRate / LOWEST_HZ
    var energy = 0.0
    for (i in 0 until WINDOW) energy += samples[i] * samples[i]
    if (sqrt(energy / WINDOW) < QUIETEST) return null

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
