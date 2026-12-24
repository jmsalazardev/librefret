package org.librefret.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.librefret.app.AppViewModel
import org.librefret.app.R
import org.librefret.app.Section
import org.librefret.app.training.Pillar
import org.librefret.app.training.SESSIONS
import org.librefret.app.training.sessionMinutes
import kotlin.math.ceil

/** The session that comes next, ready to start. */
@Composable
fun SessionCard(viewModel: AppViewModel) {
    val type = MaterialTheme.typography
    val short = viewModel.settings.shortSession
    val number = viewModel.progress.nextSession
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Picker(
                stringResource(R.string.session), stringResource(R.string.session_number, number % SESSIONS.size + 1),
                SESSIONS.indices.toList(), { stringResource(R.string.session_number, it + 1) }, type.titleLarge, Ivory,
            ) { viewModel.progress.nextSession = number - number % SESSIONS.size + it }
            Spacer(Modifier.weight(1f))
            Segments(
                listOf(false, true).map { stringResource(R.string.minutes, sessionMinutes(it).sum()) }, if (short) 1 else 0,
                { viewModel.update { copy(shortSession = it == 1) } }, Modifier.width(168.dp),
            )
        }
        for ((task, minutes) in SESSIONS[number % SESSIONS.size].zip(sessionMinutes(short))) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(task.title), style = type.titleMedium, color = Ivory)
                    Text(stringResource(task.pillar.title), style = type.labelMedium, color = Muted)
                }
                Text(stringResource(R.string.minutes, minutes), style = type.titleMedium, color = Amber)
            }
        }
        BigButton(stringResource(R.string.start_session), Modifier.fillMaxWidth(), viewModel::startSession)
    }
}

/** What to do now and for how long. It stays on top of every section during the session. */
@Composable
fun SessionPanel(viewModel: AppViewModel) {
    val session = viewModel.session ?: return
    val task = session.task
    val type = MaterialTheme.typography
    val goals = stringArrayResource(task.goals)
    Panel {
        Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.session_step, stringResource(task.pillar.title), session.step + 1, session.tasks.size),
                    style = type.labelMedium, color = Muted,
                )
                Text(stringResource(task.title), style = type.titleLarge, color = Ivory)
            }
            val left = ceil(session.left).toInt()
            Text(
                if (session.timeUp) stringResource(R.string.time_up) else "%d:%02d".format(left / 60, left % 60),
                style = type.headlineSmall, color = if (session.timeUp) Spark else if (session.paused) Muted else Amber,
            )
        }
        // While an exercise plays, the room is for the neck and the tab.
        if (viewModel.playing && viewModel.section == Section.PRACTICE && !session.timeUp) return@Panel
        Text(
            if (session.timeUp) stringResource(task.check) else goals[session.goal % goals.size],
            Modifier.padding(horizontal = 6.dp), style = type.bodyLarge, color = Ivory,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(viewModel::endSession) { Text(stringResource(R.string.leave)) }
            if (!session.timeUp) {
                TextButton(viewModel::pauseSession) { Text(stringResource(if (session.paused) R.string.resume else R.string.pause)) }
                TextButton(viewModel::nextGoal) { Text(stringResource(R.string.another_goal)) }
            }
            Spacer(Modifier.weight(1f))
            val last = session.step == session.tasks.lastIndex
            BigButton(stringResource(if (last) R.string.finish else R.string.next), onClick = viewModel::nextTask)
        }
    }
}

/** Minutes of every pillar, against the one with the most, to see which are left behind. */
@Composable
fun PillarBalance(viewModel: AppViewModel) {
    val progress = viewModel.progress
    val most = Pillar.entries.maxOf { progress.secondsOf(it) }
    if (most == 0f) return
    val type = MaterialTheme.typography
    Panel {
        Text(stringResource(R.string.balance), Modifier.padding(horizontal = 6.dp), style = type.titleLarge, color = Ivory)
        for (pillar in Pillar.entries) {
            val seconds = progress.secondsOf(pillar)
            Row(Modifier.padding(horizontal = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Text(stringResource(pillar.title), Modifier.width(104.dp), style = type.titleMedium, color = Muted, maxLines = 1)
                LinearProgressIndicator({ seconds / most }, Modifier.weight(1f), color = Amber, trackColor = Ink, drawStopIndicator = {})
                Text(stringResource(R.string.minutes, (seconds / 60).toInt()), style = type.titleMedium, color = Ivory)
            }
        }
    }
}
