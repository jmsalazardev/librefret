package org.librefret.app.music

enum class ChordQuality(val symbol: String, formula: String) {
    MAJOR("", "1 3 5"),
    MINOR("m", "1 b3 5"),
    DOMINANT_7("7", "1 3 5 b7"),
    MAJOR_7("maj7", "1 3 5 7"),
    MINOR_7("m7", "1 b3 5 b7"),
    POWER("5", "1 5"),
    SUS_2("sus2", "1 2 5"),
    SUS_4("sus4", "1 4 5"),
    ADD_9("add9", "1 3 5 9"),
    SIXTH("6", "1 3 5 6"),
    MINOR_6("m6", "1 b3 5 6"),
    NINTH("9", "1 3 5 b7 9"),
    DIMINISHED("°", "1 b3 b5"),
    HALF_DIMINISHED("ø7", "1 b3 b5 b7"),
    DIMINISHED_7("°7", "1 b3 b5 bb7"),
    AUGMENTED("+", "1 3 #5");

    val degrees = parseDegrees(formula)
    val isMinor = degrees[1] == Degree(3, -1)
}

data class Chord(val root: NoteName, val quality: ChordQuality) {
    fun name(solfege: Boolean) = root.text(solfege) + quality.symbol
    val pitchClasses get() = quality.degrees.map { (root.pitchClass + it.semitones).mod(12) }
    fun notes(solfege: Boolean) = quality.degrees.map { spell(root, it).text(solfege) }

    companion object {
        fun of(pitchClass: Int, quality: ChordQuality) = Chord(spellRoot(pitchClass, quality.degrees), quality)
    }
}

/** A chord by its place in the key, as in "ii" or "V7". */
data class ChordStep(val degree: Degree, val quality: ChordQuality) {
    fun chord(key: Key) = Chord(spell(key.root, degree), quality)

    val roman: String get() {
        val numeral = listOf("I", "II", "III", "IV", "V", "VI", "VII")[degree.number - 1]
        return if (quality.isMinor) numeral.lowercase() + quality.symbol.removePrefix("m") else numeral + quality.symbol
    }
}

/** The chords built on each note of a seven-note key by stacking thirds. */
fun diatonicChords(key: Key, sevenths: Boolean): List<ChordStep> {
    val degrees = key.scale.degrees
    val size = if (sevenths) 4 else 3
    return degrees.mapIndexed { i, degree ->
        val intervals = List(size) { (degrees[(i + 2 * it) % 7].semitones - degree.semitones).mod(12) }
        ChordStep(degree, ChordQuality.entries.first { q -> q.degrees.map { it.semitones.mod(12) } == intervals })
    }
}

/** A way to play a chord: the fret of each string, lowest first, or null if it stays silent. */
data class Voicing(val frets: List<Int?>) {
    val lowest get() = frets.filterNotNull().filter { it > 0 }.minOrNull() ?: 0
    val highest get() = frets.filterNotNull().max()

    /** Strings pressed with one finger laid flat, if that is possible and useful. */
    val barre: IntRange? get() {
        val strings = frets.indices.filter { frets[it] == lowest }
        if (lowest == 0 || strings.size < 2) return null
        val range = strings.first()..strings.last()
        return range.takeIf { it.all { string -> (frets[string] ?: 0) >= lowest } }
    }

    val fingers get() = frets.count { (it ?: 0) > 0 } - (barre?.let { range -> range.count { frets[it] == lowest } - 1 } ?: 0)

    fun notes(tuning: Tuning) = frets.mapIndexedNotNull { string, fret -> fret?.let { tuning.note(string, it) } }

    /** Lower is easier and fuller. */
    internal val cost get() = lowest * 0.4 + fingers * 0.5 + frets.count { it == null } * 0.6 +
        // Open strings help near the nut, and are awkward to leave free further up.
        frets.count { it == 0 } * (if (highest <= 3) -0.5 else 0.5) + (highest - lowest) * 0.1 +
        // Four separate fingers over four frets is a stretch few hands enjoy.
        if (fingers == 4 && barre == null && highest - lowest == 3) 1.5 else 0.0
}

