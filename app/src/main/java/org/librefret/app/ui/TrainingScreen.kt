package org.librefret.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.librefret.app.AppViewModel
import org.librefret.app.R
import org.librefret.app.music.pitchName
import org.librefret.app.training.EarLevel
import org.librefret.app.training.EarMode
import org.librefret.app.training.EarQuiz
import org.librefret.app.training.NoteQuiz
import org.librefret.app.training.Progress

@Composable
fun TrainingScreen(viewModel: AppViewModel, effects: Boolean) {
    var lastScore by remember { mutableStateOf<Int?>(null) }
    val notes = viewModel.noteQuiz
    val ear = viewModel.earQuiz
    when {
        notes != null -> NoteQuizView(viewModel, notes, effects) { lastScore = it }
        ear != null -> EarQuizView(viewModel, ear)
        else -> TrainingMenu(viewModel, lastScore)
    }
}

@Composable
private fun TrainingMenu(viewModel: AppViewModel, lastScore: Int?) {
    val settings = viewModel.settings
    val progress = viewModel.progress
    val type = MaterialTheme.typography
    val today = progress.today

    KeyPickers(viewModel)
    if (!viewModel.inSession) SessionCard(viewModel)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val streak = progress.log.streak(today)
        Stat(pluralStringResource(R.plurals.days, streak, streak), stringResource(R.string.streak), Modifier.weight(1f))
        Stat(stringResource(R.string.minutes, (progress.log.secondsOn(today) / 60).toInt()), stringResource(R.string.today), Modifier.weight(1f))
        Stat(stringResource(R.string.minutes, (progress.log.total / 60).toInt()), stringResource(R.string.total), Modifier.weight(1f))
    }
    val listen = rememberListen(viewModel) { if (viewModel.listening) viewModel.startNoteQuiz() }
    Panes(!LocalWindowLayout.current.compact, first = {
        Panel {
            Heading(stringResource(R.string.find_notes), progress.record(Progress.NOTES))
            Text(stringResource(R.string.find_notes_help), style = type.bodyLarge, color = Muted)
            if (lastScore != null) Text(stringResource(R.string.last_score, lastScore), style = type.titleMedium, color = Spark)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton(stringResource(R.string.on_screen), Modifier.weight(1f), viewModel::startNoteQuiz)
                BigButton(stringResource(R.string.with_guitar), Modifier.weight(1f), listen)
            }
            if (viewModel.microphoneFailed) Text(stringResource(R.string.microphone_failed), color = Wrong)
        }
    }, second = {
        Panel {
            Heading(stringResource(R.string.ear_training), progress.record(Progress.EAR))
            Text(stringResource(R.string.ear_training_help), style = type.bodyLarge, color = Muted)
            Segments(
                listOf(R.string.level_easy, R.string.level_medium, R.string.level_hard, R.string.level_all).map { stringResource(it) },
                settings.earLevel.ordinal, { viewModel.update { copy(earLevel = EarLevel.entries[it]) } }, Modifier.fillMaxWidth(),
            )
            Segments(
                listOf(R.string.ascending, R.string.descending, R.string.together).map { stringResource(it) },
                settings.earMode.ordinal, { viewModel.update { copy(earMode = EarMode.entries[it]) } }, Modifier.fillMaxWidth(),
            )
            BigButton(stringResource(R.string.start), Modifier.fillMaxWidth(), viewModel::startEarQuiz)
        }
    })
    if (!viewModel.inSession) PillarBalance(viewModel)
}

@Composable
private fun Heading(title: String, record: Int) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Ivory)
        if (record > 0) Text(stringResource(R.string.record, "$record"), style = MaterialTheme.typography.bodyMedium, color = Amber)
    }
}

@Composable
private fun Stat(value: String, name: String, modifier: Modifier = Modifier) {
    Box(modifier) {
        Panel {
            Text(value, style = MaterialTheme.typography.titleLarge, color = Amber, maxLines = 1)
            Text(name, style = MaterialTheme.typography.labelMedium, color = Muted, maxLines = 1)
        }
    }
}

