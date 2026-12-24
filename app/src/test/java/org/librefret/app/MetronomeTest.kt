package org.librefret.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.librefret.app.audio.Cue
import org.librefret.app.audio.Mixer
import org.librefret.app.music.Score
import org.librefret.app.music.TapTempo
import kotlin.math.abs

class MetronomeTest {
    private val rate = 48000

    @Test fun tellsEveryBeatOfTheBar() {
        val mixer = Mixer(rate).apply { bpm = 120; start(Score(emptyList(), beatsPerBar = 3)) }
        val cues = mutableListOf<Cue>()
        val block = FloatArray(256)
        var frame = 0L
        while (frame < 10 * rate) {
            // The beat has to stay right when the tempo changes on the way.
            if (frame >= 5 * rate) mixer.bpm = 240
            mixer.render(block, frame) { cues += it }
            frame += block.size
        }
        assertEquals(listOf(-3, -2, -1, 0, 1, 2, 0, 1, 2, 0), cues.take(10).map { it.beat.toInt() })
        cues.take(10).forEachIndexed { i, cue -> assertTrue(abs(cue.frame - i * 0.5 * rate) <= 2) }
        cues.takeLast(10).zipWithNext().forEach { (a, b) -> assertTrue(abs(b.frame - a.frame - rate / 4) <= 2) }
        cues.drop(3).forEachIndexed { i, cue -> assertEquals(i % 3, cue.beat.toInt()) }
    }

    @Test fun learnsTheTempoFromTaps() {
        val tempo = TapTempo()
        assertEquals(null, tempo.tap(10_000))
        assertEquals(120, tempo.tap(10_500))
        assertEquals(119, tempo.tap(11_010))
        assertEquals(120, tempo.tap(11_500))
        // After a pause the old taps do not count.
        assertEquals(null, tempo.tap(20_000))
        assertEquals(60, tempo.tap(21_000))
    }
}
