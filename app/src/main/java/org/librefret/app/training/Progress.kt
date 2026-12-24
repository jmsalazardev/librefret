package org.librefret.app.training

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.librefret.app.music.Exercise
import org.librefret.app.music.Scale
import java.time.LocalDate

/** Practice time by day. A day counts for the streak once it has [GOAL_SECONDS]. Days are epoch days. */
data class PracticeLog(
    val day: Long = 0,
    val today: Double = 0.0,
    val total: Double = 0.0,
    val lastGoal: Long = 0,
    private val run: Int = 0,
) {
    fun add(seconds: Double, now: Long): PracticeLog {
        val sum = (if (now == day) today else 0.0) + seconds
        val log = copy(day = now, today = sum, total = total + seconds)
        if (sum < GOAL_SECONDS || lastGoal == now) return log
        return log.copy(lastGoal = now, run = if (lastGoal == now - 1) run + 1 else 1)
    }

    fun secondsOn(now: Long) = if (now == day) today else 0.0

    /** Still alive until a whole day goes by without practice. */
    fun streak(now: Long) = if (lastGoal >= now - 1) run else 0

    fun encode() = listOf(day, today, total, lastGoal, run).joinToString(" ")

    companion object {
        const val GOAL_SECONDS = 60

        fun decode(text: String?): PracticeLog {
            val parts = text?.split(" ")?.takeIf { it.size == 5 } ?: return PracticeLog()
            return PracticeLog(parts[0].toLong(), parts[1].toDouble(), parts[2].toDouble(), parts[3].toLong(), parts[4].toInt())
        }
    }
}

/** What the player has achieved, kept on the phone. */
class Progress(private val preferences: SharedPreferences) {
    var log by mutableStateOf(PracticeLog.decode(preferences.getString("log", null)))
        private set
    private val records = mutableStateMapOf<String, Int>().apply {
        for ((name, value) in preferences.all) if (value is Int) put(name, value)
    }
    private val pillars = mutableStateMapOf<Pillar, Float>().apply {
        for (pillar in Pillar.entries) put(pillar, preferences.getFloat(pillarKey(pillar), 0f))
    }
    private var unsaved = 0.0
    private var unsavedPillar: Pillar? = null

    val today: Long get() = LocalDate.now().toEpochDay()

    /** How many sessions have been done, and so which one comes next. */
    var nextSession: Int
        get() = record(SESSION)
        set(value) {
            records[SESSION] = value
            preferences.edit { putInt(SESSION, value) }
        }

    fun secondsOf(pillar: Pillar): Float = pillars[pillar] ?: 0f

    /** Inside a session the time also counts for a [pillar]. */
    fun practiced(seconds: Double, pillar: Pillar? = null) {
        if (pillar != unsavedPillar) flush()
        unsavedPillar = pillar
        unsaved += seconds
        // Often enough to look alive, without a write on every frame.
        if (unsaved >= 1) flush()
    }

    fun flush() {
        if (unsaved == 0.0) return
        log = log.add(unsaved, today)
        val pillar = unsavedPillar
        if (pillar != null) pillars[pillar] = secondsOf(pillar) + unsaved.toFloat()
        unsaved = 0.0
        preferences.edit {
            putString("log", log.encode())
            if (pillar != null) putFloat(pillarKey(pillar), secondsOf(pillar))
        }
    }

    fun record(name: String): Int = records[name] ?: 0

    fun achieve(name: String, value: Int) {
        if (value <= record(name)) return
        records[name] = value
        preferences.edit { putInt(name, value) }
    }

    companion object {
        const val NOTES = "notes"
        const val EAR = "ear"
        private const val SESSION = "session"
        private fun pillarKey(pillar: Pillar) = "pillar:${pillar.name}"
        fun tempo(scale: Scale, exercise: Exercise) = "tempo:${scale.name}:${exercise.name}"
    }
}
