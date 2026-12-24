package org.librefret.app.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.librefret.app.AppViewModel
import org.librefret.app.R
import org.librefret.app.Section
import org.librefret.app.music.Key
import org.librefret.app.music.Scale
import org.librefret.app.music.diatonicChords
import org.librefret.app.music.voicings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CircleScreen(viewModel: AppViewModel, effects: Boolean) {
    val settings = viewModel.settings
    val key = viewModel.key.parent
    val major = key.scale.isMajor
    val type = MaterialTheme.typography

    KeyPickers(viewModel)
    val layout = LocalWindowLayout.current
    Panes(layout.wide, first = {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Wheel(key, settings.solfege, effects) { root, isMajor -> viewModel.chooseKey(root, isMajor) }
        }
    }, second = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val signature = key.signature
            Text(
                when {
                    signature > 0 -> pluralStringResource(R.plurals.sharps, signature, signature)
                    signature < 0 -> pluralStringResource(R.plurals.flats, -signature, -signature)
                    else -> stringResource(R.string.no_accidentals)
                },
                Modifier.weight(1f), style = type.titleMedium, color = Muted,
            )
            val relative = key.relative
            TextButton({ viewModel.chooseKey(relative.rootPitchClass, !major) }) {
                Text(stringResource(R.string.relative, relative.title(settings.solfege)))
            }
        }

        Panel {
            val steps = diatonicChords(key, settings.sevenths)
            var chosen by remember(key.rootPitchClass, major) { mutableIntStateOf(0) }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(stringResource(R.string.chords_of_key), style = type.titleLarge, color = Ivory)
                Toggle(stringResource(R.string.sevenths), settings.sevenths) { viewModel.update { copy(sevenths = !sevenths) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                steps.forEachIndexed { i, step ->
                    val chord = step.chord(key)
                    val color = if (i == chosen) Amber else null
                    Pad(Modifier.weight(1f), color, {
                        chosen = i
                        viewModel.strum(chord)
                    }) {
                        Text(step.roman.takeWhile { it in "IViv°" }, style = type.bodyMedium, color = if (color != null) Ink else Amber, maxLines = 1)
                        Text(chord.root.text(settings.solfege), style = type.titleMedium, color = if (color != null) Ink else Ivory, maxLines = 1)
                        Text(chord.quality.symbol.ifEmpty { " " }, style = type.labelMedium, color = if (color != null) Ink else Muted, maxLines = 1)
                    }
                }
            }
            val chord = steps[chosen].chord(key)
            val voicing = remember(chord, settings.tuning) { voicings(chord, settings.tuning).firstOrNull() }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (voicing != null) ChordDiagram(voicing, settings.leftHanded, chord.name(settings.solfege)) { viewModel.strum(voicing) }
                Column {
                    Text(chord.name(settings.solfege), style = type.headlineSmall, color = Amber)
                    Text(chord.notes(settings.solfege).joinToString("  "), style = type.titleMedium, color = Ivory)
                    Text(chord.quality.degrees.joinToString("  ") { it.label }, style = type.bodyMedium, color = Muted)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton(stringResource(R.string.practice_scale), Modifier.weight(1f)) { viewModel.open(Section.PRACTICE) }
            BigButton(stringResource(R.string.progressions), Modifier.weight(1f)) { viewModel.open(Section.CHORDS) }
        }
    })
    Spacer(Modifier.padding(4.dp))
}

/** Shortest way between two angles, from -180 to 180. */
private fun turn(degrees: Float) = (degrees + 180).mod(360f) - 180

private fun Offset.angle(size: IntSize) = atan2(y - size.height / 2f, x - size.width / 2f) * 180 / PI.toFloat() + 90

/**
 * Major keys outside, their relative minors inside, a fifth apart. The wheel turns under a fixed
 * window that frames the six chords the key shares with its neighbours.
 */
