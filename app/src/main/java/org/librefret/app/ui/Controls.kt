package org.librefret.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PanelColor)
            .border(1.dp, Brush.verticalGradient(listOf(Color(0x55FFAE3D), Color(0x11FFAE3D))), shape)
            .padding(10.dp),
        Arrangement.spacedBy(6.dp),
        content = content,
    )
}

/** Equal segments with a lit key that slides to the chosen one. */
@Composable
fun Segments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF150E0B))
            .padding(3.dp)
            .selectableGroup()
    ) {
        val width = maxWidth / labels.size
        val offset by animateDpAsState(width * selected, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow), label = "segment")
        Box(
            Modifier
                .offset(offset)
                .width(width)
                .fillMaxHeight()
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFFFC266), Amber, Color(0xFFE07A1C))))
        )
        Row {
            labels.forEachIndexed { index, label ->
                Box(
                    Modifier
                        .width(width)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(11.dp))
                        .selectable(index == selected, role = Role.RadioButton) { onSelect(index) },
                    Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.titleMedium, color = if (index == selected) Ink else Muted, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun ChipRow(content: @Composable () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically,
    ) { content() }
}

@Composable
fun Toggle(label: String, on: Boolean, onClick: () -> Unit) =
    FilterChip(on, onClick, label = { Text(label) })

/** Shows [value] as text that opens a list of [options]. */
@Composable
fun <T> Picker(
    name: String,
    value: String,
    options: List<T>,
    label: @Composable (T) -> String,
    style: TextStyle,
    color: Color,
    onPick: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.DropdownList) { open = true }
                .semantics(mergeDescendants = true) { contentDescription = "$name: $value" }
                .height(48.dp)
                .padding(horizontal = 6.dp),
            Arrangement.spacedBy(5.dp),
            Alignment.CenterVertically,
        ) {
            Text(value, style = style, color = color, maxLines = 1)
            Text("▾", color = Muted)
        }
        DropdownMenu(open, { open = false }) {
            for (option in options) {
                DropdownMenuItem({ Text(label(option), style = MaterialTheme.typography.titleMedium) }, {
                    open = false
                    onPick(option)
                })
            }
        }
    }
}

/** A setting with its name on the left and its options on the right. */
@Composable
fun Choice(name: String, labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(name, style = MaterialTheme.typography.titleMedium, color = Muted)
        Segments(labels, selected, onSelect, Modifier.weight(1f))
    }
}

@Composable
fun BigButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFFFC266), Amber, Color(0xFFE07A1C))))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = Ink, maxLines = 1)
    }
}

/** A button that can light up in [color], for chords and answers. */
@Composable
fun Pad(modifier: Modifier = Modifier, color: Color? = null, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (color != null) Brush.verticalGradient(listOf(color, lerp(color, Color.Black, 0.25f))) else Brush.verticalGradient(listOf(Color(0xFF3A2920), Color(0xFF2A1D16))))
            .border(1.dp, Color(0x33FFAE3D), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        Arrangement.Center,
        Alignment.CenterHorizontally,
        content,
    )
}
