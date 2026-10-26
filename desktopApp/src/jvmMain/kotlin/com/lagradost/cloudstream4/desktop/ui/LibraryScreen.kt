package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab as MaterialTab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.WatchStatus
import com.lagradost.cloudstream4.desktop.catalog.Card

private enum class LibrarySort(val label: String) { Recent("Recently added"), AZ("A → Z"), ZA("Z → A"), Rating("Rating") }

private data class LibraryTab(val label: String, val cards: List<Card>)

@Composable
fun LibraryScreen(model: AppModel) {
    var selected by remember { mutableStateOf(0) }
    var sort by remember { mutableStateOf(LibrarySort.Recent) }
    var filter by remember { mutableStateOf("") }
    val user = model.user
    val tabs = WatchStatus.entries.filter { it != WatchStatus.None }.map { s ->
        LibraryTab(s.label, user.bookmarks.filter { it.status == s.name }.sortedByDescending { it.at }.map { it.card.toCard() })
    } + LibraryTab("Favorites", user.favorites.map { it.toCard() }) + LibraryTab("History", user.history.map { it.card.toCard() })
    val tab = tabs[selected.coerceIn(0, tabs.lastIndex)]
    val cards = tab.cards
        .filter { filter.isBlank() || it.name.contains(filter, ignoreCase = true) }
        .let { list ->
            when (sort) {
                LibrarySort.Recent -> list
                LibrarySort.AZ -> list.sortedBy { it.name.lowercase() }
                LibrarySort.ZA -> list.sortedByDescending { it.name.lowercase() }
                LibrarySort.Rating -> list.sortedByDescending { it.score ?: 0.0 }
            }
        }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Library", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(end = 8.dp))
            OutlinedTextField(filter, { filter = it }, Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(24.dp), placeholder = { Text("Filter library") }, leadingIcon = { AppIcon(AppIcons.Search, size = 20.dp) })
            SortMenu(sort) { sort = it }
        }
        PrimaryScrollableTabRow(selected.coerceIn(0, tabs.lastIndex), edgePadding = 12.dp, containerColor = MaterialTheme.colorScheme.background) {
            tabs.forEachIndexed { i, t -> MaterialTab(selected == i, { selected = i }, text = { Text("${t.label} (${t.cards.size})") }) }
        }
        if (cards.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyHint(if (tab.cards.isEmpty()) "Nothing in ${tab.label} yet.\nUse the bookmark button on a title to add it here." else "No matches.")
        } else LazyVerticalGrid(GridCells.Adaptive(PosterWidth), Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(cards.distinctBy { it.apiName + it.url }, key = { it.apiName + it.url }) { PosterCard(it, { model.open(it) }) }
        }
    }
}

@Composable
private fun SortMenu(sort: LibrarySort, onSelect: (LibrarySort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlineIconButton(AppIcons.Sort, sort.label, { open = true })
        DropdownMenu(open, { open = false }) { LibrarySort.entries.forEach { s -> DropdownMenuItem(text = { Text(s.label) }, onClick = { open = false; onSelect(s) }) } }
    }
}
