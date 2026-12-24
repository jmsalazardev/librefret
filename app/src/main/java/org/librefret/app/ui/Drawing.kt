package org.librefret.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun DrawScope.text(measurer: TextMeasurer, text: String, center: Offset, color: Color, size: Int) {
    val style = TextStyle(fontFamily = Condensed, fontSize = size.sp, fontWeight = FontWeight.Bold)
    val layout = measurer.measure(text, style)
    drawText(layout, color, center - Offset(layout.size.width / 2f, layout.size.height / 2f))
}

/** A note as a polished button, lit from above. */
fun DrawScope.gem(center: Offset, radius: Float, color: Color) {
    drawCircle(Color.Black.copy(alpha = 0.45f), radius * 1.04f, center + Offset(0f, radius * 0.16f))
    drawCircle(
        Brush.radialGradient(
            0f to lerp(color, Color.White, 0.55f), 0.55f to color, 1f to lerp(color, Color.Black, 0.28f),
            center = center - Offset(radius * 0.25f, radius * 0.4f), radius = radius * 1.7f,
        ),
        radius, center,
    )
}

fun DrawScope.glow(center: Offset, radius: Float, color: Color, alpha: Float) {
    if (alpha <= 0.01f) return
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, radius),
        radius, center, blendMode = BlendMode.Plus,
    )
}

/** Flash and shock wave, [seconds] after a note is struck. */
fun DrawScope.burst(center: Offset, radius: Float, seconds: Float) {
    val life = 1 - seconds / 0.6f
    if (life <= 0) return
    glow(center, radius * 3.2f, Ember, 0.75f * life * life)
    drawCircle(
        Spark.copy(alpha = 0.8f * life * life), radius * (1f + 4f * seconds), center,
        style = Stroke(3.dp.toPx() * life),
    )
}
