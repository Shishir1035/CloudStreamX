package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@Composable
fun SearchScreen(model: AppModel) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                model.query, { model.query = it }, Modifier.weight(1f), singleLine = true, label = { Text("Search all providers") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { model.search() }),
            )
            Button(onClick = model::search, enabled = model.providers.isNotEmpty()) { Text("Search") }
        }
        if (model.searchPending > 0) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        when {
            model.providers.isEmpty() -> EmptyHint("Install a provider from Extensions first.")
            model.searchResults.isEmpty() && model.searchPending == 0 -> EmptyHint(if (model.query.isBlank()) "Type a title and press Enter." else "No results.")
            else -> LazyColumn(Modifier.fillMaxSize()) { items(model.searchResults, key = { it.provider }) { CardRow(it.provider, it.cards, model::open) } }
        }
    }
}
