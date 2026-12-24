package org.librefret.app.music

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.random.Random

enum class Technique { PICK, HAMMER_ON, PULL_OFF }

/** A note of an exercise; [start] is in beats from the beginning. */
data class TabNote(val note: FretNote, val start: Double, val technique: Technique = Technique.PICK)

const val BEATS_PER_BAR = 4

/** A chord swept from the lowest string. */
data class Strum(val start: Double, val notes: List<FretNote>)

data class DrumHit(val start: Double, val drum: Drum)

/** Everything that plays together. Each list is in order of start. */
data class Score(
    val notes: List<TabNote>,
    val strums: List<Strum> = emptyList(),
    val drums: List<DrumHit> = emptyList(),
    private val bars: Int = 0,
    val beatsPerBar: Int = BEATS_PER_BAR,
) {
    /** Whole bars, so that loops stay in time with the metronome. */
    val beats: Int = beatsPerBar * maxOf(1, bars, ceil(((notes.lastOrNull()?.start ?: 0.0) + 0.01) / beatsPerBar).toInt())
}

enum class Exercise { UP_DOWN, GROUPS_OF_3, GROUPS_OF_4, THIRDS, LEGATO, STRING_SKIPPING, PHRASE }

/** Builds [exercise] for the position at [selected], or linking all of them when it is null. */
fun buildScore(key: Key, positions: List<Position>, selected: Int?, exercise: Exercise, notesPerBeat: Int, seed: Int): Score {
    val shapes = if (selected != null) listOf(positions[selected].notes)
    else positions.sortedBy { it.low }.map { it.notes }

    if (exercise == Exercise.PHRASE) return phrase(key, shapes, Random(seed))

    val line = if (selected != null) {
        val up = pattern(shapes[0], exercise)
        val down = pattern(shapes[0].reversed(), exercise)
        up + if (up.last() == down.first()) down.drop(1) else down
    } else {
        // Up one position, down the next: the usual way to connect them.
        shapes.flatMapIndexed { i, notes -> pattern(if (i % 2 == 0) notes else notes.reversed(), exercise) }
    }
    return Score(line.mapIndexed { i, note ->
        val previous = line.getOrNull(i - 1)
        val technique = when {
            exercise != Exercise.LEGATO || previous?.string != note.string -> Technique.PICK
            note.fret > previous.fret -> Technique.HAMMER_ON
            note.fret < previous.fret -> Technique.PULL_OFF
            else -> Technique.PICK
        }
        TabNote(note, i.toDouble() / notesPerBeat, technique)
    })
}

private fun pattern(notes: List<FretNote>, exercise: Exercise): List<FretNote> = when (exercise) {
    Exercise.GROUPS_OF_3 -> notes.windowed(3).flatten()
    Exercise.GROUPS_OF_4 -> notes.windowed(4).flatten()
    Exercise.THIRDS -> notes.windowed(3).flatMap { listOf(it[0], it[2]) }
    Exercise.STRING_SKIPPING -> {
        val strings = notes.groupBy { it.string }.values.toList()
        strings.windowed(3).flatMap { it[0] + it[2] }
    }
    else -> notes
}

private val RHYTHMS = listOf(
    listOf(1.0), listOf(0.5, 0.5), listOf(0.5, 0.5), listOf(0.5, 0.25, 0.25), listOf(0.25, 0.25, 0.5),
)

/** A random two-bar melody that moves by small steps and resolves on the root. */
private fun phrase(key: Key, positions: List<List<FretNote>>, random: Random): Score {
    val notes = positions.random(random)
    val roots = notes.indices.filter { notes[it].midi.mod(12) == key.rootPitchClass }
    var index = roots.random(random)
    var beat = 0.0
    val result = mutableListOf<TabNote>()
    repeat(2 * BEATS_PER_BAR - 1) {
        for (length in RHYTHMS.random(random)) {
            result += TabNote(notes[index], beat)
            beat += length
            val step = listOf(-2, -1, -1, 1, 1, 2).random(random)
            index = if (index + step in notes.indices) index + step else index - step
        }
    }
    result += TabNote(notes[roots.minBy { abs(it - index) }], beat)
    return Score(result)
}
