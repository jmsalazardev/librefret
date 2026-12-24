package org.librefret.app.audio

import org.librefret.app.music.FretNote
import org.librefret.app.music.Score
import org.librefret.app.music.Technique
import java.util.concurrent.ConcurrentHashMap

/** At output frame [frame] the score reaches [beat], where note [index] sounds or something else happens. */
data class Cue(val frame: Long, val index: Int, val beat: Double) {
    companion object {
        const val COUNT_IN = -1
        const val END = -2
        const val STRUM = -3
        const val CLICK = -4
    }
}

/** Sample-accurate sequencer and mixer. Has no Android code, and is not thread-safe. */
class Mixer(private val sampleRate: Int) {
    var bpm = 100
    var metronome = true
    var guitar = true
    var loop = true

    private class Voice(val samples: FloatArray, val gain: Float, val string: Int, delay: Int = 0) {
        var position = -delay
        var level = 1f
        var fadeStep = 0f
        val finished get() = position >= samples.size || level <= 0f
    }

    private val plucks = ConcurrentHashMap<Int, FloatArray>()
    private val voices = ArrayList<Voice>()
    private val click = click(1000.0, sampleRate)
    private val accent = click(1600.0, sampleRate)
    private val drums = drumKit(sampleRate)

    private var score: Score? = null
    private var beat = 0.0
    private var nextNote = 0
    private var nextStrum = 0
    private var nextDrum = 0
    private var nextClick = 0

    val idle get() = score == null && voices.isEmpty()

    /** Safe to call from any thread, to prepare a note before it is needed. */
    fun sample(midi: Int): FloatArray = plucks.getOrPut(midi) { pluck(midi, sampleRate) }

    fun start(newScore: Score) {
        fadeVoices { true }
        score = newScore
        rewind()
        beat = -newScore.beatsPerBar.toDouble()
        nextClick = -newScore.beatsPerBar
    }

    fun stop() {
        score = null
        fadeVoices { true }
    }

    fun playNote(note: FretNote) {
        fadeVoices { it.string == note.string }
        voices += Voice(sample(note.midi), 0.6f, note.string)
    }

    /** Plays [notes] one after another, [gap] seconds apart: a strum if it is tiny, a melody if not. */
    fun playSequence(notes: List<Int>, gap: Double) {
        fadeVoices { it.string != NO_STRING }
        notes.forEachIndexed { i, midi ->
            voices += Voice(sample(midi), if (notes.size > 2) 0.24f else 0.45f, FREE_STRING, (i * gap * sampleRate).toInt())
        }
    }

    fun render(out: FloatArray, firstFrame: Long, emit: (Cue) -> Unit) {
        for (i in out.indices) {
            score?.let { advance(it, firstFrame + i, emit) }
            var mix = 0f
            for (v in voices.indices) {
                val voice = voices[v]
                if (voice.finished) continue
                if (voice.position >= 0) mix += voice.samples[voice.position] * voice.gain * voice.level
                voice.position++
                voice.level -= voice.fadeStep
            }
            out[i] = mix.coerceIn(-1f, 1f)
        }
        voices.removeAll { it.finished }
    }

    private fun rewind() {
        nextNote = 0
        nextStrum = 0
        nextDrum = 0
        nextClick = 0
    }

    private fun advance(score: Score, frame: Long, emit: (Cue) -> Unit) {
        if (beat >= score.beats - EPSILON) {
            if (!loop) {
                this.score = null
                emit(Cue(frame, Cue.END, beat))
                return
            }
            beat -= score.beats
            rewind()
        }
        if (beat >= nextClick - EPSILON) {
            if (nextClick == -score.beatsPerBar) emit(Cue(frame, Cue.COUNT_IN, beat))
            // With nothing else to follow, the clicks themselves tell where the beat is.
            else if (score.notes.isEmpty() && score.strums.isEmpty()) emit(Cue(frame, Cue.CLICK, nextClick.toDouble()))
            // The count-in always sounds: without it there is no way to come in on time.
            if (nextClick < 0 || metronome && score.drums.isEmpty()) {
                voices += Voice(if (nextClick.mod(score.beatsPerBar) == 0) accent else click, 0.35f, NO_STRING)
            }
            nextClick++
        }
        while (true) {
            val hit = score.drums.getOrNull(nextDrum) ?: break
            if (beat < hit.start - EPSILON) break
            voices += Voice(drums.getValue(hit.drum), 0.4f, NO_STRING)
            nextDrum++
        }
        val strum = score.strums.getOrNull(nextStrum)
        if (strum != null && beat >= strum.start - EPSILON) {
            emit(Cue(frame, Cue.STRUM, strum.start))
            playSequence(strum.notes.map { it.midi }, STRUM_GAP)
            nextStrum++
        }
        val note = score.notes.getOrNull(nextNote)
        if (note != null && beat >= note.start - EPSILON) {
            emit(Cue(frame, nextNote, note.start))
            fadeVoices { it.string != NO_STRING }
            if (guitar) {
                val gain = if (note.technique == Technique.PICK) 0.6f else 0.4f
                voices += Voice(sample(note.note.midi), gain, note.note.string)
            }
            nextNote++
        }
        beat += bpm / 60.0 / sampleRate
    }

    private inline fun fadeVoices(which: (Voice) -> Boolean) {
        for (voice in voices) if (which(voice)) voice.fadeStep = 1f / (sampleRate * 0.02f)
    }

    private companion object {
        const val EPSILON = 1e-7
        const val STRUM_GAP = 0.012
        const val NO_STRING = -1
        const val FREE_STRING = -2
    }
}
