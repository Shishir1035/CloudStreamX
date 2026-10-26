package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(model: AppModel) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Home", style = MaterialTheme.typography.headlineSmall)
            ProviderPicker(model.providers, model.provider, model::selectProvider)
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                model.providers.isEmpty() -> EmptyHint("No extensions installed yet.\nOpen Extensions, add a repository and install a provider.")
                model.homeLoading -> CircularProgressIndicator()
                model.homeRows.isEmpty() -> EmptyHint("This provider has no home page. Try Search.")
                else -> LazyColumn(Modifier.fillMaxSize()) { items(model.homeRows) { CardRow(it.name, it.cards, model::open) } }
            }
        }
    }
}

@Composable
fun EmptyHint(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(32.dp))
