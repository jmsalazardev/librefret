package org.librefret.app.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.librefret.app.R
import org.librefret.app.music.Exercise
import org.librefret.app.music.Key
import org.librefret.app.music.Scale
import org.librefret.app.music.Tuning

@get:StringRes
val Scale.title get() = when (this) {
    Scale.MINOR_PENTATONIC -> R.string.minor_pentatonic
    Scale.MAJOR_PENTATONIC -> R.string.major_pentatonic
    Scale.MINOR_BLUES -> R.string.minor_blues
    Scale.MAJOR_BLUES -> R.string.major_blues
    Scale.MAJOR -> R.string.major
    Scale.NATURAL_MINOR -> R.string.natural_minor
    Scale.DORIAN -> R.string.dorian
    Scale.PHRYGIAN -> R.string.phrygian
    Scale.LYDIAN -> R.string.lydian
    Scale.MIXOLYDIAN -> R.string.mixolydian
    Scale.LOCRIAN -> R.string.locrian
    Scale.HARMONIC_MINOR -> R.string.harmonic_minor
    Scale.MELODIC_MINOR -> R.string.melodic_minor
}

@get:StringRes
val Exercise.title get() = when (this) {
    Exercise.UP_DOWN -> R.string.up_down
    Exercise.GROUPS_OF_3 -> R.string.groups_of_3
    Exercise.GROUPS_OF_4 -> R.string.groups_of_4
    Exercise.THIRDS -> R.string.thirds
    Exercise.LEGATO -> R.string.legato
    Exercise.STRING_SKIPPING -> R.string.string_skipping
    Exercise.PHRASE -> R.string.phrase
}

@get:StringRes
val Tuning.title get() = when (this) {
    Tuning.STANDARD -> R.string.tuning_standard
    Tuning.HALF_STEP_DOWN -> R.string.tuning_half_step_down
    Tuning.DROP_D -> R.string.tuning_drop_d
    Tuning.DROP_C -> R.string.tuning_drop_c
    Tuning.DADGAD -> R.string.tuning_dadgad
    Tuning.OPEN_G -> R.string.tuning_open_g
    Tuning.OPEN_D -> R.string.tuning_open_d
}

val INTERVAL_TITLES = listOf(
    R.string.interval_1, R.string.interval_2, R.string.interval_3, R.string.interval_4, R.string.interval_5, R.string.interval_6,
    R.string.interval_7, R.string.interval_8, R.string.interval_9, R.string.interval_10, R.string.interval_11, R.string.interval_12,
)

@Composable
fun Key.title(solfege: Boolean) = stringResource(R.string.key_title, root.text(solfege), stringResource(scale.title))

/** The low and high strings often share a name: the high one goes in lower case. */
fun Tuning.names(solfege: Boolean) = List(6) { string ->
    stringName(string, solfege).let { if (string == 5) it.replaceFirstChar(Char::lowercase) else it }
}
