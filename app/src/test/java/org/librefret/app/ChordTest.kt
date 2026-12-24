package org.librefret.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.librefret.app.music.*

class ChordTest {
    private fun first(root: Int, quality: ChordQuality) =
        voicings(Chord.of(root, quality), Tuning.STANDARD).first().frets.joinToString("") { it?.toString() ?: "x" }

    @Test fun findsTheChordsEveryoneLearnsFirst() {
        val major = mapOf(0 to "x32010", 2 to "xx0232", 4 to "022100", 5 to "133211", 7 to "320003", 9 to "x02220", 11 to "x24442")
        val minor = mapOf(2 to "xx0231", 4 to "022000", 9 to "x02210", 11 to "x24432")
        major.forEach { (root, frets) -> assertEquals(frets, first(root, ChordQuality.MAJOR)) }
        minor.forEach { (root, frets) -> assertEquals(frets, first(root, ChordQuality.MINOR)) }
        assertEquals("x32310", first(0, ChordQuality.DOMINANT_7))
        assertEquals("x32000", first(0, ChordQuality.MAJOR_7))
        assertEquals("022xxx", first(4, ChordQuality.POWER))
    }

    @Test fun everyChordIsPlayableAndRight() {
        for (tuning in Tuning.entries) for (root in 0..11) for (quality in ChordQuality.entries) {
            val chord = Chord.of(root, quality)
            val found = voicings(chord, tuning)
            if (tuning.hasStandardIntervals) assertTrue("${chord.name(false)} in $tuning", found.size >= 2)
            for (voicing in found) {
                val notes = voicing.notes(tuning)
                assertEquals(root, notes.first().midi.mod(12))
                assertTrue(notes.all { it.midi.mod(12) in chord.pitchClasses })
                assertTrue(voicing.fingers <= 4 && voicing.highest - voicing.lowest <= 3)
            }
        }
    }

    @Test fun diatonicChordsOfTheKey() {
        fun names(key: Key, sevenths: Boolean) = diatonicChords(key, sevenths).joinToString(" ") { it.chord(key).name(false) }
        assertEquals("G Am Bm C D Em F♯°", names(Key(7, Scale.MAJOR), false))
        assertEquals("Cmaj7 Dm7 Em7 Fmaj7 G7 Am7 Bø7", names(Key(0, Scale.MAJOR), true))
        assertEquals("Am B° C Dm Em F G", names(Key(9, Scale.NATURAL_MINOR), false))
        assertEquals("I ii iii IV V vi vii°", diatonicChords(Key(7, Scale.MAJOR), false).joinToString(" ") { it.roman })
        for (root in 0..11) for (scale in listOf(Scale.MAJOR, Scale.NATURAL_MINOR)) diatonicChords(Key(root, scale), true)
    }

    @Test fun progressions() {
        val key = Key(7, Scale.MAJOR)
        assertEquals("G D Em C", PROGRESSIONS[0].steps.joinToString(" ") { it.chord(key).name(false) })
        assertEquals("ii7 – V7 – Imaj7 – Imaj7", PROGRESSIONS[3].title)
        for (progression in PROGRESSIONS) for (groove in Groove.entries) {
            val score = buildProgression(key, progression, groove, Tuning.STANDARD)
            assertEquals(progression.steps.size * 4, score.beats)
            assertTrue(score.strums.zipWithNext().all { (a, b) -> a.start < b.start } && score.strums.none { it.notes.isEmpty() })
            assertTrue(score.drums.zipWithNext().all { (a, b) -> a.start <= b.start } && score.drums.last().start < score.beats)
        }
    }
}
