package org.librefret.app.ui

import android.provider.Settings.Global
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import org.librefret.app.AppViewModel
import org.librefret.app.BPM_RANGE
import org.librefret.app.R
import org.librefret.app.Section
import org.librefret.app.music.Key
import org.librefret.app.music.Scale

/** 1 on the beat, fading until the next one; 0 when stopped. Read it only while drawing. */
fun AppViewModel.pulse(): Float =
    if (!playing) 0f else exp(-4f * (beat - floor(beat)).toFloat())

@Composable
fun App(viewModel: AppViewModel) {
    val resolver = LocalContext.current.contentResolver
    // Someone who turned animations off for the whole phone does not want these either.
    val animations = remember { Global.getFloat(resolver, Global.ANIMATOR_DURATION_SCALE, 1f) > 0 }
    val effects = viewModel.settings.effects && animations

    val animating by remember { derivedStateOf { viewModel.playing || viewModel.hits.isNotEmpty() } }
    LaunchedEffect(animating) {
        while (animating) withFrameNanos(viewModel::onFrame)
    }
    val view = LocalView.current
    val sessionRunning = viewModel.sessionRunning
    LaunchedEffect(sessionRunning) {
        if (!sessionRunning) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            delay(250)
            // Frames stop when the app is not on screen, and so does the clock.
            withFrameNanos { now ->
                viewModel.onSessionClock(((now - last) / 1e9).coerceAtMost(1.0))
                last = now
            }
        }
    }
    val awake = viewModel.playing || viewModel.listening || sessionRunning
    DisposableEffect(awake) {
        view.keepScreenOn = awake
        onDispose { view.keepScreenOn = false }
    }
    val section = viewModel.section
    BackHandler(section != Section.PRACTICE) { viewModel.back() }

    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val layout = remember(window, density) { with(density) { WindowLayout(window.width.toDp(), window.height.toDp()) } }
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)

    CompositionLocalProvider(LocalWindowLayout provides layout) {
        Box(Modifier.background(Ink)) {
            Embers(if (effects) viewModel::pulse else ({ 0f }))
            Row {
                if (layout.wide) {
                    val edges = insets.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
                    Rail(section, viewModel::open, Modifier.windowInsetsPadding(edges))
                }
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = if (layout.wide) insets.only(WindowInsetsSides.End + WindowInsetsSides.Vertical) else insets,
                    bottomBar = {
                        Column(
                            Modifier
                                .background(Brush.verticalGradient(listOf(Color(0xFF33231B), Color(0xFF150E0B))))
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            if (section == Section.PRACTICE || section == Section.CHORDS || section == Section.METRONOME) Transport(viewModel, effects)
                            if (!layout.wide) Navigation(section, viewModel::open)
                        }
                    },
                ) { padding ->
                    // Each section starts at the top.
                    key(section) {
                        Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(padding).padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SessionPanel(viewModel)
                            when (section) {
                                Section.PRACTICE -> PracticeScreen(viewModel, effects)
                                Section.CHORDS -> ChordScreen(viewModel, effects)
                                Section.TRAINING -> TrainingScreen(viewModel, effects)
                                Section.MORE -> MoreScreen(viewModel)
                                Section.TUNER -> TunerScreen(viewModel)
                                Section.METRONOME -> MetronomeScreen(viewModel, effects)
                                Section.CIRCLE -> CircleScreen(viewModel, effects)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The root and the scale, shared by every section. Practice has the tuner at hand here. */
@Composable
fun KeyPickers(viewModel: AppViewModel, extra: @Composable () -> Unit = {}) {
    val settings = viewModel.settings
    val type = MaterialTheme.typography
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (viewModel.section.isTool) BackButton(viewModel)
        Picker(
            stringResource(R.string.root), viewModel.key.root.text(settings.solfege), (0..11).toList(),
            { Key(it, settings.scale).root.text(settings.solfege) }, type.displaySmall, Amber,
        ) { viewModel.update { copy(root = it) } }
        Picker(
            stringResource(R.string.scale), stringResource(settings.scale.title), Scale.entries,
            { stringResource(it.title) }, type.headlineSmall, Ivory,
        ) { viewModel.update { copy(scale = it) } }
        extra()
        Spacer(Modifier.weight(1f))
        if (viewModel.section == Section.PRACTICE) IconButton({ viewModel.open(Section.TUNER) }) {
            Icon(painterResource(R.drawable.ic_tuner), stringResource(R.string.section_tuner), tint = Muted)
        }
    }
}

private enum class Tab(val section: Section, @param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    PRACTICE(Section.PRACTICE, R.string.section_practice, R.drawable.ic_practice),
    CHORDS(Section.CHORDS, R.string.section_chords, R.drawable.ic_chords),
    TRAINING(Section.TRAINING, R.string.section_training, R.drawable.ic_training),
    MORE(Section.MORE, R.string.section_more, R.drawable.ic_more);

    fun holds(current: Section) = section == current || this == MORE && current.isTool
}

@Composable
private fun TabButton(tab: Tab, selected: Boolean, modifier: Modifier, onOpen: (Section) -> Unit) {
    val color = if (selected) Amber else Muted
    Column(
        modifier.selectable(selected, role = Role.Tab) { onOpen(tab.section) },
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(tab.icon), null, Modifier.size(24.dp), color)
        Text(stringResource(tab.title), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/** The sections on the side, where a tablet has room to spare. */
@Composable
private fun Rail(current: Section, onOpen: (Section) -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxHeight().width(84.dp).selectableGroup(), Arrangement.Center) {
        for (tab in Tab.entries) TabButton(tab, tab.holds(current), Modifier.fillMaxWidth().height(76.dp), onOpen)
    }
}

@Composable
private fun Navigation(current: Section, onOpen: (Section) -> Unit) {
    Row(Modifier.fillMaxWidth().height(54.dp).selectableGroup()) {
        for (tab in Tab.entries) TabButton(tab, tab.holds(current), Modifier.weight(1f).height(54.dp), onOpen)
    }
}

/** The glow of the valves behind the screen, brighter on every beat. */
@Composable
private fun Embers(pulse: () -> Float) {
    // Only the layer's alpha changes, so the gradient is not painted again on each frame.
    Canvas(Modifier.fillMaxWidth().height(420.dp).graphicsLayer { alpha = 0.5f + 0.5f * pulse() }) {
        val center = Offset(size.width * 0.3f, 0f)
        drawRect(
            Brush.radialGradient(
                listOf(Ember.copy(alpha = 0.55f), Ember.copy(alpha = 0.16f), Color.Transparent), center, size.height,
            )
        )
    }
}

@Composable
private fun Transport(viewModel: AppViewModel, effects: Boolean) {
    val bpm = viewModel.settings.bpm
    val playing = viewModel.playing
    val tempo = stringResource(R.string.tempo)

    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        Column(Modifier.weight(1f, fill = false).widthIn(max = 620.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // The metronome shows it large on its own screen.
            if (viewModel.section != Section.METRONOME) Text(stringResource(R.string.bpm, bpm), style = MaterialTheme.typography.titleLarge, color = Ivory)
            Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                StepButton("−", stringResource(R.string.slower)) { viewModel.setBpm(bpm - 1) }
                Slider(
                    value = bpm.toFloat(),
                    onValueChange = { viewModel.setBpm(it.roundToInt()) },
                    valueRange = BPM_RANGE.first.toFloat()..BPM_RANGE.last.toFloat(),
                    colors = SliderDefaults.colors(inactiveTrackColor = Color(0xFF4A2E1C)),
                    modifier = Modifier.weight(1f).semantics { contentDescription = tempo },
                )
                StepButton("+", stringResource(R.string.faster)) { viewModel.setBpm(bpm + 1) }
            }
        }
        Box(Modifier.size(64.dp), Alignment.Center) {
            // Larger than the button without taking room: a translucent layer cuts at its edges.
            Canvas(Modifier.requiredSize(116.dp).graphicsLayer { alpha = if (effects) viewModel.pulse() else 0f }) {
                glow(center, size.width / 2, Ember, 1f)
            }
            IconButton(
                viewModel::togglePlay,
                Modifier
                    .size(64.dp)
                    .graphicsLayer {
                        val scale = if (effects) 1 + 0.07f * viewModel.pulse() else 1f
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFD08A), Amber, Color(0xFFE0661A)))),
            ) {
                Icon(
                    painterResource(if (playing) R.drawable.ic_stop else R.drawable.ic_play),
                    stringResource(if (playing) R.string.stop else R.string.play),
                    Modifier.size(34.dp), tint = Ink,
                )
            }
        }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, onClick: () -> Unit) {
    TextButton(onClick, Modifier.semantics { contentDescription = description }) {
        Text(symbol, style = MaterialTheme.typography.titleLarge)
    }
}
