package org.librefret.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp

/** How much room the window gives: a phone, an upright tablet, or a tablet on its side. */
enum class Room { COMPACT, MEDIUM, WIDE }

class WindowLayout(val width: Dp, height: Dp) {
    val room = if (width < 600.dp) Room.COMPACT else if (width < 840.dp) Room.MEDIUM else Room.WIDE
    val compact get() = room == Room.COMPACT
    val wide get() = room == Room.WIDE

    /** A small tablet on its side: the neck and the tab only fit together if both shrink. */
    val short = wide && height < 680.dp

    /** Tablets are read from further away, on a table or a stand, so the strings spread out. */
    val neckHeight = if (compact) 228.dp else if (short) 176.dp else (height * 0.32f).coerceIn(228.dp, 340.dp)
    val tabHeight = if (compact) 144.dp else if (short) 128.dp else 188.dp
}

val LocalWindowLayout = staticCompositionLocalOf { WindowLayout(400.dp, 800.dp) }

/** [first] and [second] side by side if [split], or else one below the other. */
@Composable
fun Panes(split: Boolean, first: @Composable () -> Unit, second: @Composable () -> Unit, firstWeight: Float = 1f) {
    if (!split) {
        first()
        second()
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(firstWeight), Arrangement.spacedBy(8.dp)) { first() }
        Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) { second() }
    }
}
