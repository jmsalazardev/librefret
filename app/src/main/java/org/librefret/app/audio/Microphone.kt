package org.librefret.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlin.concurrent.thread
import kotlin.math.sqrt

/** Listens for single notes and tells their level (RMS). The sound is analysed in memory and never stored or sent. */
class Microphone(private val onHeard: (Pitch?, Double) -> Unit) {
    @Volatile private var running: Thread? = null

    /** Needs the RECORD_AUDIO permission. Returns whether the microphone could be opened. */
    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running != null) return true
        val rate = 44100
        val size = pitchFrame(rate)
        val minimum = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        if (minimum <= 0) return false
        // This source skips the noise suppression meant for calls, which eats sustained notes.
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT, maxOf(minimum, size * 4 * 2),
            )
        } catch (_: SecurityException) {
            return false
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return false
        }
        record.startRecording()
        running = thread(name = "microphone") {
            val window = FloatArray(size)
            val hop = FloatArray(1536)
            val filter = RumbleFilter(rate)
            // Levels only, to look into a phone that hears nothing: adb shell setprop log.tag.LibreFretMic DEBUG
            val debug = Log.isLoggable("LibreFretMic", Log.DEBUG)
            while (running === Thread.currentThread()) {
                val read = record.read(hop, 0, hop.size, AudioRecord.READ_BLOCKING)
                if (read <= 0) break
                val raw = if (debug) level(hop, read) else 0.0
                filter.process(hop, read)
                window.copyInto(window, 0, read)
                hop.copyInto(window, size - read, 0, read)
                val pitch = detectPitch(window, rate)
                val filtered = level(hop, read)
                if (debug) Log.d("LibreFretMic", "raw=%.5f filtered=%.5f hz=%.1f".format(raw, filtered, pitch?.hz ?: 0.0))
                onHeard(pitch, filtered)
            }
            record.stop()
            record.release()
        }
        return true
    }

    fun stop() {
        running = null
    }

    private fun level(samples: FloatArray, count: Int): Double {
        var energy = 0.0
        for (i in 0 until count) energy += samples[i] * samples[i]
        return sqrt(energy / count)
    }
}
