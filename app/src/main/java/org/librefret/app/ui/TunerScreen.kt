package org.librefret.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.librefret.app.AppViewModel
import org.librefret.app.R
import org.librefret.app.audio.Pitch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Opens the microphone, asking for permission the first time, and then calls [onReady]. */
@Composable
fun rememberListen(viewModel: AppViewModel, onReady: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val ready by rememberUpdatedState(onReady)
    // Without permission this fails, and the screen says so.
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.startListening()
        ready()
    }
    return {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            viewModel.startListening()
            ready()
        } else {
            request.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

private const val IN_TUNE = 5
private const val HINT_AFTER_MS = 6000L

/** Shows that sound arrives, even when there is no clear note in it. */
@Composable
private fun LevelMeter(viewModel: AppViewModel, note: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.sound_level), style = MaterialTheme.typography.labelMedium, color = Muted)
        Canvas(Modifier.weight(1f).height(8.dp)) {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(Metal.copy(alpha = 0.2f), cornerRadius = round)
            drawRoundRect(if (note) Amber else Metal, size = Size(size.width * viewModel.heardLevel, size.height), cornerRadius = round)
        }
    }
}

@Composable
fun TunerScreen(viewModel: AppViewModel) {
    val settings = viewModel.settings
    val tuning = settings.tuning
    val type = MaterialTheme.typography
    val names = tuning.names(settings.solfege)

    // The last note stays on screen for a moment, to read it once the string goes quiet.
    var held by remember { mutableStateOf<Pitch?>(null) }
    val pitch = viewModel.pitch
    LaunchedEffect(pitch) {
        if (pitch != null) held = pitch
        else {
            delay(1500)
            held = null
        }
    }
    // Someone playing an unplugged electric guitar sees nothing happen, and needs to know why.
    var nothingHeard by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel.listening, viewModel.noteHeard) {
        nothingHeard = false
        if (viewModel.listening && !viewModel.noteHeard) {
            delay(HINT_AFTER_MS)
            nothingHeard = true
        }
    }
    val target = held?.let { heard -> tuning.strings.indices.minBy { abs(heard.centsFrom(tuning.strings[it])) } }
    val cents = if (target != null) held!!.centsFrom(tuning.strings[target]) else 0.0
    val inTune = target != null && abs(cents) <= IN_TUNE

    ToolHeader(viewModel, stringResource(R.string.section_tuner))
    val listen = rememberListen(viewModel)
    val layout = LocalWindowLayout.current
    Panes(layout.wide, first = {
        Panel {
            val needle by animateFloatAsState((cents / 50).coerceIn(-1.0, 1.0).toFloat(), spring(stiffness = 120f), label = "needle")
            Text(
                target?.let { names[it] } ?: "–", Modifier.align(Alignment.CenterHorizontally),
                style = type.displaySmall.copy(fontSize = type.displaySmall.fontSize * 2.2f), color = if (inTune) Spark else Ivory,
            )
            Canvas(Modifier.fillMaxWidth().height(if (layout.compact) 170.dp else 260.dp)) {
                val radius = minOf(size.width * 0.46f, size.height * 0.92f)
                val pivot = Offset(size.width / 2, size.height * 0.98f)
                // From -60 to 60 degrees around the vertical.
                fun at(value: Float, distance: Float): Offset {
                    val a = (value * 60 - 90) * PI.toFloat() / 180
                    return pivot + Offset(cos(a), sin(a)) * (radius * distance)
                }
                val lit = if (inTune) Spark else Amber
                drawArc(
                    Spark.copy(alpha = if (inTune) 0.9f else 0.3f), -90f - 60f * IN_TUNE / 50, 120f * IN_TUNE / 50, false,
                    pivot - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(10.dp.toPx()),
                )
                for (mark in -10..10) {
                    val long = mark % 5 == 0
                    drawLine(if (mark == 0) Spark else Metal, at(mark / 10f, if (long) 0.84f else 0.9f), at(mark / 10f, 0.96f), (if (long) 3 else 1.5f).toFloat().dp.toPx())
                }
                if (target != null) {
                    glow(at(needle, 0.8f), 40.dp.toPx(), lit, 0.5f)
                    drawLine(lit, pivot, at(needle, 0.92f), 4.dp.toPx(), StrokeCap.Round)
                }
                drawCircle(Color(0xFF4A372D), 10.dp.toPx(), pivot)
            }
            Text(
                when {
                    !viewModel.listening -> stringResource(R.string.tuner_help)
                    target == null -> stringResource(R.string.play_a_string)
                    inTune -> stringResource(R.string.in_tune)
                    cents < 0 -> stringResource(R.string.tighten, -cents.roundToInt())
                    else -> stringResource(R.string.loosen, cents.roundToInt())
                },
                Modifier.align(Alignment.CenterHorizontally), style = type.titleLarge, color = if (inTune) Spark else Ivory,
            )
            Text(
                held?.let { String.format(Locale.getDefault(), "%.1f Hz", it.hz) } ?: " ",
                Modifier.align(Alignment.CenterHorizontally), style = type.bodyMedium, color = Muted,
            )
            if (viewModel.listening) LevelMeter(viewModel, held != null)
        }
        if (nothingHeard) Text(stringResource(R.string.not_heard_help), style = type.bodyMedium, color = Amber)
        BigButton(stringResource(if (viewModel.listening) R.string.stop else R.string.start_tuner), Modifier.fillMaxWidth()) {
            if (viewModel.listening) viewModel.stopListening() else listen()
        }
        if (viewModel.microphoneFailed) Text(stringResource(R.string.microphone_failed), color = Wrong)
    }, second = {
        Panel {
            TuningPicker(viewModel)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (string in 0..5) {
                    val color = if (string == target) (if (inTune) Spark else Amber) else null
                    Pad(Modifier.weight(1f), color, { viewModel.playNote(tuning.note(string, 0)) }) {
                        Text(names[string], style = type.titleLarge, color = if (color != null) Ink else Ivory, maxLines = 1)
                        Text("${6 - string}", style = type.labelMedium, color = if (color != null) Ink else Muted)
                    }
                }
            }
            Text(stringResource(R.string.reference_help), style = type.bodyMedium, color = Muted)
        }
    })
}
