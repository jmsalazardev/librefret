package org.librefret.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.os.Process
import org.librefret.app.music.FretNote
import org.librefret.app.music.LAST_FRET
import org.librefret.app.music.Score
import org.librefret.app.music.Tuning
import java.util.concurrent.ConcurrentLinkedDeque
import kotlin.concurrent.thread

/** The [cue] being heard, and how long ago it sounded. */
class Playback(val cue: Cue, val seconds: Double)

/** Plays a [Mixer] through an AudioTrack. The track only exists while there is something to hear. */
class AudioEngine {
    private val sampleRate = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC)
    private val mixer = Mixer(sampleRate)
    private val lock = Any()
    private var session: Session? = null // Guarded by lock.

    private class Session(val track: AudioTrack) {
        @Volatile var written = 0L
        val cues = ConcurrentLinkedDeque<Cue>()
        val timestamp = AudioTimestamp()
    }

    init {
        thread(name = "pluck-warmup", priority = Thread.MIN_PRIORITY) {
            for (midi in Tuning.DROP_C.strings.first()..Tuning.STANDARD.strings.last() + LAST_FRET) mixer.sample(midi)
        }
    }

    fun configure(bpm: Int, metronome: Boolean, guitar: Boolean, loop: Boolean) = synchronized(lock) {
        mixer.bpm = bpm
        mixer.metronome = metronome
        mixer.guitar = guitar
        mixer.loop = loop
    }

    fun start(score: Score) = synchronized(lock) {
        session?.cues?.clear()
        mixer.start(score)
        ensureSession()
    }

    fun stop() = synchronized(lock) {
        mixer.stop()
        session?.cues?.clear()
        Unit
    }

    fun playNote(note: FretNote) = synchronized(lock) {
        mixer.playNote(note)
        ensureSession()
    }

    /** Plays [notes] one after another, [gap] seconds apart. */
    fun playSequence(notes: List<Int>, gap: Double) = synchronized(lock) {
        mixer.playSequence(notes, gap)
        ensureSession()
    }

    /** What is being heard now, allowing for output latency, or null before the first cue. */
    fun playback(): Playback? = synchronized(lock) {
        val session = session ?: return null
        val heard = heardFrame(session)
        var current: Cue? = null
        while (true) {
            val next = session.cues.peekFirst() ?: break
            if (next.frame > heard) break
            current = session.cues.pollFirst()
        }
        current?.let {
            session.cues.addFirst(it)
            Playback(it, (heard - it.frame).toDouble() / sampleRate)
        }
    }

    private fun heardFrame(session: Session): Long {
        val track = session.track
        val timestamp = session.timestamp
        if (track.getTimestamp(timestamp) && timestamp.framePosition > 0) {
            val age = System.nanoTime() - timestamp.nanoTime
            if (age < 1_000_000_000L) {
                return (timestamp.framePosition + age * sampleRate / 1_000_000_000L).coerceAtMost(session.written)
            }
        }
        return track.playbackHeadPosition.toLong() and 0xffffffffL
    }

    private fun ensureSession() {
        if (session != null) return
        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val minimum = AudioTrack.getMinBufferSize(sampleRate, format.channelMask, format.encoding)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(format)
            .setBufferSizeInBytes(minimum * 2)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
        val started = Session(track)
        session = started
        track.play()
        thread(name = "audio") { run(started) }
    }

    private fun run(session: Session) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val block = FloatArray(256)
        var idleFrames = 0
        while (true) {
            synchronized(lock) {
                idleFrames = if (mixer.idle) idleFrames + block.size else 0
                // The silent second lets the last note and the end cue come out before closing.
                if (idleFrames <= sampleRate) mixer.render(block, session.written) { session.cues.add(it) }
                else this.session = null
            }
            if (idleFrames > sampleRate) break
            val result = session.track.write(block, 0, block.size, AudioTrack.WRITE_BLOCKING)
            if (result < 0) {
                // The output went away; the next note opens a new track.
                synchronized(lock) {
                    mixer.stop()
                    this.session = null
                }
                break
            }
            session.written += block.size
        }
        session.track.release()
    }
}
