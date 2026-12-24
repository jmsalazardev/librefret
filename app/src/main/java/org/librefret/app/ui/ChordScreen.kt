package org.librefret.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import org.librefret.app.AppViewModel
import org.librefret.app.R
import org.librefret.app.music.Chord
import org.librefret.app.music.ChordQuality
import org.librefret.app.music.Groove
import org.librefret.app.music.Progression
import org.librefret.app.music.Voicing
import org.librefret.app.music.pitchName
import org.librefret.app.music.voicings

@Composable
fun ChordScreen(viewModel: AppViewModel, effects: Boolean) {
    var library by rememberSaveable { mutableStateOf(false) }
    KeyPickers(viewModel)
    Segments(
        listOf(stringResource(R.string.progressions), stringResource(R.string.chord_library)), if (library) 1 else 0,
        { library = it == 1 }, Modifier.fillMaxWidth(),
    )
    if (library) ChordLibrary(viewModel) else Progressions(viewModel, effects)
}

@Composable
private fun Progression.name() = if (isBlues) stringResource(R.string.twelve_bar_blues) else title

@Composable
private fun Progressions(viewModel: AppViewModel, effects: Boolean) {
    val settings = viewModel.settings
    val type = MaterialTheme.typography
    val key = viewModel.key.parent
    val progression = viewModel.progression
    var chosen by remember(progression) { mutableIntStateOf(0) }
    val bar = viewModel.currentBar ?: chosen
    val chord = progression.steps[bar].chord(key)

    val layout = LocalWindowLayout.current
    val grooves = @Composable { modifier: Modifier ->
        Segments(
            listOf(stringResource(R.string.groove_rock), stringResource(R.string.groove_ballad), "Shuffle"), settings.groove.ordinal,
            { viewModel.update { copy(groove = Groove.entries[it]) } }, modifier,
        )
    }
    // All the bars in one line where they fit, so that the neck stays in sight.
    val line = if (layout.wide) 12 else 4
    val nameStyle = if (layout.wide && layout.width < 1100.dp && progression.steps.size > 8) type.titleMedium else type.titleLarge
    Panel {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Picker(
                stringResource(R.string.progression), progression.name(), viewModel.progressions.indices.toList(),
                { viewModel.progressions[it].name() }, type.titleLarge, Ivory,
            ) { viewModel.update { if (scale.isMajor) copy(majorProgression = it) else copy(minorProgression = it) } }
            if (layout.wide) grooves(Modifier.width(420.dp))
        }
        progression.steps.chunked(line).forEachIndexed { row, steps ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.forEachIndexed { i, step ->
                    val index = row * line + i
                    // The lines of four bars of a blues are still told apart.
                    if (i > 0 && i % 4 == 0) Spacer(Modifier.width(4.dp))
                    val lit = index == bar
                    Pad(Modifier.weight(1f), if (lit) (if (viewModel.currentBar != null) Spark else Amber) else null, {
                        chosen = index
                        if (!viewModel.playing) viewModel.strum(step.chord(key))
                    }) {
                        Text(step.chord(key).name(settings.solfege), style = nameStyle, color = if (lit) Ink else Ivory, maxLines = 1)
                        Text(step.roman, style = type.labelMedium, color = if (lit) Ink else Muted, maxLines = 1)
                    }
                }
            }
        }
        if (!layout.wide) grooves(Modifier.fillMaxWidth())
    }
    Panel {
        NeckOfKey(viewModel, effects, chord.pitchClasses)
        Positions(viewModel)
        Text(stringResource(R.string.progression_help, chord.name(settings.solfege)), style = type.bodyMedium, color = Muted)
    }
}

