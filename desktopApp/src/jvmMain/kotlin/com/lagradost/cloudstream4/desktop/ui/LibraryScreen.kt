package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun LibraryScreen(model: AppModel) {
    val favorites = model.user.favorites.map { it.toCard() }
    val history = model.user.history.map { it.card.toCard() }
    Column(Modifier.fillMaxSize()) {
        Text("Library", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(16.dp))
        if (favorites.isEmpty() && history.isEmpty()) {
            EmptyHint("Nothing here yet. Open a title and tap the star to save it; watched titles show up under Continue watching.")
        } else LazyColumn(Modifier.fillMaxSize()) {
            if (history.isNotEmpty()) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Continue watching", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp))
                    TextButton(onClick = model::clearHistory) { Text("Clear") }
                }
                CardRow("", history, model::open)
            }
            if (favorites.isNotEmpty()) item { CardRow("Favorites", favorites, model::open) }
        }
    }
}
