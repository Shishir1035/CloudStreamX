package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.Settings

private val TypeFilters = listOf("Movie", "TvSeries", "Anime", "AnimeMovie", "OVA", "Cartoon", "Documentary", "AsianDrama", "Live", "Others")

@Composable
fun SearchScreen(model: AppModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                model.query, { model.query = it }, Modifier.weight(1f).focusRequester(focus), singleLine = true, shape = RoundedCornerShape(28.dp),
                placeholder = { Text("Search") }, leadingIcon = { AppIcon(AppIcons.Search, size = 20.dp) },
                trailingIcon = { if (model.query.isNotEmpty()) IconButton(model::clearSearch) { AppIcon(AppIcons.Close, size = 20.dp) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { model.search() }),
            )
            ProviderFilter(model)
        }
        if (model.searchedQuery.isNotEmpty()) TypeChips(model)
        if (model.searchPending > 0) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        when {
            model.providers.isEmpty() -> EmptyHint("Install a provider from Settings → Extensions first.")
            model.searchedQuery.isEmpty() -> SearchHistory(model)
            else -> {
                val shown = model.searchResults.filter { model.searchTypes.isEmpty() || it.type in model.searchTypes }.distinctBy { it.apiName + it.url }
                if (shown.isEmpty() && model.searchPending == 0) EmptyHint("No results for \"${model.searchedQuery}\".")
                else LazyVerticalGrid(GridCells.Adaptive(PosterWidth), Modifier.fillMaxSize(), state = model.searchGridState, contentPadding = PaddingValues(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(shown, key = { it.apiName + it.url }) { PosterCard(it, { model.open(it) }) }
                }
            }
        }
    }
}

@Composable
private fun TypeChips(model: AppModel) {
    val present = model.searchResults.mapNotNull { it.type }.toSet()
    Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TypeFilters.filter { it in present }.forEach { t ->
            FilterChip(t in model.searchTypes, { model.searchTypes = if (t in model.searchTypes) model.searchTypes - t else model.searchTypes + t }, { Text(t) })
        }
    }
}

@Composable
private fun ProviderFilter(model: AppModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlineIconButton(AppIcons.Filter, if (model.searchProviders.isEmpty()) "All providers" else "${model.searchProviders.size} providers", { open = true })
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(text = { Text("All providers") }, onClick = { model.searchProviders = emptySet() }, leadingIcon = { Checkbox(model.searchProviders.isEmpty(), null) })
            HorizontalDivider()
            model.providers.forEach { p ->
                val on = p in model.searchProviders
                DropdownMenuItem(text = { Text(p) }, onClick = { model.searchProviders = if (on) model.searchProviders - p else model.searchProviders + p }, leadingIcon = { Checkbox(on, null) })
            }
        }
    }
}

@Composable
private fun SearchHistory(model: AppModel) {
    val history = if (model.prefs[Settings.SearchSuggestions]) model.user.searchHistory else emptyList()
    if (history.isEmpty()) { EmptyHint("Type a title and press Enter."); return }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Recent searches", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(model::clearSearchHistory) { Text("Clear") }
            }
        }
        items(history) { q ->
            Row(Modifier.fillMaxWidth().clickable { model.search(q) }.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(AppIcons.Replay, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(q, Modifier.weight(1f))
                IconButton({ model.removeSearchHistory(q) }) { AppIcon(AppIcons.Close, size = 18.dp) }
            }
        }
    }
}
