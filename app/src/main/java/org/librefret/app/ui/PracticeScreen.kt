package org.librefret.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.librefret.app.AppViewModel
import org.librefret.app.R
import org.librefret.app.music.Exercise
import org.librefret.app.music.LAST_FRET
import org.librefret.app.music.pitchName
import org.librefret.app.training.Progress

@Composable
fun PracticeScreen(viewModel: AppViewModel, effects: Boolean) {
    val settings = viewModel.settings
    val key = viewModel.key
    val score = viewModel.exerciseScore
    val type = MaterialTheme.typography

    KeyHeader(viewModel)
    val layout = LocalWindowLayout.current
    Panel {
        NeckOfKey(viewModel, effects)
        if (!layout.short) Positions(viewModel)
    }

    Panes(layout.wide, firstWeight = 1.7f, first = {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Picker(
                    stringResource(R.string.exercise), stringResource(settings.exercise.title), Exercise.entries,
                    { stringResource(it.title) }, type.titleLarge, Ivory,
                ) { viewModel.update { copy(exercise = it) } }
                if (settings.exercise == Exercise.PHRASE) {
                    TextButton(viewModel::newPhrase) { Text(stringResource(R.string.new_phrase)) }
                }
                Spacer(Modifier.weight(1f))
                val record = viewModel.progress.record(Progress.tempo(settings.scale, settings.exercise))
                if (record > 0) {
                    Text(
                        stringResource(R.string.record, stringResource(R.string.bpm, record)),
                        Modifier.padding(end = 6.dp), style = type.bodyMedium, color = Muted,
                    )
                }
            }
            Highway(
                score, key.rootPitchClass, settings.tuning.names(settings.solfege), viewModel.playing, settings.loop,
                looped = { viewModel.looped },
                beat = { viewModel.beat },
                hits = { viewModel.hits },
                frame = { viewModel.frame },
                effects = effects,
            )
        }
    }, second = {
        if (layout.short) Positions(viewModel)
        // A phrase brings its own rhythm.
        if (settings.exercise != Exercise.PHRASE) {
            Choice(stringResource(R.string.notes_per_beat), (1..4).map { "$it" }, settings.notesPerBeat - 1) { index ->
                viewModel.update { copy(notesPerBeat = index + 1) }
            }
        }
        val steps = listOf(0, 2, 5)
        Choice(
            stringResource(R.string.speed_up), listOf(stringResource(R.string.off), "+2", "+5"),
            steps.indexOf(settings.speedUp).coerceAtLeast(0),
        ) { index -> viewModel.update { copy(speedUp = steps[index], loop = loop || index > 0) } }
        if (settings.speedUp > 0) {
            Text(stringResource(R.string.speed_up_help), style = type.bodyMedium, color = Muted)
        }
        if (settings.scale.degrees.size == 7) {
            Segments(
                listOf("CAGED", stringResource(R.string.three_per_string)), if (settings.threePerString) 1 else 0,
                { index -> viewModel.update { copy(threePerString = index == 1) } }, Modifier.fillMaxWidth(),
            )
        }
        Segments(
            listOf(stringResource(R.string.notes), stringResource(R.string.intervals)), if (settings.intervals) 1 else 0,
            { index -> viewModel.update { copy(intervals = index == 1) } }, Modifier.fillMaxWidth(),
        )
        ChipRow {
            Toggle(stringResource(R.string.metronome), settings.metronome) { viewModel.update { copy(metronome = !metronome) } }
            Toggle(stringResource(R.string.guitar), settings.guitar) { viewModel.update { copy(guitar = !guitar) } }
            Toggle(stringResource(R.string.loop), settings.loop) { viewModel.update { copy(loop = !loop, speedUp = if (loop) 0 else speedUp) } }
        }
    })
}

/** The whole neck, or one of the positions of the scale. */
@Composable
fun Positions(viewModel: AppViewModel) {
    Segments(listOf(stringResource(R.string.full)) + viewModel.positions.map { it.label }, (viewModel.positionIndex ?: -1) + 1, { choice ->
        viewModel.update { copy(position = (choice - 1).takeIf { it >= 0 }) }
    }, Modifier.fillMaxWidth())
}

/** The root and the scale, which every section shares, and the notes they give. */
@Composable
fun KeyHeader(viewModel: AppViewModel) {
    val settings = viewModel.settings
    val key = viewModel.key
    val type = MaterialTheme.typography
    val notes = @Composable {
        Text(
            key.scale.degrees.joinToString("   ") { if (settings.intervals) it.label else key.nameOf(it).text(settings.solfege) },
            Modifier.padding(horizontal = 6.dp), style = type.titleMedium, color = Muted,
        )
    }
    if (LocalWindowLayout.current.compact) Column {
        KeyPickers(viewModel)
        notes()
    } else KeyPickers(viewModel, notes)
}

/**
 * The chosen position on the neck. With [chordTones], the notes of that chord stand out and its root
 * takes the place of the root of the scale. Where the whole neck fits, it is always all there.
 */
@Composable
fun NeckOfKey(viewModel: AppViewModel, effects: Boolean, chordTones: List<Int>? = null) {
    val settings = viewModel.settings
    val key = viewModel.key
    val position = viewModel.positionIndex?.let { viewModel.positions[it] }
    val inPosition = position?.notes?.toSet()
    BoxWithConstraints {
        Fretboard(
            if (position == null || maxWidth >= 44.dp * (LAST_FRET + 1)) 0..LAST_FRET else position.frets,
            settings.tuning, settings.leftHanded,
            scene = listOf(settings.root, settings.scale, settings.position, settings.threePerString, settings.tuning),
            style = { note ->
                val pitchClass = note.midi.mod(12)
                when {
                    chordTones != null && pitchClass in chordTones && (inPosition == null || note.fret in position.low..position.low + 4) ->
                        if (pitchClass == chordTones[0]) NoteStyle.ROOT else NoteStyle.NOTE
                    key.degreeOf(note.midi) == null -> null
                    chordTones != null || inPosition != null && note !in inPosition -> NoteStyle.DIM
                    pitchClass == key.rootPitchClass -> NoteStyle.ROOT
                    else -> NoteStyle.NOTE
                }
            },
            label = { midi ->
                val degree = key.degreeOf(midi)
                when {
                    degree == null -> pitchName(midi, settings.solfege)
                    settings.intervals -> degree.label
                    else -> key.nameOf(degree).text(settings.solfege)
                }
            },
            description = stringResource(R.string.fretboard_description, key.title(settings.solfege)),
            effects = effects,
            onTap = viewModel::playNote,
            hits = { viewModel.hits },
            sounding = { viewModel.current?.let { viewModel.exerciseScore.notes.getOrNull(it)?.note } },
            frame = { viewModel.frame },
        )
    }
}
