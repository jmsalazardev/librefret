package org.librefret.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.librefret.app.AppViewModel
import org.librefret.app.R
import org.librefret.app.music.Tuning

@Composable
fun SettingsDialog(viewModel: AppViewModel, onClose: () -> Unit) {
    val settings = viewModel.settings
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.close)) } },
        title = { Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp)) {
                TuningPicker(viewModel)
                Option(stringResource(R.string.left_handed), settings.leftHanded) { viewModel.update { copy(leftHanded = it) } }
                Option("Do Re Mi", settings.solfege) { viewModel.update { copy(solfege = it) } }
                Option(stringResource(R.string.effects), settings.effects) { viewModel.update { copy(effects = it) } }
                if (Build.VERSION.SDK_INT >= 33) {
                    TextButton({
                        context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                    }) { Text(stringResource(R.string.language)) }
                }
                Text(stringResource(R.string.about), style = MaterialTheme.typography.bodyMedium, color = Muted)
            }
        },
    )
}

@Composable
fun TuningPicker(viewModel: AppViewModel) {
    val settings = viewModel.settings
    Column {
        Text(stringResource(R.string.tuning), style = MaterialTheme.typography.labelMedium, color = Muted)
        Picker(
            stringResource(R.string.tuning), stringResource(settings.tuning.title), Tuning.entries,
            { "${stringResource(it.title)}  ·  ${it.names(settings.solfege).joinToString(" ")}" },
            MaterialTheme.typography.titleLarge, Amber,
        ) { viewModel.update { copy(tuning = it) } }
    }
}

@Composable
private fun Option(name: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).toggleable(on, role = Role.Switch, onValueChange = onChange),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        Text(name, style = MaterialTheme.typography.titleMedium, color = Ivory)
        Switch(on, null)
    }
}
