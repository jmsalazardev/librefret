package org.librefret.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.flow.collectLatest
import org.librefret.app.Hit
import org.librefret.app.music.FretNote
import org.librefret.app.music.Tuning

private val SINGLE_DOTS = setOf(3, 5, 7, 9, 15, 17)

/** Where things are on the neck: six rows of strings and one for the fret numbers. */
private class Neck(val frets: IntRange, val cell: Float, val row: Float, val mirrored: Boolean, private val phoneRow: Float) {
    /** 1 if the bridge is on the right, -1 for left-handed players. */
    val side get() = if (mirrored) -1 else 1
    fun x(fret: Int) = ((if (mirrored) frets.last - fret else fret - frets.first) + 0.5f) * cell
    fun y(string: Int) = (5 - string + 0.5f) * row
    fun center(note: FretNote) = Offset(x(note.fret), y(note.string))
    val gem get() = row * 0.41f

    /** Text sizes are for the neck of a phone, and grow with it. */
    fun type(size: Int) = (size * row / phoneRow).roundToInt()
}

enum class NoteStyle { ROOT, NOTE, DIM, WRONG }

/**
 * High string on top, like a tab. Tapping any fret calls [onTap]. [style] says how to show each note,
 * or null to leave it out. [hits], [sounding] and [frame] are read only while drawing, so playback
 * never recomposes the screen. A new [scene] makes the notes drop in again.
 */
@Composable
fun Fretboard(
    frets: IntRange,
    tuning: Tuning,
    leftHanded: Boolean,
    scene: Any,
    style: (FretNote) -> NoteStyle?,
    label: (midi: Int) -> String,
    description: String,
    effects: Boolean,
    onTap: (FretNote) -> Unit,
    modifier: Modifier = Modifier,
    hits: () -> List<Hit> = { emptyList() },
    sounding: () -> FretNote? = { null },
    frame: () -> Long = { 0L },
    minCell: Dp = 44.dp,
) {
    val measurer = rememberTextMeasurer(cacheSize = 128)
    val tap by rememberUpdatedState(onTap)
    val nowSounding by rememberUpdatedState(sounding)

    // Notes drop in from left to right when the scale or the position changes.
    val appear = remember(scene) { Animatable(if (effects) 0f else 1f) }
    LaunchedEffect(appear) { appear.animateTo(1f, tween(420, easing = LinearEasing)) }

    BoxWithConstraints(modifier) {
        val cell = max(maxWidth / frets.count(), minCell)
        val scroll = rememberScrollState()
        val cellPx = with(LocalDensity.current) { cell.toPx() }
        LaunchedEffect(frets, cellPx, leftHanded) {
            // The nut is where a neck starts, also when it is on the right.
            if (leftHanded) scroll.scrollTo(scroll.maxValue) else scroll.scrollTo(0)
            snapshotFlow { nowSounding() }.collectLatest { note ->
                if (note != null) {
                    val column = if (leftHanded) frets.last - note.fret else note.fret - frets.first
                    scroll.animateScrollTo(((column - 3) * cellPx).toInt().coerceAtLeast(0))
                }
            }
        }
        fun DrawScope.neck() = Neck(frets, cellPx, size.height / 7, leftHanded, 228.dp.toPx() / 7)

        Box(
            Modifier
                .horizontalScroll(scroll)
                .width(cell * frets.count())
                .height(LocalWindowLayout.current.neckHeight)
                .semantics { contentDescription = description }
                .pointerInput(frets, tuning, leftHanded) {
                    detectTapGestures { offset ->
                        val row = (offset.y / (size.height / 7f)).toInt()
                        val column = (offset.x / (size.width / frets.count().toFloat())).toInt()
                        val fret = if (leftHanded) frets.last - column else frets.first + column
                        if (row in 0..5 && fret in frets) tap(tuning.note(5 - row, fret))
                    }
                }
        ) {
            // One layer each, so that the animated ones do not redraw the rest.
            val layer = Modifier.fillMaxSize().graphicsLayer()
            Canvas(layer) {
                val neck = neck()
                board(neck)
                for (fret in frets) text(measurer, "$fret", Offset(neck.x(fret), size.height - neck.row / 2), Muted, neck.type(14))
            }
            if (effects) Canvas(layer) {
                val now = frame()
                for (hit in hits()) vibration(neck(), hit.note, (now - hit.nanos) / 1e9f)
            }
            Canvas(layer) {
                val neck = neck()
                for (string in 0..5) for (fret in frets) {
                    val note = tuning.note(string, fret)
                    val look = style(note) ?: continue
                    val column = (fret - frets.first).toFloat() / frets.count()
                    val scale = overshoot((appear.value * 1.7f - column * 0.7f).coerceIn(0f, 1f))
                    if (scale <= 0f) continue
                    val center = neck.center(note)
                    if (look == NoteStyle.DIM) {
                        drawCircle(Color(0xCC2B1D16), neck.gem * 0.8f * scale, center)
                        text(measurer, label(note.midi), center, Ivory.copy(alpha = 0.5f), neck.type(12))
                        continue
                    }
                    if (look != NoteStyle.NOTE) glow(center, neck.gem * 1.9f, look.color, 0.35f * scale)
                    gem(center, neck.gem * scale, look.color)
                    if (scale > 0.6f) {
                        val name = label(note.midi)
                        text(measurer, name, center, Ink, neck.type(if (name.length > 2) 13 else 16))
                    }
                }
            }
            Canvas(layer) {
                val neck = neck()
                val now = frame()
                val current = sounding()
                for (hit in hits()) {
                    val seconds = ((now - hit.nanos) / 1e9f).coerceAtLeast(0f)
                    val center = neck.center(hit.note)
                    if (effects) burst(center, neck.gem, seconds)
                    if (hit.note != current && seconds < 0.35f) struck(neck, hit.note, seconds, effects)
                    if (hit.note != current && seconds < 0.35f) text(measurer, label(hit.note.midi), center, Ink, neck.type(16))
                }
                if (current != null) {
                    val struckAt = hits().lastOrNull { it.note == current }?.nanos
                    struck(neck, current, if (struckAt == null) 1f else ((now - struckAt) / 1e9f).coerceAtLeast(0f), effects)
                    text(measurer, label(current.midi), neck.center(current), Ink, neck.type(17))
                }
            }
        }
    }
}