/** The best way to play the chord in each area of the neck, from the nut up. The root is always the bass. */
fun voicings(chord: Chord, tuning: Tuning): List<Voicing> {
    val tones = chord.pitchClasses
    val root = tones[0]
    val power = chord.quality == ChordQuality.POWER
    // In chords of four or more notes the fifth adds little, and guitarists often drop it.
    val required = if (tones.size > 3) tones.filterIndexed { i, _ -> chord.quality.degrees[i] != Degree(5, 0) } else tones

    val found = mutableSetOf<Voicing>()
    for (window in 1..12) {
        val options = tuning.strings.map { open ->
            (listOf(0).filter { window == 1 } + (window..window + 3)).filter { (open + it).mod(12) in tones }
        }
        for (bass in 0..2) {
            val last = if (power) bass + 2 else 5
            fun extend(frets: List<Int?>) {
                val string = frets.size
                if (string > last) {
                    val voicing = Voicing(frets + List(5 - last) { null })
                    val sounding = voicing.notes(tuning).map { it.midi.mod(12) }
                    if (sounding.containsAll(required) && voicing.fingers <= 4) found += voicing
                    return
                }
                for (fret in options[string]) {
                    if (string == bass && (tuning.strings[string] + fret).mod(12) != root) continue
                    extend(frets + fret)
                }
            }
            extend(List(bass) { null })
        }
    }
    return found.groupBy { if (0 in it.frets) 0 else it.lowest }
        .toSortedMap().values.map { group -> group.minBy { it.cost } }
        // Neighbouring areas often repeat the same idea with a worse fingering.
        .fold(mutableListOf<Voicing>()) { kept, next ->
            val previous = kept.lastOrNull()
            if (previous == null || next.lowest - previous.lowest >= 2) kept += next
            else if (next.cost + 0.4 < previous.cost) kept[kept.lastIndex] = next
            kept
        }
}

class Progression(val minor: Boolean, steps: String) {
    val steps: List<ChordStep> = steps.split(" ").map { token ->
        val (degree, symbol) = token.split(":").let { it[0] to it.getOrElse(1) { "" } }
        ChordStep(parseDegrees(degree).single(), ChordQuality.entries.first { it.symbol == symbol })
    }
    val isBlues get() = steps.size == 12
    val title get() = steps.joinToString(" – ") { it.roman }
}

val PROGRESSIONS = listOf(
    Progression(false, "1 5 6:m 4"),
    Progression(false, "1 4 5 5"),
    Progression(false, "1 6:m 4 5"),
    Progression(false, "2:m7 5:7 1:maj7 1:maj7"),
    Progression(false, "1 b7 4 1"),
    Progression(false, "1:7 4:7 1:7 1:7 4:7 4:7 1:7 1:7 5:7 4:7 1:7 5:7"),
    Progression(true, "1:m b6 b3 b7"),
    Progression(true, "1:m b7 b6 b7"),
    Progression(true, "1:m 4:m 5:m 1:m"),
    Progression(true, "1:m b7 b6 5"),
    Progression(true, "2:ø7 5:7 1:m7 1:m7"),
    Progression(true, "1:m7 4:m7 1:m7 1:m7 4:m7 4:m7 1:m7 1:m7 5:m7 4:m7 1:m7 5:m7"),
)

enum class Drum { KICK, SNARE, HAT }

/** One bar of accompaniment. Times are in beats. */
enum class Groove(val strums: List<Double>, private val kick: List<Double>, private val snare: List<Double>, private val hat: List<Double>) {
    ROCK(listOf(0.0, 1.5, 2.0, 3.0, 3.5), listOf(0.0, 2.0, 2.5), listOf(1.0, 3.0), List(8) { it / 2.0 }),
    BALLAD(listOf(0.0, 2.0, 3.0), listOf(0.0, 2.5), listOf(2.0), List(4) { it * 1.0 }),
    SHUFFLE(
        listOf(0.0, 1.0, 1.0 + 2 / 3.0, 2.0, 3.0, 3.0 + 2 / 3.0), listOf(0.0, 2.0), listOf(1.0, 3.0),
        List(4) { listOf(it * 1.0, it + 2 / 3.0) }.flatten(),
    );

    val drums: List<Pair<Double, Drum>> =
        (kick.map { it to Drum.KICK } + snare.map { it to Drum.SNARE } + hat.map { it to Drum.HAT }).sortedBy { it.first }
}

/** One bar per chord, with drums. */
fun buildProgression(key: Key, progression: Progression, groove: Groove, tuning: Tuning): Score {
    val chords = progression.steps.map { step -> voicings(step.chord(key), tuning).firstOrNull()?.notes(tuning).orEmpty() }
    return Score(
        notes = emptyList(),
        strums = chords.flatMapIndexed { bar, notes -> groove.strums.map { Strum(bar * BEATS_PER_BAR + it, notes) } },
        drums = chords.indices.flatMap { bar -> groove.drums.map { (at, drum) -> DrumHit(bar * BEATS_PER_BAR + at, drum) } },
        bars = chords.size,
    )
}
