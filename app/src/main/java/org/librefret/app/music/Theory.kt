package org.librefret.app.music

import kotlin.math.abs

private val NATURALS = intArrayOf(0, 2, 4, 5, 7, 9, 11)
private val LETTERS = listOf("C", "D", "E", "F", "G", "A", "B")
private val SOLFEGE = listOf("Do", "Re", "Mi", "Fa", "Sol", "La", "Si")

private fun accidentalText(n: Int) = if (n < 0) "♭".repeat(-n) else "♯".repeat(n)

/** A spelled note: [letter] is 0..6 from C, [accidental] is negative for flats. */
data class NoteName(val letter: Int, val accidental: Int) {
    val pitchClass get() = (NATURALS[letter] + accidental).mod(12)
    fun text(solfege: Boolean) = (if (solfege) SOLFEGE else LETTERS)[letter] + accidentalText(accidental)
}

/** A scale degree relative to the major scale, e.g. number 3, accidental -1 is a minor third. */
data class Degree(val number: Int, val accidental: Int) {
    val semitones get() = NATURALS[(number - 1) % 7] + 12 * ((number - 1) / 7) + accidental
    val label get() = accidentalText(accidental) + number
}

fun parseDegrees(formula: String) = formula.split(" ").map { token ->
    Degree(token.last().digitToInt(), token.count { it == '#' } - token.count { it == 'b' })
}

/** The degree above [root], spelled with the letter that corresponds to it. */
fun spell(root: NoteName, degree: Degree): NoteName {
    val letter = (root.letter + degree.number - 1).mod(7)
    val target = root.pitchClass + degree.semitones
    // Wrapped to -6..5 so the accidental is the nearest one.
    return NoteName(letter, (target - NATURALS[letter] + 6).mod(12) - 6)
}

/** The name for [pitchClass] that needs the fewest accidentals to write [degrees] above it. */
fun spellRoot(pitchClass: Int, degrees: List<Degree>): NoteName {
    val candidates = when (pitchClass) {
        1 -> listOf(NoteName(0, 1), NoteName(1, -1))
        // On a tie, D♯ minor: the relative of F♯ major.
        3 -> listOf(NoteName(2, -1), NoteName(1, 1)).let { if (degrees.size == 7) it.reversed() else it }
        6 -> listOf(NoteName(3, 1), NoteName(4, -1))
        8 -> listOf(NoteName(5, -1), NoteName(4, 1))
        10 -> listOf(NoteName(6, -1), NoteName(5, 1))
        else -> listOf(NoteName(NATURALS.indexOf(pitchClass), 0))
    }
    return candidates.minBy { root -> degrees.sumOf { abs(spell(root, it).accidental) } }
}

enum class Scale(formula: String) {
    MINOR_PENTATONIC("1 b3 4 5 b7"),
    MAJOR_PENTATONIC("1 2 3 5 6"),
    MINOR_BLUES("1 b3 4 b5 5 b7"),
    MAJOR_BLUES("1 2 b3 3 5 6"),
    MAJOR("1 2 3 4 5 6 7"),
    NATURAL_MINOR("1 2 b3 4 5 b6 b7"),
    DORIAN("1 2 b3 4 5 6 b7"),
    PHRYGIAN("1 b2 b3 4 5 b6 b7"),
    LYDIAN("1 2 3 #4 5 6 7"),
    MIXOLYDIAN("1 2 3 4 5 6 b7"),
    LOCRIAN("1 b2 b3 4 b5 b6 b7"),
    HARMONIC_MINOR("1 2 b3 4 5 b6 7"),
    MELODIC_MINOR("1 2 b3 4 5 6 7");

    val degrees: List<Degree> = parseDegrees(formula)

    /** Scales with a major third use the major chord shapes; the rest use the minor ones. */
    val isMajor = degrees.any { it.semitones == 4 }
}

/** A scale in a concrete key, with every note spelled correctly. */
class Key(val rootPitchClass: Int, val scale: Scale) {
    val root: NoteName = spellRoot(rootPitchClass, scale.degrees)
    private val byPitchClass = scale.degrees.associateBy { (rootPitchClass + it.semitones).mod(12) }

    fun degreeOf(midi: Int): Degree? = byPitchClass[midi.mod(12)]
    fun nameOf(degree: Degree) = spell(root, degree)

    /** The seven-note key this scale belongs to, for its chords and its place in the circle of fifths. */
    val parent: Key by lazy {
        val tonality = if (scale.isMajor) Scale.MAJOR else Scale.NATURAL_MINOR
        if (scale == tonality) this else Key(rootPitchClass, tonality)
    }

    /** Sharps in the key signature, or flats if negative. */
    val signature: Int get() = parent.scale.degrees.sumOf { parent.nameOf(it).accidental }

    /** The minor key with the same notes as this major one, or the other way round. */
    val relative: Key get() =
        if (scale.isMajor) Key((rootPitchClass + 9) % 12, Scale.NATURAL_MINOR) else Key((rootPitchClass + 3) % 12, Scale.MAJOR)
}
