package org.librefret.app.training

import org.librefret.app.music.FretNote
import org.librefret.app.music.Tuning
import kotlin.random.Random

/** Finding a note on one string, up to the 11th fret: there is exactly one right answer. */
data class NoteQuiz(val target: FretNote, val score: Int = 0, val streak: Int = 0, val wrong: FretNote? = null) {
    fun answer(note: FretNote, tuning: Tuning, random: Random = Random): NoteQuiz =
        if (note.midi == target.midi && note.string == target.string) correct(tuning, random)
        else copy(streak = 0, wrong = note)

    /** With a real guitar only the pitch can be heard, not the string. */
    fun hear(midi: Int, tuning: Tuning, random: Random = Random): NoteQuiz =
        if (midi == target.midi) correct(tuning, random) else this

    private fun correct(tuning: Tuning, random: Random) =
        NoteQuiz(next(tuning, random, target), score + 1, streak + 1)

    companion object {
        const val LAST_FRET = 11
        const val SECONDS = 60

        fun start(tuning: Tuning, random: Random = Random) = NoteQuiz(next(tuning, random, null))

        private fun next(tuning: Tuning, random: Random, previous: FretNote?): FretNote {
            while (true) {
                val note = tuning.note(random.nextInt(6), random.nextInt(LAST_FRET + 1))
                // A different pitch too, or a guitar still ringing would answer by itself.
                if (note.midi != previous?.midi) return note
            }
        }
    }
}

enum class EarMode { ASCENDING, DESCENDING, TOGETHER }

/** Intervals in semitones, from the ones that sound most distinct to all of them. */
enum class EarLevel(val intervals: List<Int>) {
    EASY(listOf(4, 7, 12)),
    MEDIUM(listOf(3, 4, 5, 7, 12)),
    HARD(listOf(2, 3, 4, 5, 7, 9, 10, 12)),
    ALL((1..12).toList()),
}

data class EarQuiz(
    val level: EarLevel,
    val mode: EarMode,
    val low: Int,
    val interval: Int,
    val right: Int = 0,
    val total: Int = 0,
    val streak: Int = 0,
    val answer: Int? = null,
) {
    /** The two notes in the order they sound. */
    val notes get() = listOf(low, low + interval).let { if (mode == EarMode.DESCENDING) it.reversed() else it }

    /** Only the first answer counts. */
    fun answer(semitones: Int): EarQuiz {
        if (answer != null) return this
        val correct = semitones == interval
        return copy(
            answer = semitones, right = right + if (correct) 1 else 0, total = total + 1,
            streak = if (correct) streak + 1 else 0,
        )
    }

    fun next(random: Random = Random) =
        copy(low = LOW.random(random), interval = level.intervals.random(random), answer = null)

    companion object {
        private val LOW = 45..60

        fun start(level: EarLevel, mode: EarMode, random: Random = Random) = EarQuiz(level, mode, 0, 0).next(random)

    }
}
