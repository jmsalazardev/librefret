package org.librefret.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.librefret.app.music.Exercise
import org.librefret.app.music.Scale
import org.librefret.app.music.Tuning
import org.librefret.app.training.*
import kotlin.random.Random

class TrainingTest {
    @Test fun noteQuiz() {
        val random = Random(1)
        var quiz = NoteQuiz.start(Tuning.STANDARD, random)
        repeat(200) {
            val before = quiz
            assertTrue(before.target.fret in 0..NoteQuiz.LAST_FRET)
            quiz = quiz.answer(before.target, Tuning.STANDARD, random)
            assertEquals(before.score + 1, quiz.score)
            assertNotEquals(before.target.midi, quiz.target.midi)
        }
        val target = quiz.target
        val wrong = quiz.answer(Tuning.STANDARD.note(target.string, target.fret + 12), Tuning.STANDARD, random)
        assertEquals(0, wrong.streak)
        assertEquals(200, wrong.score)
        assertEquals(target, wrong.target)
        assertEquals(wrong, wrong.hear(target.midi + 12, Tuning.STANDARD, random))
        assertEquals(201, wrong.hear(target.midi, Tuning.STANDARD, random).score)
    }

    @Test fun earQuiz() {
        val random = Random(1)
        for (level in EarLevel.entries) for (mode in EarMode.entries) {
            var quiz = EarQuiz.start(level, mode, random)
            repeat(30) {
                assertTrue(quiz.interval in level.intervals)
                quiz = quiz.answer(quiz.interval).answer(-1).next(random)
            }
            assertEquals(30, quiz.right)
            assertEquals(30, quiz.streak)
            assertEquals(0, quiz.answer(-1).streak)
            assertEquals(31, quiz.answer(-1).total)
        }
    }

    @Test fun sessions() {
        assertEquals(Pillar.entries.toSet(), SESSIONS.flatten().map { it.pillar }.toSet())
        assertEquals(Task.entries, SESSIONS.flatten().sorted())
        for (short in listOf(true, false)) for (number in 0..9) {
            var run = SessionRun(number, short)
            assertEquals(number / 4, run.goal)
            for ((step, minutes) in sessionMinutes(short).withIndex()) {
                assertEquals(SESSIONS[number % 4][step], run.task)
                assertEquals(run.copy(paused = true), run.copy(paused = true).tick(10.0))
                repeat(minutes * 60 - 1) { run = run.tick(1.0) }
                assertTrue(run.running)
                run = run.tick(1.5)
                assertTrue(run.timeUp)
                assertEquals(0.0, run.left, 0.0)
                assertEquals(run, run.tick(1.0))
                run = run.next() ?: break
            }
            assertEquals(2, run.step)
        }
    }

    @Test fun sessionsKeepTheKeyAndTheInstrument() {
        val own = Settings(bpm = 133, speedUp = 5, metronome = false, exercise = Exercise.THIRDS)
        for (task in Task.entries) {
            val changed = task.setup(own).copy(root = 2, scale = Scale.DORIAN, leftHanded = true)
            assertEquals(own.copy(root = 2, scale = Scale.DORIAN, leftHanded = true), changed.withPractice(own))
        }
    }

    @Test fun streaks() {
        var log = PracticeLog().add(59.0, 100)
        assertEquals(0, log.streak(100))
        log = log.add(1.0, 100).add(500.0, 100)
        assertEquals(1, log.streak(100))
        assertEquals(1, log.streak(101))
        assertEquals(0, log.streak(102))
        assertEquals(0.0, log.secondsOn(101), 0.0)
        log = log.add(60.0, 101)
        assertEquals(2, log.streak(101))
        assertEquals(1, log.add(60.0, 103).streak(103))
        assertEquals(620.0, log.total, 0.0)
        assertEquals(log, PracticeLog.decode(log.encode()))
    }
}
