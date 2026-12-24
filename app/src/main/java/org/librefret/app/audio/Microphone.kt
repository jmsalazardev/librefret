package org.librefret.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.concurrent.thread

/** Listens for single notes. The sound is analysed in memory and never stored or sent. */
class Microphone(private val onPitch: (Pitch?) -> Unit) {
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
            while (running === Thread.currentThread()) {
                val read = record.read(hop, 0, hop.size, AudioRecord.READ_BLOCKING)
                if (read <= 0) break
                window.copyInto(window, 0, read)
                hop.copyInto(window, size - read, 0, read)
                onPitch(detectPitch(window, rate))
            }
            record.stop()
            record.release()
        }
        return true
    }

    fun stop() {
        running = null
    }
}
