package org.librefret.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.librefret.app.music.*

class MusicTest {
    private val standard = Tuning.STANDARD

    private fun spelled(root: Int, scale: Scale) =
        Key(root, scale).let { key -> scale.degrees.joinToString(" ") { key.nameOf(it).text(false) } }

    private fun frets(root: Int, scale: Scale, shape: Shape, tuning: Tuning = standard) =
        shape.position(Key(root, scale), tuning).notes.groupBy({ it.string }, { it.fret }).values.toList()

    @Test fun spelling() {
        assertEquals("D F G A C", spelled(2, Scale.MINOR_PENTATONIC))
        assertEquals("F G A B♭ C D E", spelled(5, Scale.MAJOR))
        assertEquals("D♭ E♭ F G♭ A♭ B♭ C", spelled(1, Scale.MAJOR))
        assertEquals("C♯ D♯ E F♯ G♯ A B", spelled(1, Scale.NATURAL_MINOR))
        assertEquals("A B C D E F G♯", spelled(9, Scale.HARMONIC_MINOR))
        assertEquals("Si♭", Key(10, Scale.MAJOR).root.text(true))
    }

    @Test fun keySignaturesAndRelatives() {
        fun signature(root: Int, scale: Scale) = Key(root, scale).signature
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), List(7) { signature(it * 7 % 12, Scale.MAJOR) })
        assertEquals(listOf(-1, -2, -3, -4, -5), List(5) { signature((it + 1) * 5 % 12, Scale.MAJOR) })
        assertEquals(1, signature(4, Scale.MINOR_PENTATONIC))
        for (root in 0..11) {
            val key = Key(root, Scale.MAJOR)
            assertEquals(root, key.relative.relative.rootPitchClass)
            assertEquals(key.signature, key.relative.signature)
        }
    }

    @Test fun stringNames() {
        fun names(tuning: Tuning) = List(6) { tuning.stringName(it, false) }.joinToString(" ")
        assertEquals("E A D G B E", names(standard))
        assertEquals("E♭ A♭ D♭ G♭ B♭ E♭", names(Tuning.HALF_STEP_DOWN))
        assertEquals("D A D F♯ A D", names(Tuning.OPEN_D))
    }

    @Test fun minorPentatonicBoxes() {
        // The textbook A minor boxes, low string to high.
        val am = Scale.MINOR_PENTATONIC
        assertEquals(listOf(listOf(5, 8), listOf(5, 7), listOf(5, 7), listOf(5, 7), listOf(5, 8), listOf(5, 8)), frets(9, am, Shape.E))
        assertEquals(listOf(listOf(8, 10), listOf(7, 10), listOf(7, 10), listOf(7, 9), listOf(8, 10), listOf(8, 10)), frets(9, am, Shape.D))
        assertEquals(listOf(listOf(10, 12), listOf(10, 12), listOf(10, 12), listOf(9, 12), listOf(10, 13), listOf(10, 12)), frets(9, am, Shape.C))
        assertEquals(listOf(listOf(0, 3), listOf(0, 3), listOf(0, 2), listOf(0, 2), listOf(1, 3), listOf(0, 3)), frets(9, am, Shape.A))
        assertEquals(listOf(listOf(3, 5), listOf(3, 5), listOf(2, 5), listOf(2, 5), listOf(3, 5), listOf(3, 5)), frets(9, am, Shape.G))
        // A half step down, the same shapes one fret higher; in drop D only the low string changes.
        assertEquals(frets(9, am, Shape.E).map { s -> s.map { it + 1 } }, frets(9, am, Shape.E, Tuning.HALF_STEP_DOWN))
        assertEquals(frets(9, am, Shape.E).drop(1), frets(9, am, Shape.E, Tuning.DROP_D).drop(1))
    }

    @Test fun majorPentatonicBox() {
        assertEquals(
            listOf(listOf(5, 7), listOf(4, 7), listOf(4, 7), listOf(4, 6), listOf(5, 7), listOf(5, 7)),
            frets(9, Scale.MAJOR_PENTATONIC, Shape.E),
        )
    }

    @Test fun everyCagedPositionIsComplete() = forEveryKey { key ->
        for (tuning in listOf(standard, Tuning.HALF_STEP_DOWN)) for (position in cagedPositions(key, tuning)) {
            val range = tuning.strings[0] + position.low..tuning.strings[5] + position.low + 4
            assertEquals(range.filter { key.degreeOf(it) != null }, position.notes.map { it.midi })
        }
    }

    @Test fun threePerString() {
        val g = threePerStringPositions(Key(7, Scale.MAJOR), standard)
        assertEquals(
            listOf(listOf(3, 5, 7), listOf(3, 5, 7), listOf(4, 5, 7), listOf(4, 5, 7), listOf(5, 7, 8), listOf(5, 7, 8)),
            g[0].notes.groupBy({ it.string }, { it.fret }).values.toList(),
        )
        forEveryKey { key ->
            if (key.scale.degrees.size == 7) for (tuning in Tuning.entries) for (position in threePerStringPositions(key, tuning)) {
                assertTrue(position.notes.zipWithNext().all { (a, b) -> a.midi < b.midi })
                assertTrue("$tuning ${position.notes}", position.notes.all { it.fret in 0..LAST_FRET && key.degreeOf(it.midi) != null })
            }
        }
    }

    @Test fun positionsShowTheirNotes() = forEveryKey { key ->
        for (tuning in Tuning.entries) for (position in cagedPositions(key, tuning)) {
            assertTrue(position.frets.count() >= 7)
            assertTrue(position.notes.all { it.fret in position.frets })
        }
    }

    @Test fun exercisesAreOrderedAndInScale() = forEveryKey { key ->
        val positions = cagedPositions(key, standard)
        for (exercise in Exercise.entries) for (selected in listOf(0, 3, null)) {
            val score = buildScore(key, positions, selected, exercise, 3, seed = 7)
            assertTrue(score.notes.size > 6)
            assertTrue(score.notes.zipWithNext().all { (a, b) -> a.start < b.start })
            assertTrue(score.notes.all { key.degreeOf(it.note.midi) != null })
            assertTrue(score.notes.last().start < score.beats && score.beats % BEATS_PER_BAR == 0)
        }
    }

    @Test fun legatoMarksHammerOnsAndPullOffs() {
        val key = Key(9, Scale.MINOR_PENTATONIC)
        val notes = buildScore(key, cagedPositions(key, standard), Shape.E.ordinal, Exercise.LEGATO, 2, 0).notes
        assertEquals(Technique.HAMMER_ON, notes[1].technique)
        assertEquals(Technique.PULL_OFF, notes[12].technique)
        assertEquals(Technique.PICK, notes[2].technique)
    }

    @Test fun phraseEndsOnTheRoot() = repeat(50) { seed ->
        val key = Key(2, Scale.DORIAN)
        assertEquals(2, buildScore(key, cagedPositions(key, standard), null, Exercise.PHRASE, 2, seed).notes.last().note.midi.mod(12))
    }

    private fun forEveryKey(check: (Key) -> Unit) {
        for (root in 0..11) for (scale in Scale.entries) check(Key(root, scale))
    }
}