private val NoteStyle.color get() = when (this) {
    NoteStyle.ROOT -> Amber
    NoteStyle.WRONG -> Wrong
    else -> Ivory
}

private fun overshoot(t: Float): Float {
    val u = t - 1
    return 1 + 2.7f * u * u * u + 1.7f * u * u
}

private fun DrawScope.struck(neck: Neck, note: FretNote, seconds: Float, effects: Boolean) {
    val pop = if (effects) 1.08f + 0.35f * exp(-seconds * 11) else 1.08f
    val center = neck.center(note)
    glow(center, neck.gem * 2.2f, Spark, 0.55f)
    gem(center, neck.gem * pop, Spark)
}

private fun DrawScope.board(neck: Neck) {
    val top = neck.y(5) - neck.row * 0.46f
    val height = neck.row * 5.92f
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF4A2A1B), Color(0xFF341C12), Color(0xFF24120B)), top, top + height),
        Offset(0f, top), Size(size.width, height),
    )
    // Grain.
    for (i in 0..22) {
        val y = top + height * ((i * 0.618f) % 1f)
        drawLine(Color.Black.copy(alpha = 0.06f + 0.05f * (i % 3)), Offset(0f, y), Offset(size.width, y + (i % 5 - 2) * 2.dp.toPx()), (1 + i % 2).dp.toPx())
    }
    val middle = (neck.y(5) + neck.y(0)) / 2
    for (fret in neck.frets) {
        val inlay = Brush.verticalGradient(listOf(Color(0x99F6ECDF), Color(0x55B9A595)), middle - neck.row, middle + neck.row)
        if (fret in SINGLE_DOTS) drawCircle(inlay, 6.dp.toPx(), Offset(neck.x(fret), middle))
        if (fret == 12) for (side in listOf(-1, 1)) {
            drawCircle(inlay, 6.dp.toPx(), Offset(neck.x(fret), middle + side * neck.row))
        }
        val nut = fret == 0
        val width = (if (nut) 7.dp else 3.5.dp).toPx()
        val wire = neck.x(fret) + neck.side * neck.cell / 2 - width / 2
        val colors = if (nut) listOf(Color(0xFFD9CBB8), Ivory, Color(0xFF9C8D7C))
        else listOf(Color(0xFF6B5C52), Color(0xFFE0D2C5), Color(0xFF52443B))
        drawRect(Color.Black.copy(alpha = 0.35f), Offset(wire + width, top), Size(2.dp.toPx(), height))
        drawRect(Brush.horizontalGradient(colors, wire, wire + width), Offset(wire, top), Size(width, height))
    }
    for (string in 0..5) {
        val thickness = (1.2f + (5 - string) * 0.5f).dp.toPx()
        val y = neck.y(string)
        drawLine(Color.Black.copy(alpha = 0.4f), Offset(0f, y + 3.dp.toPx()), Offset(size.width, y + 3.dp.toPx()), thickness)
        drawLine(
            Brush.verticalGradient(listOf(Color(0xFFF3E6D8), Metal, Color(0xFF5E5047)), y - thickness / 2, y + thickness / 2),
            Offset(0f, y), Offset(size.width, y), thickness,
        )
    }
}

/** The string shakes from the fretted note towards the bridge. */
private fun DrawScope.vibration(neck: Neck, note: FretNote, seconds: Float) {
    val strength = exp(-seconds.coerceAtLeast(0f) * 5)
    if (strength < 0.03f) return
    val from = neck.center(note)
    val length = neck.side * ((if (neck.mirrored) from.x else size.width - from.x) + neck.cell * 2)
    val swing = 5.dp.toPx() * strength * sin(seconds * 2 * PI.toFloat() * 23)
    val path = Path().apply {
        moveTo(from.x, from.y)
        for (i in 1..20) {
            val t = i / 20f
            lineTo(from.x + length * t, from.y + swing * sin(t * PI.toFloat()))
        }
    }
    drawPath(path, Amber.copy(alpha = 0.35f * strength), style = Stroke(6.dp.toPx()))
    drawPath(path, Color(0xFFFFE9C4).copy(alpha = strength), style = Stroke(2.dp.toPx()))
}
