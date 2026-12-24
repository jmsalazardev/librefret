package org.librefret.app.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.librefret.app.AppViewModel
import org.librefret.app.METRONOME_BEATS
import org.librefret.app.R
import org.librefret.app.music.TapTempo
import kotlin.math.floor

/** Only the beat. The tempo and the play button are those of the bar below. */
@Composable
fun MetronomeScreen(viewModel: AppViewModel, effects: Boolean) {
    val settings = viewModel.settings
    val type = MaterialTheme.typography
    val taps = remember { TapTempo() }

    ToolHeader(viewModel, stringResource(R.string.metronome))
    Panes(LocalWindowLayout.current.wide, first = {
        Panel {
            Box(Modifier.size(260.dp).align(Alignment.CenterHorizontally), Alignment.Center) {
                Canvas(Modifier.size(260.dp).graphicsLayer { alpha = if (effects) 0.25f + 0.75f * viewModel.pulse() else 0.25f }) {
                    glow(center, size.width / 2, Ember, 1f)
                }
                Canvas(Modifier.size(200.dp)) {
                    drawCircle(Ink)
                    drawCircle(Amber, size.width / 2 - 2.dp.toPx(), style = Stroke(3.dp.toPx()))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${settings.bpm}", style = type.displaySmall.copy(fontSize = type.displaySmall.fontSize * 2), color = Ivory)
                    Text("BPM", style = type.titleMedium, color = Muted)
                }
            }
            BeatLights(viewModel, settings.metronomeBeats, effects)
        }
    }, second = {
        Choice(
            stringResource(R.string.beats_per_bar), METRONOME_BEATS.map { "$it" },
            METRONOME_BEATS.indexOf(settings.metronomeBeats),
        ) { index -> viewModel.update { copy(metronomeBeats = METRONOME_BEATS[index]) } }
        BigButton(stringResource(R.string.tap_tempo), Modifier.fillMaxWidth()) {
            taps.tap(SystemClock.uptimeMillis())?.let(viewModel::setBpm)
        }
    })
}

/** A light for each beat of the bar; the first one, accented, is larger. */
@Composable
private fun BeatLights(viewModel: AppViewModel, beats: Int, effects: Boolean) {
    Canvas(Modifier.fillMaxWidth().height(56.dp)) {
        // Read here so that a frame only draws again.
        val current = if (viewModel.playing) floor(viewModel.beat).toInt().mod(beats) else -1
        val gap = minOf(size.width / beats, 64.dp.toPx())
        for (i in 0 until beats) {
            val at = Offset(center.x + (i - (beats - 1) / 2f) * gap, center.y)
            val radius = (if (i == 0) 12 else 9).dp.toPx()
            val color = if (i == 0) Spark else Amber
            if (i == current && effects) glow(at, radius * 2.4f, color, viewModel.pulse())
            drawCircle(if (i == current) color else color.copy(alpha = 0.22f), radius, at)
        }
    }
}
