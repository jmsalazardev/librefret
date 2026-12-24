package org.librefret.app.music

const val LAST_FRET = 22

/** [midi] comes from the tuning, so that a note keeps its pitch wherever it goes. */
data class FretNote(val string: Int, val fret: Int, val midi: Int)

/** Open strings, lowest first (string index 0). */
enum class Tuning(vararg strings: Int) {
    STANDARD(40, 45, 50, 55, 59, 64),
    HALF_STEP_DOWN(39, 44, 49, 54, 58, 63),
    DROP_D(38, 45, 50, 55, 59, 64),
    DROP_C(36, 43, 48, 53, 57, 62),
    DADGAD(38, 45, 50, 55, 57, 62),
    OPEN_G(38, 43, 50, 55, 59, 62),
    OPEN_D(38, 45, 50, 54, 57, 62);

    val strings: List<Int> = strings.toList()

    fun note(string: Int, fret: Int) = FretNote(string, fret, strings[string] + fret)
    fun stringName(string: Int, solfege: Boolean): String {
        if (this != HALF_STEP_DOWN) return pitchName(strings[string], solfege)
        // Named after the usual strings, all with a flat.
        val usual = spellRoot(STANDARD.strings[string] % 12, emptyList())
        return NoteName(usual.letter, -1).text(solfege)
    }

    /** CAGED only means something when the strings keep their usual distances. */
    val hasStandardIntervals get() = strings.zipWithNext { a, b -> b - a } == listOf(5, 5, 5, 4, 5)
}

/** Name of a pitch outside of any key. */
fun pitchName(midi: Int, solfege: Boolean) = spellRoot(midi.mod(12), emptyList()).text(solfege)

/** A place on the neck to play a scale. [low] is the fret where the index finger rests. */
class Position(val label: String, val low: Int, val notes: List<FretNote>) {
    /** Frets worth showing: the position and a little around it. */
    val frets: IntRange get() {
        val last = maxOf(low + 5, notes.maxOf { it.fret } + 1).coerceIn(6, LAST_FRET)
        return (low - 1).coerceIn(0, last - 6)..last
    }
}

/** CAGED shapes. Offsets go from the root on the low E string to the lowest fret of the position. */
enum class Shape(private val majorOffset: Int, private val minorOffset: Int) {
    C(4, 4), A(6, 7), G(9, 9), E(-1, 0), D(1, 2);

    /**
     * Each string covers the frets up to where the next one takes over. With the usual distances
     * between strings, the position has every scale note exactly once.
     */
    fun position(key: Key, tuning: Tuning): Position {
        // Measured from the A string, which is the one most tunings leave alone.
        val rootFret = (key.rootPitchClass - (tuning.strings[1] - 5)).mod(12)
        val low = (rootFret + if (key.scale.isMajor) majorOffset else minorOffset).mod(12)
        val notes = tuning.strings.indices.flatMap { string ->
            val width = if (string < 5) minOf(5, tuning.strings[string + 1] - tuning.strings[string]) else 5
            (low until low + width).map { tuning.note(string, it) }
        }.filter { key.degreeOf(it.midi) != null }
        return Position(name, low, notes)
    }
}

/** The five CAGED positions. In other tunings the letters mean nothing, so they are numbered up the neck. */
fun cagedPositions(key: Key, tuning: Tuning): List<Position> {
    val positions = Shape.entries.map { it.position(key, tuning) }
    if (tuning.hasStandardIntervals) return positions
    return positions.sortedBy { it.low }.mapIndexed { i, it -> Position("${i + 1}", it.low, it.notes) }
}

/** One position per degree, with three notes on every string. Only for seven-note scales. */
fun threePerStringPositions(key: Key, tuning: Tuning): List<Position> = key.scale.degrees.mapIndexed { index, degree ->
    val open = tuning.strings[0]
    var midi = open + (key.rootPitchClass + degree.semitones - open).mod(12)
    var notes = List(18) { i ->
        while (key.degreeOf(midi) == null) midi++
        tuning.note(i / 3, midi - tuning.strings[i / 3]).also { midi++ }
    }
    if (notes.any { it.fret < 0 }) notes = notes.map { tuning.note(it.string, it.fret + 12) }
    Position("${index + 1}", notes.minOf { it.fret }, notes)
}
