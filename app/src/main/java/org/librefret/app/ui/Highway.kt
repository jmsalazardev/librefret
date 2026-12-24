package org.librefret.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import org.librefret.app.Hit
import org.librefret.app.music.BEATS_PER_BAR
import org.librefret.app.music.Score
import org.librefret.app.music.Technique
import kotlin.math.ceil
import kotlin.math.floor

/**
 * A tab that flows to the left; notes sound when they reach the glowing line. While stopped it can be
 * dragged to read ahead.
 */
@Composable
fun Highway(
    score: Score,
    rootPitchClass: Int,
    stringNames: List<String>,
    playing: Boolean,
    looping: Boolean,
    looped: () -> Boolean,
    beat: () -> Double,
    hits: () -> List<Hit>,
    frame: () -> Long,
    effects: Boolean,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer(cacheSize = 128)
    var browsed by remember(score, playing) { mutableDoubleStateOf(0.0) }
    // The closest notes never overlap, whatever the rhythm.
    val beatWidth = remember(score) {
        val gap = score.notes.zipWithNext { a, b -> b.start - a.start }.minOrNull() ?: 1.0
        (38 / gap).coerceAtLeast(64.0).dp
    }
    val beatPx = with(LocalDensity.current) { beatWidth.toPx() }
    val drag = rememberDraggableState { browsed = (browsed - it / beatPx).coerceIn(0.0, score.notes.last().start) }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(LocalWindowLayout.current.tabHeight)
            .draggable(drag, Orientation.Horizontal, enabled = !playing)
            .graphicsLayer { clip = true }
    ) {
        val now = if (playing) beat() else browsed
        val row = size.height / 6
        val names = 24.dp.toPx()
        val line = names + 52.dp.toPx()
        fun x(at: Double) = line + ((at - now) * beatPx).toFloat()
        fun y(string: Int) = (5.5f - string) * row

        for (string in 0..5) {
            val thickness = (1f + (5 - string) * 0.3f).dp.toPx()
            drawLine(Color(0xFF6E594C), Offset(names, y(string)), Offset(size.width, y(string)), thickness)
        }
        val firstBeat = floor(now - line / beatPx).toInt()
        val lastBeat = ceil(now + (size.width - line) / beatPx).toInt()
        for (at in firstBeat..lastBeat) {
            val bar = at.mod(BEATS_PER_BAR) == 0
            drawLine(
                Color(0xFF6E594C).copy(alpha = if (bar) 0.9f else 0.3f),
                Offset(x(at.toDouble()), row / 2), Offset(x(at.toDouble()), 5.5f * row), (if (bar) 2 else 1).dp.toPx(),
            )
        }

        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, Ember.copy(alpha = 0.35f), Color.Transparent), line - 26.dp.toPx(), line + 26.dp.toPx()),
            Offset(line - 26.dp.toPx(), 0f), Size(52.dp.toPx(), size.height),
        )
        drawLine(Amber, Offset(line, 0f), Offset(line, size.height), 2.5.dp.toPx())

        val firstRound = if (playing && looped()) -1 else 0
        val lastRound = if (playing && looping) (lastBeat / score.beats).coerceAtLeast(0) else 0
        for (round in firstRound..lastRound) for ((i, note) in score.notes.withIndex()) {
            val center = Offset(x(note.start + round * score.beats), y(note.note.string))
            if (center.x < names - 20.dp.toPx() || center.x > size.width + 20.dp.toPx()) continue
            val past = playing && center.x < line
            val alpha = if (past) ((center.x - names) / (line - names)).coerceIn(0f, 1f) else 1f
            if (note.technique != Technique.PICK) {
                val from = x(score.notes[i - 1].start + round * score.beats)
                slur(from, center, alpha)
                val letter = if (note.technique == Technique.HAMMER_ON) "h" else "p"
                text(measurer, letter, Offset((from + center.x) / 2, center.y - 17.dp.toPx()), Muted.copy(alpha = alpha), 12)
            }
            val root = note.note.midi.mod(12) == rootPitchClass
            pill(center, if (past) Spark else if (root) Amber else Ivory, alpha)
            text(measurer, "${note.note.fret}", center, Ink.copy(alpha = alpha), 16)
        }

        if (playing && effects) for (hit in hits()) {
            burst(Offset(line, y(hit.note.string)), 12.dp.toPx(), ((frame() - hit.nanos) / 1e9f).coerceAtLeast(0f))
        }
        // String names stay put, over whatever passes below.
        drawRect(Brush.horizontalGradient(listOf(PanelColor, PanelColor, Color.Transparent), 0f, names * 1.5f), size = Size(names * 1.5f, size.height))
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, PanelColor), size.width - names, size.width),
            Offset(size.width - names, 0f), Size(names, size.height),
        )
        stringNames.forEachIndexed { string, name -> text(measurer, name, Offset(names / 2, y(string)), Muted, 14) }

        if (playing && now < 0) {
            val count = ceil(-now).toInt().coerceIn(1, BEATS_PER_BAR)
            val passed = (ceil(-now) + now).toFloat().coerceIn(0f, 1f)
            val center = Offset(size.width * 0.58f, size.height / 2)
            glow(center, size.height * 0.6f, Ember, 0.6f * (1 - passed))
            text(measurer, "${BEATS_PER_BAR + 1 - count}", center, Ivory.copy(alpha = 1 - passed * 0.7f), 76)
        }
    }
}

private fun DrawScope.pill(center: Offset, color: Color, alpha: Float) {
    val box = Size(30.dp.toPx(), 21.dp.toPx())
    val corner = CornerRadius(8.dp.toPx())
    val origin = center - Offset(box.width / 2, box.height / 2)
    drawRoundRect(Color.Black.copy(alpha = 0.4f * alpha), origin + Offset(0f, 2.5.dp.toPx()), box, corner)
    drawRoundRect(
        Brush.verticalGradient(listOf(lerp(color, Color.White, 0.4f), color, lerp(color, Color.Black, 0.2f)), origin.y, origin.y + box.height),
        origin, box, corner, alpha = alpha,
    )
}

private fun DrawScope.slur(from: Float, to: Offset, alpha: Float) {
    val y = to.y - 9.dp.toPx()
    val path = Path().apply {
        moveTo(from, y)
        quadraticTo((from + to.x) / 2, y - 11.dp.toPx(), to.x, y)
    }
    drawPath(path, Amber.copy(alpha = alpha), style = Stroke(2.dp.toPx()))
}
