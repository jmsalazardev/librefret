package org.librefret.app

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import org.librefret.app.audio.AudioEngine
import org.librefret.app.audio.Cue
import org.librefret.app.audio.Microphone
import org.librefret.app.audio.Pitch
import org.librefret.app.audio.meterPosition
import org.librefret.app.music.BEATS_PER_BAR
import org.librefret.app.music.Chord
import org.librefret.app.music.FretNote
import org.librefret.app.music.Key
import org.librefret.app.music.PROGRESSIONS
import org.librefret.app.music.Scale
import org.librefret.app.music.Score
import org.librefret.app.music.Voicing
import org.librefret.app.music.buildProgression
import org.librefret.app.music.buildScore
import org.librefret.app.music.cagedPositions
import org.librefret.app.music.threePerStringPositions
import org.librefret.app.music.voicings
import org.librefret.app.training.EarMode
import org.librefret.app.training.EarQuiz
import org.librefret.app.training.NoteQuiz
import org.librefret.app.training.Progress
import org.librefret.app.training.SessionRun
import kotlin.math.abs
import kotlin.random.Random

enum class Section {
    PRACTICE, CHORDS, TRAINING, MORE, TUNER, METRONOME, CIRCLE;

    /** Tools are opened from another section, and closing them goes back to it. */
    val isTool get() = this >= TUNER
}

/** A note that has just sounded, for the visual effects. */
class Hit(val note: FretNote, val nanos: Long)