@Composable
private fun NoteQuizView(viewModel: AppViewModel, quiz: NoteQuiz, effects: Boolean, onEnd: (Int) -> Unit) {
    val settings = viewModel.settings
    val type = MaterialTheme.typography
    var left by remember { mutableFloatStateOf(NoteQuiz.SECONDS.toFloat()) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (left > 0) withFrameNanos { left = NoteQuiz.SECONDS - (it - start) / 1e9f }
        onEnd(viewModel.endNoteQuiz(NoteQuiz.SECONDS - left.coerceAtLeast(0f)))
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(stringResource(R.string.score, quiz.score), style = type.headlineSmall, color = Amber)
        Text(stringResource(R.string.in_a_row, quiz.streak), style = type.titleMedium, color = Muted)
        TextButton({ onEnd(viewModel.endNoteQuiz(NoteQuiz.SECONDS - left.coerceAtLeast(0f))) }) { Text(stringResource(R.string.finish)) }
    }
    LinearProgressIndicator(
        { (left / NoteQuiz.SECONDS).coerceIn(0f, 1f) }, Modifier.fillMaxWidth(),
        color = if (left < 10) Wrong else Amber, trackColor = PanelColor, drawStopIndicator = {},
    )
    Panel {
        val string = quiz.target.string
        Text(
            pitchName(quiz.target.midi, settings.solfege), Modifier.align(Alignment.CenterHorizontally),
            style = type.displaySmall.copy(fontSize = type.displaySmall.fontSize * 2), color = Spark,
        )
        Text(
            stringResource(R.string.on_string, 6 - string, settings.tuning.names(settings.solfege)[string]),
            Modifier.align(Alignment.CenterHorizontally), style = type.headlineSmall, color = Ivory,
        )
        if (viewModel.listening) {
            val heard = viewModel.pitch?.let { pitchName(it.midi, settings.solfege) } ?: "…"
            Text(
                stringResource(R.string.heard, heard), Modifier.align(Alignment.CenterHorizontally),
                style = type.titleMedium, color = Muted,
            )
        }
    }
    Panel {
        Fretboard(
            0..NoteQuiz.LAST_FRET, settings.tuning, settings.leftHanded, scene = Unit,
            style = { if (it == quiz.wrong) NoteStyle.WRONG else null },
            label = { pitchName(it, settings.solfege) },
            description = stringResource(R.string.find_notes_help),
            effects = effects,
            onTap = { if (!viewModel.listening) viewModel.answerNote(it) },
            hits = { viewModel.hits },
            frame = { viewModel.frame },
            minCell = 26.dp,
        )
    }
}

@Composable
private fun EarQuizView(viewModel: AppViewModel, quiz: EarQuiz) {
    val type = MaterialTheme.typography
    val answer = quiz.answer
    // Close enough together to reach on a tablet.
    Column(Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 640.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("${quiz.right} / ${quiz.total}", style = type.headlineSmall, color = Amber)
            Text(stringResource(R.string.in_a_row, quiz.streak), style = type.titleMedium, color = Muted)
            TextButton(viewModel::closeEarQuiz) { Text(stringResource(R.string.finish)) }
        }
        Panel {
            Text(
                when (answer) {
                    null -> stringResource(R.string.which_interval)
                    quiz.interval -> stringResource(R.string.correct)
                    else -> stringResource(R.string.it_was, stringResource(INTERVAL_TITLES[quiz.interval - 1]))
                },
                style = type.headlineSmall, color = if (answer == null) Ivory else if (answer == quiz.interval) Spark else Wrong,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton(stringResource(R.string.listen_again), Modifier.weight(1f), viewModel::playInterval)
                if (answer != null) BigButton(stringResource(R.string.next), Modifier.weight(1f), viewModel::nextInterval)
            }
        }
        for (pair in quiz.level.intervals.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (semitones in pair) {
                val color = when {
                    answer == null -> null
                    semitones == quiz.interval -> Spark
                    semitones == answer -> Wrong
                    else -> null
                }
                Pad(Modifier.weight(1f), color, { viewModel.answerInterval(semitones) }) {
                    Text(stringResource(INTERVAL_TITLES[semitones - 1]), style = type.titleMedium, color = if (color != null) Ink else Ivory)
                }
            }
        }
    }
}
