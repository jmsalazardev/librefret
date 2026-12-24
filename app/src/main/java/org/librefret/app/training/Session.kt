package org.librefret.app.training

import org.librefret.app.Section
import org.librefret.app.Settings
import org.librefret.app.music.Exercise

/** What a guitarist has to work on. Neglecting one of them is what leaves gaps. */
enum class Pillar { RHYTHM, TECHNIQUE, TONE, FRETBOARD, EAR, REPERTOIRE }

/**
 * Something to practise for a while: the [section] where it happens and how to set it up.
 * What the app cannot do, like playing a song, is only explained, and opens the training section.
 */
enum class Task(
    val pillar: Pillar,
    val section: Section = Section.TRAINING,
    val setup: Settings.() -> Settings = { this },
) {
    SUBDIVISION(Pillar.RHYTHM, Section.PRACTICE, { drill(Exercise.UP_DOWN, 2, 60).copy(guitar = false) }),
    MUTING(Pillar.RHYTHM, Section.PRACTICE, { drill(Exercise.UP_DOWN, 2, 80).copy(guitar = false) }),
    PICKING(Pillar.TECHNIQUE, Section.PRACTICE, { drill(Exercise.GROUPS_OF_4, 2, 60).copy(speedUp = 2) }),
    BENDS(Pillar.TECHNIQUE, Section.PRACTICE, { drill(Exercise.UP_DOWN, 1, 60).copy(guitar = false) }),
    WARM_UP(Pillar.TECHNIQUE, Section.PRACTICE, { drill(Exercise.UP_DOWN, 1, 60) }),
    TONE(Pillar.TONE),
    NECK(Pillar.FRETBOARD),
    EAR(Pillar.EAR),
    SONG(Pillar.REPERTOIRE),
    HARD_PART(Pillar.REPERTOIRE),
    IMPROVISE(Pillar.REPERTOIRE, Section.CHORDS, { copy(bpm = 80) }),
    FREE(Pillar.REPERTOIRE),
}

private fun Settings.drill(exercise: Exercise, notesPerBeat: Int, bpm: Int) =
    copy(exercise = exercise, notesPerBeat = notesPerBeat, bpm = bpm, speedUp = 0, metronome = true, loop = true)

/** They go in turns, not by weekday: missing a day skips nothing. */
val SESSIONS = listOf(
    listOf(Task.SUBDIVISION, Task.PICKING, Task.SONG),
    listOf(Task.MUTING, Task.NECK, Task.IMPROVISE),
    listOf(Task.BENDS, Task.TONE, Task.HARD_PART),
    listOf(Task.WARM_UP, Task.EAR, Task.FREE),
)

/** Minutes for each task of a session. */
fun sessionMinutes(short: Boolean) = if (short) listOf(5, 5, 5) else listOf(10, 15, 10)

/** A session under way. [number] counts every session so far, so each round can bring other goals. */
data class SessionRun(
    val number: Int,
    val short: Boolean,
    val step: Int = 0,
    val goal: Int = number / SESSIONS.size,
    val elapsed: Double = 0.0,
    val paused: Boolean = false,
) {
    val tasks get() = SESSIONS[number % SESSIONS.size]
    val task get() = tasks[step]
    val left get() = (sessionMinutes(short)[step] * 60 - elapsed).coerceAtLeast(0.0)
    val timeUp get() = left == 0.0
    val running get() = !paused && !timeUp

    fun tick(seconds: Double) = if (running) copy(elapsed = elapsed + seconds) else this

    /** The next task, or null if this was the last one. */
    fun next() = if (step == tasks.lastIndex) null else SessionRun(number, short, step + 1)
}