@Composable
private fun Wheel(key: Key, solfege: Boolean, effects: Boolean, onChoose: (root: Int, major: Boolean) -> Unit) {
    val major = key.scale.isMajor
    val index = (if (major) key.rootPitchClass else key.rootPitchClass + 3) * 7 % 12
    val rotation = remember { Animatable(-30f * index) }
    val scope = rememberCoroutineScope()
    val choose by rememberUpdatedState(onChoose)
    val isMajor by rememberUpdatedState(major)
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val names = remember(solfege) {
        List(12) { i ->
            val root = i * 7 % 12
            Key(root, Scale.MAJOR).root.text(solfege) to Key((root + 9) % 12, Scale.NATURAL_MINOR).root.text(solfege) + "m"
        }
    }
    val view = LocalView.current

    fun rootAt(sector: Int, ofMajor: Boolean) = (sector.mod(12) * 7 + if (ofMajor) 0 else 9) % 12

    LaunchedEffect(index) {
        val target = rotation.value + turn(-30f * index - rotation.value)
        if (effects) rotation.animateTo(target, spring(0.7f, Spring.StiffnessLow)) else rotation.snapTo(target)
    }
    LaunchedEffect(Unit) {
        // A click for each key that goes by, like a real dial.
        snapshotFlow { (rotation.value / 30).roundToInt() }.drop(1).collect {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    val description = stringResource(R.string.circle_description, key.title(solfege))
    Canvas(
        Modifier
            .widthIn(max = if (LocalWindowLayout.current.compact) 380.dp else 560.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                var speed = 0f
                var last = 0L
                detectDragGestures(
                    onDragStart = { speed = 0f },
                    onDragEnd = {
                        scope.launch {
                            val target = ((rotation.value + speed * 0.18f) / 30).roundToInt() * 30f
                            // Chosen at once, so that the screen does not wait for the wheel to rest.
                            choose(rootAt((-target / 30).roundToInt(), isMajor), isMajor)
                            rotation.animateTo(target, spring(0.7f, Spring.StiffnessLow), speed)
                        }
                    },
                ) { change, amount ->
                    val delta = turn(change.position.angle(size) - (change.position - amount).angle(size))
                    val seconds = (change.uptimeMillis - last) / 1000f
                    last = change.uptimeMillis
                    if (seconds in 0.001f..0.1f) speed = speed * 0.6f + delta / seconds * 0.4f
                    change.consume()
                    scope.launch { rotation.snapTo(rotation.value + delta) }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val sector = ((offset.angle(size) - rotation.value) / 30).roundToInt()
                    val distance = (offset - Offset(size.width / 2f, size.height / 2f)).getDistance() / (size.width / 2f)
                    if (distance in 0.3f..0.9f) choose(rootAt(sector, distance > 0.58f), distance > 0.58f)
                }
            }
    ) {
        val radius = size.minDimension / 2
        val zoom = (radius / 190.dp.toPx()).coerceAtLeast(1f)
        fun type(size: Int) = (size * zoom).roundToInt()
        fun at(degrees: Float, distance: Float): Offset {
            val a = (degrees - 90) * PI.toFloat() / 180
            return center + Offset(cos(a), sin(a)) * (radius * distance)
        }

        fun sector(degrees: Float, sweep: Float, inner: Float, outer: Float, color: Color) {
            val middle = radius * (inner + outer) / 2
            drawArc(
                color, degrees - 90 - sweep / 2, sweep, false, center - Offset(middle, middle), Size(middle * 2, middle * 2),
                style = Stroke(radius * (outer - inner)),
            )
        }

        glow(center, radius, Ember, 0.3f)
        for (i in 0..11) {
            val degrees = turn(i * 30 + rotation.value)
            val inKey = (1 - (abs(degrees) - 35) / 15).coerceIn(0f, 1f)
            val chosen = (1 - abs(degrees) / 20).coerceIn(0f, 1f)
            fun ring(name: String, main: Boolean, inner: Float, outer: Float, middle: Float, textSize: Int) {
                val color = lerp(lerp(Color(0xFF2A1C15), Color(0xFF6B3A17), inKey), Amber, if (main) chosen else 0f)
                sector(degrees, 28.6f, inner, outer, color)
                val ink = if (main && chosen > 0.5f) Ink else lerp(Muted, Ivory, inKey)
                text(measurer, name, at(degrees, middle), ink, type(textSize))
            }
            ring(names[i].first, major, 0.6f, 0.87f, 0.735f, if (solfege) 19 else 24)
            ring(names[i].second, !major, 0.36f, 0.585f, 0.475f, if (solfege) 13 else 16)
        }

        // The window, and the degree of each chord in it.
        val window = Brush.verticalGradient(listOf(Amber, Amber.copy(alpha = 0.5f)))
        for (ring in listOf(0.355f, 0.875f)) {
            drawArc(
                window, -90f - 45, 90f, false, center - Offset(radius * ring, radius * ring), Size(radius * ring * 2, radius * ring * 2),
                style = Stroke(2.5.dp.toPx()),
            )
        }
        for (side in listOf(-45f, 45f)) drawLine(window, at(side, 0.355f), at(side, 0.875f), 2.5.dp.toPx())
        val outside = if (major) listOf("IV", "I", "V") else listOf("VI", "III", "VII")
        val inside = if (major) listOf("ii", "vi", "iii") else listOf("iv", "i", "v")
        for (i in 0..2) {
            text(measurer, outside[i], at((i - 1) * 30f, 0.94f), Amber, type(14))
            text(measurer, inside[i], at((i - 1) * 30f, 0.28f), Amber, type(13))
        }
    }
}
