package org.librefret.app

import android.content.SharedPreferences
import androidx.core.content.edit
import org.librefret.app.music.Exercise
import org.librefret.app.music.Groove
import org.librefret.app.music.Scale
import org.librefret.app.music.Shape
import org.librefret.app.music.Tuning
import org.librefret.app.training.EarLevel
import org.librefret.app.training.EarMode

val BPM_RANGE = 40..240
val METRONOME_BEATS = listOf(2, 3, 4, 5, 6)

data class Settings(
    // The key is shared by every section.
    val root: Int = 9,
    val scale: Scale = Scale.MINOR_PENTATONIC,

    // Practice.
    val threePerString: Boolean = false,
    /** Null shows the whole neck. */
    val position: Int? = Shape.E.ordinal,
    val exercise: Exercise = Exercise.UP_DOWN,
    val notesPerBeat: Int = 2,
    val seed: Int = 1,
    val bpm: Int = 80,
    /** BPM added every time the loop starts over. */
    val speedUp: Int = 0,
    val metronome: Boolean = true,
    val guitar: Boolean = true,
    val loop: Boolean = true,
    val intervals: Boolean = false,

    // Chords.
    val sevenths: Boolean = false,
    val majorProgression: Int = 0,
    val minorProgression: Int = 0,
    val groove: Groove = Groove.ROCK,

    /** Beats per bar of the metronome on its own. */
    val metronomeBeats: Int = 4,

    // Training.
    val earLevel: EarLevel = EarLevel.EASY,
    val earMode: EarMode = EarMode.ASCENDING,
    val shortSession: Boolean = false,

    // The instrument and the app.
    val tuning: Tuning = Tuning.STANDARD,
    val leftHanded: Boolean = false,
    val solfege: Boolean = false,
    val effects: Boolean = true,
) {
    /** These settings with the exercise, and the way to play it, of [other]. The key and the instrument stay. */
    fun withPractice(other: Settings) = copy(
        exercise = other.exercise, notesPerBeat = other.notesPerBeat, bpm = other.bpm, speedUp = other.speedUp,
        metronome = other.metronome, guitar = other.guitar, loop = other.loop, intervals = other.intervals,
    )
}

private inline fun <reified T : Enum<T>> SharedPreferences.enum(name: String, default: T): T =
    enumValues<T>().find { it.name == getString(name, null) } ?: default

/** Version 0.1 stored the name of the CAGED shape, or nothing for the whole neck. */
private fun SharedPreferences.position(default: Int?): Int? {
    if (contains("position")) return getInt("position", -1).takeIf { it >= 0 }
    val shape = getString("shape", null) ?: return default
    return Shape.entries.find { it.name == shape }?.ordinal
}

fun SharedPreferences.load() = Settings().let { d ->
    Settings(
        root = getInt("root", d.root).mod(12),
        scale = enum("scale", d.scale),
        threePerString = getBoolean("threePerString", d.threePerString),
        position = position(d.position),
        exercise = enum("exercise", d.exercise),
        notesPerBeat = getInt("notesPerBeat", d.notesPerBeat).coerceIn(1, 4),
        seed = getInt("seed", d.seed),
        bpm = getInt("bpm", d.bpm).coerceIn(BPM_RANGE),
        speedUp = getInt("speedUp", d.speedUp).coerceIn(0, 10),
        metronome = getBoolean("metronome", d.metronome),
        guitar = getBoolean("guitar", d.guitar),
        loop = getBoolean("loop", d.loop),
        intervals = getBoolean("intervals", d.intervals),
        sevenths = getBoolean("sevenths", d.sevenths),
        majorProgression = getInt("majorProgression", d.majorProgression),
        minorProgression = getInt("minorProgression", d.minorProgression),
        groove = enum("groove", d.groove),
        metronomeBeats = getInt("metronomeBeats", d.metronomeBeats).takeIf { it in METRONOME_BEATS } ?: d.metronomeBeats,
        earLevel = enum("earLevel", d.earLevel),
        earMode = enum("earMode", d.earMode),
        shortSession = getBoolean("shortSession", d.shortSession),
        tuning = enum("tuning", d.tuning),
        leftHanded = getBoolean("leftHanded", d.leftHanded),
        solfege = getBoolean("solfege", d.solfege),
        effects = getBoolean("effects", d.effects),
    )
}

fun SharedPreferences.save(s: Settings) = edit {
    putInt("root", s.root)
    putString("scale", s.scale.name)
    putBoolean("threePerString", s.threePerString)
    putInt("position", s.position ?: -1)
    putString("exercise", s.exercise.name)
    putInt("notesPerBeat", s.notesPerBeat)
    putInt("seed", s.seed)
    putInt("bpm", s.bpm)
    putInt("speedUp", s.speedUp)
    putBoolean("metronome", s.metronome)
    putBoolean("guitar", s.guitar)
    putBoolean("loop", s.loop)
    putBoolean("intervals", s.intervals)
    putBoolean("sevenths", s.sevenths)
    putInt("majorProgression", s.majorProgression)
    putInt("minorProgression", s.minorProgression)
    putString("groove", s.groove.name)
    putInt("metronomeBeats", s.metronomeBeats)
    putString("earLevel", s.earLevel.name)
    putString("earMode", s.earMode.name)
    putBoolean("shortSession", s.shortSession)
    putString("tuning", s.tuning.name)
    putBoolean("leftHanded", s.leftHanded)
    putBoolean("solfege", s.solfege)
    putBoolean("effects", s.effects)
}