const val HIT_NANOS = 900_000_000L

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val engine = AudioEngine()
    val progress = Progress(application.getSharedPreferences("progress", Context.MODE_PRIVATE))

    var section by mutableStateOf(Section.PRACTICE)
        private set
    private var openedFrom = Section.MORE
    var settings by mutableStateOf(preferences.load())
        private set
    var playing by mutableStateOf(false)
        private set
    /** Index of the note sounding now; null when stopped or during the count-in. */
    var current by mutableStateOf<Int?>(null)
        private set
    /** Position in the score in beats, negative during the count-in. Changes on every frame. */
    var beat by mutableDoubleStateOf(0.0)
        private set
    /** Whether the loop has started over, so notes of the previous round are still in view. */
    var looped by mutableStateOf(false)
        private set
    /** Time of the last display frame. */
    var frame by mutableLongStateOf(0L)
        private set
    val hits = mutableStateListOf<Hit>()
    private var lastCue: Cue? = null
    private var startingBpm: Int? = null

    val key by derivedStateOf { Key(settings.root, settings.scale) }

    /** Three notes per string needs seven of them, so shorter scales fall back to CAGED. */
    val threePerString by derivedStateOf { settings.threePerString && settings.scale.degrees.size == 7 }
    val positions by derivedStateOf {
        if (threePerString) threePerStringPositions(key, settings.tuning) else cagedPositions(key, settings.tuning)
    }
    val positionIndex by derivedStateOf { settings.position?.coerceAtMost(positions.lastIndex) }
    val exerciseScore by derivedStateOf {
        with(settings) { buildScore(key, positions, positionIndex, exercise, notesPerBeat, seed) }
    }

    val progressions by derivedStateOf { PROGRESSIONS.filter { it.minor != settings.scale.isMajor } }
    val progressionIndex by derivedStateOf {
        (if (settings.scale.isMajor) settings.majorProgression else settings.minorProgression).coerceIn(progressions.indices)
    }
    val progression by derivedStateOf { progressions[progressionIndex] }
    private val progressionScore by derivedStateOf {
        buildProgression(key.parent, progression, settings.groove, settings.tuning)
    }
    /** Which chord of the progression is sounding; null when stopped or during the count-in. */
    val currentBar by derivedStateOf {
        if (section == Section.CHORDS && playing && beat >= 0) (beat / BEATS_PER_BAR).toInt().coerceAtMost(progression.steps.lastIndex) else null
    }

    private val metronomeScore by derivedStateOf { Score(emptyList(), beatsPerBar = settings.metronomeBeats) }

    private val score get() = when (section) {
        Section.CHORDS -> progressionScore
        Section.METRONOME -> metronomeScore
        else -> exerciseScore
    }

    var noteQuiz by mutableStateOf<NoteQuiz?>(null)
        private set
    var earQuiz by mutableStateOf<EarQuiz?>(null)
        private set

    /** The guided session under way. Changes several times a second. */
    var session by mutableStateOf<SessionRun?>(null)
        private set
    val inSession by derivedStateOf { session != null }
    val sessionRunning by derivedStateOf { session?.running == true }
    /** The settings from before the session, which sets up each task its own way. */
    private var ownSettings: Settings? = null

    var listening by mutableStateOf(false)
        private set
    /** What the microphone hears; null for silence or noise. */
    var pitch by mutableStateOf<Pitch?>(null)
        private set
    /** How loud the microphone hears, from 0 to 1. */
    var heardLevel by mutableStateOf(0f)
        private set
    /** Whether a steady note was heard since the microphone opened: noise only gives stray ones. */
    var noteHeard by mutableStateOf(false)
        private set
    var microphoneFailed by mutableStateOf(false)
        private set
    private var steadyMidi = 0
    private var steadyFrames = 0
    private val main = Handler(Looper.getMainLooper())
    private val microphone = Microphone { heard, level -> main.post { onHeard(heard, level) } }

    init {
        configureEngine()
    }

    fun open(newSection: Section) {
        if (newSection == section) return
        stop()
        stopListening()
        noteQuiz = null
        if (newSection.isTool && !section.isTool) openedFrom = section
        section = newSection
        configureEngine()
    }

    fun back() = open(if (section.isTool) openedFrom else Section.PRACTICE)

    fun update(change: Settings.() -> Settings) {
        val oldScore = score
        settings = settings.change()
        configureEngine()
        if (score != oldScore) stop()
    }

    fun setBpm(value: Int) {
        startingBpm = null
        update { copy(bpm = value.coerceIn(BPM_RANGE)) }
    }

    fun newPhrase() = update { copy(seed = Random.nextInt()) }

    /** Moves to a major or minor key, keeping the kind of scale when it already fits. */
    fun chooseKey(root: Int, major: Boolean) = update {
        copy(root = root, scale = if (scale.isMajor == major) scale else if (major) Scale.MAJOR else Scale.NATURAL_MINOR)
    }

    fun togglePlay() {
        if (playing) return stop()
        engine.start(score)
        lastCue = null
        looped = false
        beat = -score.beatsPerBar.toDouble()
        startingBpm = settings.bpm.takeIf { settings.speedUp > 0 && section == Section.PRACTICE }
        playing = true
    }

    fun stop() {
        engine.stop()
        playing = false
        current = null
        beat = 0.0
        progress.flush()
        startingBpm?.let { setBpm(it) }
    }

    fun playNote(note: FretNote) {
        engine.playNote(note)
        hits += Hit(note, System.nanoTime())
    }

    fun strum(voicing: Voicing) = engine.playSequence(voicing.notes(settings.tuning).map { it.midi }, 0.018)

    fun strum(chord: Chord) {
        voicings(chord, settings.tuning).firstOrNull()?.let(::strum)
    }

    /** Called on every display frame while playing or while there are [hits] to animate. */
    fun onFrame(nanos: Long) {
        val elapsed = ((nanos - frame) / 1e9).coerceIn(0.0, 0.1)
        frame = nanos
        hits.removeAll { nanos - it.nanos > HIT_NANOS }
        if (!playing) return
        practiced(elapsed)

        val playback = engine.playback() ?: return
        val cue = playback.cue
        if (cue.index == Cue.END) {
            recordTempo()
            return stop()
        }
        if (cue != lastCue) {
            val restarted = cue.beat < (lastCue?.beat ?: cue.beat)
            lastCue = cue
            current = cue.index.takeIf { it >= 0 }
            current?.let { hits += Hit(score.notes[it].note, nanos) }
            if (restarted) onLoop()
        }
        // The audio clock jitters: advance at the tempo and drift towards it, unless far away.
        val beatsPerSecond = settings.bpm / 60.0
        val heard = cue.beat + playback.seconds * beatsPerSecond
        val expected = beat + elapsed * beatsPerSecond
        beat = if (abs(heard - expected) > 0.3) heard else expected + (heard - expected) * 0.1
    }

    private fun onLoop() {
        looped = true
        if (section != Section.PRACTICE) return
        recordTempo()
        if (settings.speedUp > 0) update { copy(bpm = (bpm + speedUp).coerceIn(BPM_RANGE)) }
    }

    private fun recordTempo() {
        if (section == Section.PRACTICE) progress.achieve(Progress.tempo(settings.scale, settings.exercise), settings.bpm)
    }

    /** The clock of a session already counts everything done while it runs. */
    private fun practiced(seconds: Double) {
        if (!sessionRunning) progress.practiced(seconds)
    }

    fun startSession() {
        stop()
        ownSettings = settings
        session = SessionRun(progress.nextSession, settings.shortSession)
        openTask()
    }

    private fun openTask() {
        val task = session?.task ?: return
        leaveTask()
        section = task.section
        settings = task.setup(settings)
        configureEngine()
    }

    /** Silences everything and undoes the setup of the task. */
    private fun leaveTask() {
        stop()
        stopListening()
        noteQuiz = null
        earQuiz = null
        ownSettings?.let { settings = settings.withPractice(it) }
    }

    /** Called while the session is running and on screen. */
    fun onSessionClock(seconds: Double) {
        val run = session ?: return
        if (!run.running) return
        progress.practiced(seconds, run.task.pillar)
        val ticked = run.tick(seconds)
        session = ticked
        // Nothing is interrupted: moving on is up to the player.
        if (ticked.timeUp) {
            progress.flush()
            engine.playSequence(listOf(76, 83), 0.2)
        }
    }

    fun pauseSession() {
        session = session?.let { it.copy(paused = !it.paused) }
    }

    fun nextGoal() {
        session = session?.let { it.copy(goal = it.goal + 1) }
    }

    fun nextTask() {
        val run = session ?: return
        val next = run.next()
        if (next == null) {
            progress.nextSession = run.number + 1
            return endSession()
        }
        session = next
        openTask()
    }

    fun endSession() {
        leaveTask()
        ownSettings = null
        session = null
        section = Section.TRAINING
        configureEngine()
    }

    fun startNoteQuiz() {
        noteQuiz = NoteQuiz.start(settings.tuning)
    }

    fun answerNote(note: FretNote) {
        val quiz = noteQuiz ?: return
        playNote(note)
        noteQuiz = quiz.answer(note, settings.tuning)
    }

    /** Ends the round after [seconds] and returns its score. */
    fun endNoteQuiz(seconds: Float): Int {
        val score = noteQuiz?.score ?: 0
        progress.achieve(Progress.NOTES, score)
        practiced(seconds.toDouble())
        progress.flush()
        noteQuiz = null
        stopListening()
        return score
    }

    fun startEarQuiz() {
        earQuiz = EarQuiz.start(settings.earLevel, settings.earMode)
        playInterval()
    }

    fun nextInterval() {
        earQuiz = earQuiz?.next()
        playInterval()
    }

    fun playInterval() {
        earQuiz?.let { engine.playSequence(it.notes, if (it.mode == EarMode.TOGETHER) 0.0 else 0.6) }
    }

    fun answerInterval(semitones: Int) {
        val quiz = earQuiz?.answer(semitones) ?: return
        earQuiz = quiz
        progress.achieve(Progress.EAR, quiz.streak)
        practiced(5.0)
    }

    fun closeEarQuiz() {
        earQuiz = null
        progress.flush()
    }

    fun startListening() {
        pitch = null
        heardLevel = 0f
        noteHeard = false
        steadyFrames = 0
        listening = microphone.start()
        microphoneFailed = !listening
    }

    fun stopListening() {
        microphone.stop()
        listening = false
        pitch = null
        heardLevel = 0f
    }

    private fun onHeard(heard: Pitch?, level: Double) {
        if (!listening) return
        pitch = heard
        // Rises at once and falls slowly, to be readable.
        heardLevel = maxOf(meterPosition(level), heardLevel - 0.04f)
        steadyFrames = if (heard != null && heard.midi == steadyMidi) steadyFrames + 1 else 0
        steadyMidi = heard?.midi ?: 0
        // Around a tenth of a second: longer than the noise of the pick, shorter than a fast note.
        if (steadyFrames == 3) {
            noteHeard = true
            noteQuiz = noteQuiz?.hear(steadyMidi, settings.tuning)
        }
    }

    /** The app is leaving the screen. */
    fun pause() {
        stop()
        stopListening()
        preferences.save(ownSettings?.let(settings::withPractice) ?: settings)
        progress.flush()
    }

    override fun onCleared() {
        engine.stop()
        microphone.stop()
    }

    private fun configureEngine() = with(settings) {
        val alone = section == Section.METRONOME
        engine.configure(bpm, metronome || alone, guitar, loop || alone || section == Section.CHORDS)
    }
}