@Composable
private fun ChordLibrary(viewModel: AppViewModel) {
    val settings = viewModel.settings
    val type = MaterialTheme.typography
    var root by rememberSaveable(settings.root) { mutableIntStateOf(settings.root) }
    var quality by rememberSaveable { mutableStateOf(ChordQuality.MAJOR) }
    val chord = Chord.of(root, quality)
    val shapes = remember(chord, settings.tuning) { voicings(chord, settings.tuning) }

    val panes = !LocalWindowLayout.current.compact
    Panes(panes, first = {
        Panel {
            for (roots in (0..11).chunked(6)) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (pitchClass in roots) {
                    val lit = pitchClass == root
                    Pad(Modifier.weight(1f), if (lit) Amber else null, { root = pitchClass }) {
                        Text(pitchName(pitchClass, settings.solfege), style = type.titleMedium, color = if (lit) Ink else Ivory, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            for (qualities in ChordQuality.entries.chunked(4)) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (option in qualities) {
                    val lit = option == quality
                    Pad(Modifier.weight(1f), if (lit) Amber else null, { quality = option }) {
                        Text(
                            option.symbol.ifEmpty { stringResource(R.string.major) }, style = type.titleMedium,
                            color = if (lit) Ink else Ivory, maxLines = 1,
                        )
                    }
                }
            }
        }
    }, second = {
        Panel {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(chord.name(settings.solfege), style = type.displaySmall, color = Amber)
                Text(chord.notes(settings.solfege).joinToString("  "), style = type.titleLarge, color = Ivory)
                Text(quality.degrees.joinToString("  ") { it.label }, style = type.titleMedium, color = Muted)
            }
            if (shapes.isEmpty()) Text(stringResource(R.string.no_shapes), color = Muted)
            val diagrams = @Composable {
                for (shape in shapes) ChordDiagram(shape, settings.leftHanded, chord.name(settings.solfege)) { viewModel.strum(shape) }
            }
            if (panes) FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { diagrams() }
            else Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp)) { diagrams() }
            Text(stringResource(R.string.library_help), style = type.bodyMedium, color = Muted)
        }
    })
}

/** The usual chord box: strings go down, low string on the left. Tapping it plays the chord. */
@Composable
fun ChordDiagram(voicing: Voicing, leftHanded: Boolean, name: String, onClick: () -> Unit) {
    val measurer = rememberTextMeasurer()
    val description = "$name: " + voicing.frets.joinToString(" ") { it?.toString() ?: "x" }
    Canvas(
        Modifier
            .width(122.dp)
            .height(144.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
    ) {
        val first = if (voicing.highest <= 4) 1 else voicing.lowest
        val left = 26.dp.toPx()
        val top = 22.dp.toPx()
        val gap = (size.width - left - 10.dp.toPx()) / 5
        val fret = (size.height - top - 6.dp.toPx()) / 4
        fun x(string: Int) = left + gap * (if (leftHanded) 5 - string else string)
        fun y(at: Int) = top + fret * (at - first + 0.5f)

        for (i in 0..4) drawLine(Metal.copy(alpha = 0.6f), Offset(left, top + i * fret), Offset(left + 5 * gap, top + i * fret), 1.5.dp.toPx())
        for (string in 0..5) {
            drawLine(Metal, Offset(x(string), top), Offset(x(string), top + 4 * fret), (1f + (5 - string) * 0.3f).dp.toPx())
        }
        if (first == 1) drawLine(Ivory, Offset(left - 1.dp.toPx(), top), Offset(left + 5 * gap + 1.dp.toPx(), top), 5.dp.toPx())
        else text(measurer, "$first", Offset(left / 2 - 3.dp.toPx(), y(first)), Muted, 15)

        val radius = gap * 0.4f
        voicing.barre?.let { strings ->
            val from = minOf(x(strings.first), x(strings.last))
            val to = maxOf(x(strings.first), x(strings.last))
            drawRoundRect(
                Ivory, Offset(from - radius, y(voicing.lowest) - radius), Size(to - from + 2 * radius, 2 * radius), CornerRadius(radius),
            )
        }
        val bass = voicing.frets.indexOfFirst { it != null }
        voicing.frets.forEachIndexed { string, at ->
            when (at) {
                null -> text(measurer, "×", Offset(x(string), top / 2), Muted, 15)
                0 -> text(measurer, "○", Offset(x(string), top / 2), if (string == bass) Amber else Ivory, 13)
                else -> gem(Offset(x(string), y(at)), radius, if (string == bass) Amber else Ivory)
            }
        }
    }
}
