package org.librefret.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.librefret.app.AppViewModel
import org.librefret.app.R
import org.librefret.app.Section

private const val SOURCE_CODE = "https://github.com/jmsalazardev/librefret"

/** The tools that are opened for a moment, and what is about the app itself. */
@Composable
fun MoreScreen(viewModel: AppViewModel) {
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    Text(
        stringResource(R.string.section_more), Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        style = MaterialTheme.typography.displaySmall, color = Ivory,
    )
    Panes(LocalWindowLayout.current.wide, first = {
        Group(stringResource(R.string.tools)) {
            Entry(R.drawable.ic_tuner, stringResource(R.string.section_tuner), stringResource(R.string.tuner_summary)) { viewModel.open(Section.TUNER) }
            Entry(R.drawable.ic_metronome, stringResource(R.string.metronome), stringResource(R.string.metronome_summary)) { viewModel.open(Section.METRONOME) }
            Entry(R.drawable.ic_circle, stringResource(R.string.circle_of_fifths), stringResource(R.string.circle_summary)) { viewModel.open(Section.CIRCLE) }
        }
    }, second = {
        Group(stringResource(R.string.application)) {
            Entry(R.drawable.ic_settings, stringResource(R.string.settings), stringResource(R.string.settings_summary)) { showSettings = true }
            Entry(R.drawable.ic_about, stringResource(R.string.about_title), stringResource(R.string.about_summary)) { showAbout = true }
        }
    })
    if (showSettings) SettingsDialog(viewModel) { showSettings = false }
    if (showAbout) AboutDialog { showAbout = false }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Panel {
        Text(title, Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.labelMedium, color = Muted)
        content()
    }
}

@Composable
private fun Entry(@DrawableRes icon: Int, title: String, summary: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(28.dp), Amber)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Ivory)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = Muted)
    }
}

@Composable
private fun AboutDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.close)) } },
        // Without a browser there is nothing to open.
        dismissButton = { TextButton({ runCatching { links.openUri(SOURCE_CODE) }.getOrDefault(Unit) }) { Text(stringResource(R.string.source_code)) } },
        title = { Text("${stringResource(R.string.app_name)} $version", style = MaterialTheme.typography.headlineSmall) },
        text = { Text(stringResource(R.string.about), style = MaterialTheme.typography.bodyLarge, color = Ivory) },
    )
}

@Composable
fun BackButton(viewModel: AppViewModel) {
    IconButton(viewModel::back) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = Muted)
    }
}

/** The name of a tool, and the way out of it. */
@Composable
fun ToolHeader(viewModel: AppViewModel, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BackButton(viewModel)
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Ivory)
    }
}
