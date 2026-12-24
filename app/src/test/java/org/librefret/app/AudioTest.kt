package org.librefret.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.librefret.app.audio.*
import org.librefret.app.music.*
import kotlin.math.abs
import kotlin.math.log2

class AudioTest {
    private val rate = 48000

    @Test fun pluckIsInTune() {
        for (midi in 40..81) {
            val samples = pluck(midi, rate)
            val expected = rate / midiToHz(midi)
            // Many periods apart, so that one sample of lag is only a few cents.
            val periods = (4000 / expected).toInt()
            val center = expected * periods
            // Less than one period wide: the next period correlates just as well.
            val lags = (center - expected * 0.4).toInt()..(center + expected * 0.4).toInt()
            val scores = lags.associateWith { lag -> (9600 until 19200).sumOf { (samples[it] * samples[it + lag]).toDouble() } }
            val best = scores.maxBy { it.value }.key
            val cents = 1200 * log2(center / best)
            assertTrue("midi $midi is off by $cents cents", abs(cents) < 6)
        }
    }

    private fun cues(mixer: Mixer, seconds: Int): List<Cue> {
        val cues = mutableListOf<Cue>()
        val block = FloatArray(256)
        var frame = 0L
        while (frame < seconds * rate) {
            mixer.render(block, frame) { cues += it }
            assertTrue(block.all { it.isFinite() })
            frame += block.size
        }
        return cues
    }

    private val score = Score(List(4) { TabNote(Tuning.STANDARD.note(0, it), it * 1.0) })

    @Test fun notesLandOnTheBeatAcrossLoops() {
        val mixer = Mixer(rate).apply { bpm = 120; start(score) }
        val cues = cues(mixer, 10)
        assertEquals(Cue(0, Cue.COUNT_IN, -4.0), cues.first())
        cues.drop(1).forEachIndexed { i, cue ->
            assertEquals(i % 4, cue.index)
            assertTrue(abs(cue.frame - (2.0 + i * 0.5) * rate) <= 2)
        }
        assertEquals(17, cues.size)
    }

    @Test fun progressionsDoNotSaturate() {
        val key = Key(4, Scale.MAJOR)
        for (groove in Groove.entries) {
            val mixer = Mixer(rate).apply { bpm = 160; start(buildProgression(key, PROGRESSIONS[1], groove, Tuning.STANDARD)) }
            val block = FloatArray(256)
            var clipped = 0
            val cues = mutableListOf<Cue>()
            for (i in 0 until 8 * rate / block.size) {
                mixer.render(block, i * 256L) { cues += it }
                clipped += block.count { abs(it) >= 1f }
            }
            assertTrue("$groove clips $clipped samples", clipped < 8 * rate / 1000)
            assertEquals(listOf(-4.0) + groove.strums, cues.take(1 + groove.strums.size).map { it.beat })
        }
    }

    @Test fun hearsEveryNoteOfTheGuitar() {
        for (sampleRate in listOf(44100, 48000)) for (midi in 36..86) {
            val samples = pluck(midi, sampleRate)
            // The highest notes have died away half a second later.
            for (start in if (midi <= 80) listOf(4000, 20000) else listOf(4000)) {
                val pitch = detectPitch(samples.copyOfRange(start, start + pitchFrame(sampleRate)), sampleRate)
                assertEquals("midi $midi", midi, pitch?.midi)
                assertTrue("midi $midi is off by ${pitch!!.cents}", abs(pitch.cents) < 4)
            }
        }
    }

    @Test fun hearsDetunedNotesButNotNoise() {
        val low = FloatArray(pitchFrame(rate)) { (0.2 * kotlin.math.sin(2 * Math.PI * midiToHz(40) * 1.01 * it / rate)).toFloat() }
        assertEquals(17.2, detectPitch(low, rate)!!.cents, 1.0)
        val random = kotlin.random.Random(3)
        assertEquals(null, detectPitch(FloatArray(pitchFrame(rate)) { random.nextFloat() - 0.5f }, rate))
        assertEquals(null, detectPitch(FloatArray(pitchFrame(rate)), rate))
    }

    @Test fun hearsQuietStringsOverRumble() {
        for (midi in listOf(40, 45, 50, 55, 59, 64)) {
            val frame = pitchFrame(rate)
            val samples = FloatArray(rate + frame) { i ->
                val t = 2 * Math.PI * i / rate
                val string = 0.0012 * kotlin.math.sin(midiToHz(midi) * t) + 0.0006 * kotlin.math.sin(2 * midiToHz(midi) * t)
                (string + 0.004 + 0.002 * kotlin.math.sin(12 * t)).toFloat()
            }
            assertEquals("unfiltered midi $midi", null, detectPitch(samples.copyOfRange(rate, rate + frame), rate))
            // In blocks, as the microphone delivers them.
            val filter = org.librefret.app.audio.RumbleFilter(rate)
            val heard = samples.toList().chunked(1536).flatMap { block -> block.toFloatArray().also { filter.process(it) }.toList() }
            assertEquals("midi $midi", midi, detectPitch(heard.subList(rate, rate + frame).toFloatArray(), rate)?.midi)
        }
    }

    @Test fun placesLevelsOnTheMeter() {
        assertEquals(0f, org.librefret.app.audio.meterPosition(0.0))
        assertEquals(0f, org.librefret.app.audio.meterPosition(0.0005))
        assertEquals(0.5f, org.librefret.app.audio.meterPosition(0.01), 0.001f)
        assertEquals(1f, org.librefret.app.audio.meterPosition(0.5))
    }

    @Test fun endsWithoutLoop() {
        val mixer = Mixer(rate).apply { bpm = 120; loop = false; start(score) }
        assertEquals(Cue.END, cues(mixer, 8).last().index)
        assertTrue(mixer.idle)
    }
}
