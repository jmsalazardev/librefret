package org.librefret.app.music

import kotlin.math.roundToInt

/** Works out the tempo from the times of the taps. After a long pause it starts over. */
class TapTempo {
    private val taps = ArrayDeque<Long>()

    /** Returns the BPM of the last taps, or null while there is only one. */
    fun tap(millis: Long): Int? {
        if (taps.isNotEmpty() && millis - taps.last() > LONGEST_GAP) taps.clear()
        taps += millis
        if (taps.size > REMEMBERED) taps.removeFirst()
        if (taps.size < 2 || taps.last() == taps.first()) return null
        return (60_000.0 * (taps.size - 1) / (taps.last() - taps.first())).roundToInt()
    }

    private companion object {
        const val LONGEST_GAP = 2000
        const val REMEMBERED = 6
    }
}
