package org.librefret.app.audio

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.random.Random

fun midiToHz(midi: Int) = 440.0 * 2.0.pow((midi - 69) / 12.0)

/** Synthesizes a plucked string (extended Karplus-Strong), so the app needs no samples. */
fun pluck(midi: Int, sampleRate: Int, seconds: Double = 1.8): FloatArray {
    val hz = midiToHz(midi)
    val period = sampleRate / hz
    val damping = 0.35 // Weight of the older sample in the loop filter; also its delay in samples.
    val delay = floor(period - damping - 0.1).toInt()
    val fraction = period - damping - delay // 0.1..1.1, supplied by an all-pass filter.
    val allPass = (1 - fraction) / (1 + fraction)
    val decaySeconds = 4.5 * (82.4 / hz).pow(0.4)
    val loopGain = 10.0.pow(-3.0 / (hz * decaySeconds))

    // Excitation: softened noise, combed to imitate picking near the bridge.
    val random = Random(midi)
    val noise = DoubleArray(delay + 1)
    var smooth = 0.0
    for (i in noise.indices) {
        smooth += 0.5 * (random.nextDouble(-1.0, 1.0) - smooth)
        noise[i] = smooth
    }
    val pick = (period * 0.18).toInt().coerceAtLeast(1)
    val burst = DoubleArray(noise.size) { noise[it] - noise[(it - pick).mod(noise.size)] }

    val out = DoubleArray((sampleRate * seconds).toInt())
    var previousIn = 0.0
    var previousOut = 0.0
    for (n in out.indices) {
        if (n <= delay) {
            out[n] = burst[n]
        } else {
            val filtered = loopGain * ((1 - damping) * out[n - delay] + damping * out[n - delay - 1])
            previousOut = allPass * filtered + previousIn - allPass * previousOut
            previousIn = filtered
            out[n] = previousOut
        }
    }
    val peak = out.maxOf { abs(it) }
    val fadeIn = sampleRate / 1000
    val fadeOut = sampleRate / 10
    return FloatArray(out.size) { n ->
        val envelope = minOf(1.0, n / fadeIn.toDouble(), (out.size - 1 - n) / fadeOut.toDouble())
        (out[n] / peak * envelope).toFloat()
    }
}
