package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val OFFICIAL_REPO_URL = "https://raw.githubusercontent.com/recloudstream/extensions/refs/heads/master/repo.json"

/** First-run walkthrough: welcome and legal note, theme, then adding a repository. Shown until finished or skipped. */
@Composable
fun SetupWizard(model: AppModel) {
    if (model.prefs[Settings.SetupDone]) return
    var step by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var repoAdded by remember { mutableStateOf(model.extensions.repositories().isNotEmpty()) }
    val scope = rememberCoroutineScope()
    fun finish() { model.prefs[Settings.SetupDone] = true }
    AlertDialog(
        onDismissRequest = {},
        modifier = Modifier.widthIn(min = 460.dp),
        title = { Text(listOf("Welcome to CloudStreamX", "Pick a look", "Add a repository")[step]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (step) {
                    0 -> {
                        Text("CloudStreamX is a media player front-end. It does not host or provide any content: sources come from extensions you add yourself.")
                        Text("Extensions are third-party programs that run on your computer, so only add repositories you trust.", color = MaterialTheme.colorScheme.error)
                    }
                    1 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectableThemes.take(4).forEach { t -> FilterChip(model.prefs[Settings.Theme] == t.name, { model.setTheme(t.name) }, { Text(t.name) }) }
                    }
                    else -> {
                        Text("Repositories list the extensions you can install. The official repository is a safe start; you can add others later under Settings → Extensions.")
                        if (repoAdded) Text("A repository is already added. Install extensions from Settings → Extensions.", color = MaterialTheme.colorScheme.primary)
                        else OutlinedButton(enabled = !busy, onClick = {
                            busy = true
                            scope.launch {
                                val added = withContext(Dispatchers.IO) { model.extensions.addRepository(OFFICIAL_REPO_URL) }
                                busy = false; repoAdded = added != null
                                if (added == null) model.message = "Could not reach the official repository"
                            }
                        }) { Text(if (busy) "Adding…" else "Add the official repository") }
                    }
                }
            }
        },
        confirmButton = {
            if (step < 2) Button({ step++ }) { Text("Next") }
            else Button({ finish(); model.tab = Tab.Settings; model.settingsPage = if (repoAdded) SettingsPage.Extensions else null }) { Text(if (repoAdded) "Browse extensions" else "Finish") }
        },
        dismissButton = { TextButton({ finish() }) { Text("Skip") } },
    )
}
