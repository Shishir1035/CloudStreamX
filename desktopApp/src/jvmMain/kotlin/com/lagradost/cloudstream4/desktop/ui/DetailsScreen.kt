package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.catalog.Details
import com.lagradost.cloudstream4.desktop.catalog.EpisodeItem

@Composable
fun DetailsScreen(model: AppModel) {
    val card = model.detailsCard ?: return
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = model::closeDetails) { Text("Back") }
            OutlinedButton(onClick = { model.toggleFavorite(card) }) { Text(if (model.isFavorite(card)) "★ Saved" else "☆ Save") }
        }
        val d = model.details
        when {
            model.detailsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            d == null -> EmptyHint("Could not load ${card.name}.")
            else -> DetailsBody(d, model)
        }
    }
    if (model.linksLoading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    model.linkChoice?.let { choice ->
        AlertDialog(
            onDismissRequest = { model.linkChoice = null },
            confirmButton = { TextButton(onClick = { model.linkChoice = null }) { Text("Cancel") } },
            title = { Text("Choose a source") },
            text = {
                LazyColumn {
                    items(choice.links.links) { link ->
                        Column(Modifier.fillMaxWidth().clickable { model.start(choice, link) }.padding(vertical = 8.dp)) {
                            Text("${link.source}  •  ${if (link.quality > 0) "${link.quality}p" else "auto"}  •  ${link.type}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(link.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                    }
                }
            },
        )
    }
}

@Composable
private fun DetailsBody(d: Details, model: AppModel) {
    val seasons = d.episodes.mapNotNull { it.season }.distinct().sorted()
    var season by remember(d.url) { mutableStateOf(seasons.firstOrNull()) }
    val shown = if (season == null) d.episodes else d.episodes.filter { it.season == season }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item {
            Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                RemoteImage(d.posterUrl, Modifier.width(180.dp).size(180.dp, 270.dp).clip(RoundedCornerShape(8.dp)), d.posterHeaders)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(d.name, style = MaterialTheme.typography.headlineMedium)
                    Text(listOfNotNull(d.type, d.year?.toString(), d.apiName).joinToString("  •  "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (d.tags.isNotEmpty()) Text(d.tags.take(8).joinToString(", "), style = MaterialTheme.typography.labelMedium)
                    d.plot?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis) }
                    if (d.isSingle) d.episodes.firstOrNull()?.let { Button(onClick = { model.play(it) }) { Text("Play") } }
                }
            }
        }
        if (seasons.size > 1) item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { seasons.forEach { s -> FilterChip(season == s, { season = s }, { Text("Season $s") }) } }
        }
        if (!d.isSingle) items(shown) { EpisodeRow(it) { ep -> model.play(ep) } }
    }
}

@Composable
private fun EpisodeRow(ep: EpisodeItem, onPlay: (EpisodeItem) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onPlay(ep) }.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        ep.posterUrl?.let { RemoteImage(it, Modifier.width(120.dp).size(120.dp, 68.dp).clip(RoundedCornerShape(6.dp))) }
        Column(Modifier.weight(1f)) {
            Text(listOfNotNull(ep.episode?.let { "E$it" }, ep.name).joinToString("  ").ifBlank { "Episode" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ep.description?.let { Text(it, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Text("▶")
    }
}
