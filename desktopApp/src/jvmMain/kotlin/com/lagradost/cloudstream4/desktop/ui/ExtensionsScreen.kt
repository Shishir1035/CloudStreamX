package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.repo.PluginListing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val OFFICIAL_REPO = "https://raw.githubusercontent.com/recloudstream/extensions/refs/heads/master/repo.json"

@Composable
fun ExtensionsScreen(model: AppModel) {
    val ext = model.extensions
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var repos by remember { mutableStateOf(ext.repositories()) }
    var installed by remember { mutableStateOf(ext.installed()) }
    var available by remember { mutableStateOf<List<PluginListing>?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }

    fun refresh() { repos = ext.repositories(); installed = ext.installed(); model.refreshProviders() }
    fun reload() { scope.launch { available = null; available = withContext(Dispatchers.IO) { ext.available() } } }
    LaunchedEffect(Unit) { reload() }

    fun run(label: String, reloadList: Boolean = false, work: () -> String?) {
        busy = label
        scope.launch {
            val note = withContext(Dispatchers.IO) { runCatching(work).getOrElse { "$label failed: ${it.message}" } }
            busy = null; refresh(); note?.let { model.message = it }
            if (reloadList) reload()
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Extensions", style = MaterialTheme.typography.headlineSmall) }
        item {
            Text(
                "Extensions are programs from third parties and run with your user's permissions. Only add repositories you trust.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), singleLine = true, label = { Text("Repository URL or shortcode") })
                Button(enabled = input.isNotBlank() && busy == null, onClick = {
                    run("Add repository", reloadList = true) {
                        ext.addRepository(input)?.let { input = ""; "Added ${it.name}" } ?: "Could not read a repository from that link"
                    }
                }) { Text("Add") }
            }
        }
        busy?.let { item { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp)); Text("  $it…") } } }
        item { Text("Repositories", style = MaterialTheme.typography.titleMedium) }
        if (repos.isEmpty()) item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("None yet.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(enabled = busy == null, onClick = { run("Add official repository", reloadList = true) { ext.addRepository(OFFICIAL_REPO)?.let { "Added ${it.name}" } ?: "Could not reach the official repository" } }) { Text("Add official repository") }
            }
        }
        items(repos, key = { it.url }) { repo ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(repo.name)
                    Text(repo.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(enabled = busy == null, onClick = { run("Remove ${repo.name}", reloadList = true) { ext.removeRepository(repo); null } }) { Text("Remove") }
            }
        }
        item { HorizontalDivider() }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Available plugins", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = ::reload) { Text("Refresh") }
            }
        }
        val list = available
        if (list == null) item { CircularProgressIndicator() }
        else items(list.distinctBy { it.repository.url + it.plugin.internalName }, key = { it.repository.url + it.plugin.internalName }) { l ->
            val have = installed.firstOrNull { it.internalName == l.plugin.internalName && it.repositoryUrl == l.repository.url }
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(l.plugin.name)
                        Text(listOfNotNull("v${l.plugin.version}", l.plugin.language, l.plugin.tvTypes?.joinToString(), l.plugin.description).joinToString("  •  "),
                            style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    model.pluginErrors[l.plugin.internalName]?.takeIf { have != null }?.let { err -> Text("Failed to load: $err", Modifier.weight(1f).padding(end = 12.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
                    when {
                        l.plugin.status == 0 -> Text("Down")
                        have == null -> Button(enabled = busy == null, onClick = { run("Install ${l.plugin.name}") { ext.install(l); "Installed ${l.plugin.name}" } }) { Text("Install") }
                        have.version < l.plugin.version -> Button(enabled = busy == null, onClick = { run("Update ${l.plugin.name}") { ext.install(l); "Updated ${l.plugin.name}" } }) { Text("Update") }
                        else -> TextButton(enabled = busy == null, onClick = { run("Remove ${l.plugin.name}") { ext.uninstall(have); null } }) { Text("Uninstall") }
                    }
                }
            }
        }
    }
}
