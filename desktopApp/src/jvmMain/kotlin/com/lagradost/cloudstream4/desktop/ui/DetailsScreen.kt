package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.Settings
import com.lagradost.cloudstream4.desktop.catalog.Card
import com.lagradost.cloudstream4.desktop.catalog.Details
import com.lagradost.cloudstream4.desktop.catalog.EpisodeItem
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun DetailsScreen(model: AppModel) {
    val card = model.detailsCard ?: return
    val d = model.details
    Box(Modifier.fillMaxSize()) {
        when {
            model.detailsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            d == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EmptyHint("Could not load ${card.name}.") }
            else -> DetailsBody(card, d, model)
        }
        IconButton(model::closeDetails, Modifier.padding(12.dp).clip(CircleShape).background(Color(0x99000000))) { AppIcon(AppIcons.Back, tint = Color.White) }
        if (model.linksLoading) Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    }
    model.linkChoice?.let { choice -> SourceDialog(model, choice) }
}

@Composable
private fun DetailsBody(card: Card, d: Details, model: AppModel) {
    val seasons = d.episodes.mapNotNull { it.season }.distinct().sorted()
    var season by remember(d.url) { mutableStateOf(seasons.firstOrNull()) }
    var dub by remember(d.url) { mutableStateOf(d.dubStatuses.firstOrNull()) }
    var newestFirst by remember(d.url) { mutableStateOf(false) }
    var expandPlot by remember(d.url) { mutableStateOf(false) }
    val shown = d.episodes
        .filter { (season == null || it.season == season) && (dub == null || it.dubStatus == null || it.dubStatus == dub) }
        .let { if (newestFirst) it.reversed() else it }
    val resume = model.resumeEpisode(card, d.episodes)
    val resumeProgress = resume?.let { model.progressOf(card, it) }

    LazyColumn(Modifier.fillMaxSize(), state = model.detailsListState) {
        item {
            Box(Modifier.fillMaxWidth()) {
                RemoteImage(d.backdropUrl ?: d.posterUrl, Modifier.fillMaxWidth().height(420.dp), d.posterHeaders, displaySize = 1280.dp)
                Box(Modifier.fillMaxWidth().height(420.dp).background(Brush.verticalGradient(0f to Color(0x66000000), 0.5f to Color(0xCC000000).copy(alpha = 0.5f), 1f to MaterialTheme.colorScheme.background)))
                Row(Modifier.padding(start = 28.dp, top = 80.dp, end = 28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    RemoteImage(d.posterUrl, Modifier.size(200.dp, 300.dp).clip(RoundedCornerShape(10.dp)), d.posterHeaders, displaySize = 300.dp)
                    Column(Modifier.widthIn(max = 700.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(d.name, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            d.year?.let { Text(it.toString()) }
                            d.durationMinutes?.let { Text("$it min") }
                            d.score?.takeIf { it > 0 }?.let { Row(verticalAlignment = Alignment.CenterVertically) { AppIcon(AppIcons.KidStar, size = 14.dp, tint = Color(0xFFFFC107)); Text(" %.1f".format(it)) } }
                            d.contentRating?.let { Text(it, Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0x55FFFFFF)).padding(horizontal = 6.dp)) }
                            d.status?.let { Text(it) }
                            Text(d.type, color = MaterialTheme.colorScheme.primary)
                        }
                        if (d.tags.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { d.tags.take(8).forEach { Text(it, Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x33FFFFFF)).padding(horizontal = 10.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium) } }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            resume?.let { r ->
                                WhiteIconButton(AppIcons.Play, playLabel(d, r, resumeProgress?.let { it.positionMs > 0 && !it.watched } == true), { model.play(r) })
                            }
                            BookmarkMenu(model, card)
                            IconButton({ model.toggleFavorite(card) }) { AppIcon(if (model.isFavorite(card)) AppIcons.Favorite else AppIcons.FavoriteOutline, tint = if (model.isFavorite(card)) Color(0xFFFF5252) else LocalContentColorFallback()) }
                            if (!d.isSingle) IconButton({ model.toggleSubscription(card) }) { AppIcon(AppIcons.Notifications, tint = if (model.isSubscribed(card)) MaterialTheme.colorScheme.primary else LocalContentColorFallback()) }
                            IconButton({ model.share(card) }) { AppIcon(AppIcons.Share) }
                            d.trailers.firstOrNull()?.takeIf { model.prefs[Settings.ShowTrailers] }?.let { t -> OutlineIconButton(AppIcons.Play, "Trailer", { model.playTrailer(t) }) }
                        }
                        d.plot?.let { plot ->
                            Text(plot, style = MaterialTheme.typography.bodyMedium, maxLines = if (expandPlot) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { expandPlot = !expandPlot })
                        }
                    }
                }
            }
        }
        if (d.actors.isNotEmpty() && model.prefs[Settings.ShowCast]) item {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text("Cast", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 28.dp, bottom = 8.dp))
                LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(d.actors) { a ->
                        Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            RemoteImage(a.image, Modifier.size(64.dp).clip(CircleShape), displaySize = 64.dp)
                            Text(a.name, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            a.role?.let { Text(it, style = MaterialTheme.typography.labelSmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
        if (!d.isSingle && d.episodes.isNotEmpty()) {
            item {
                Row(Modifier.padding(horizontal = 28.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Episodes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${shown.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (seasons.size > 1) SeasonPicker(seasons, season, d.seasonNames) { season = it }
                    d.dubStatuses.forEach { s -> FilterChip(dub == s, { dub = s }, { Text(s) }) }
                    Box(Modifier.weight(1f))
                    IconButton({ newestFirst = !newestFirst }) { AppIcon(AppIcons.Sort) }
                }
            }
            // Providers sometimes repeat episode ids, so rows are positional instead of keyed
            items(shown.size) { i -> EpisodeRow(card, shown[i], model) }
        }
        if (d.recommendations.isNotEmpty()) item { CardRow("Recommended", d.recommendations, model::open) }
        item { Box(Modifier.height(32.dp)) }
    }
}

@Composable
private fun LocalContentColorFallback() = androidx.compose.material3.LocalContentColor.current

private fun playLabel(d: Details, ep: EpisodeItem, resuming: Boolean): String {
    if (d.isSingle) return if (resuming) "Resume" else "Play"
    val tag = listOfNotNull(ep.season?.let { "S$it" }, ep.episode?.let { "E$it" }).joinToString(":")
    return (if (resuming) "Resume " else "Play ") + tag
}

@Composable
private fun SeasonPicker(seasons: List<Int>, selected: Int?, names: Map<Int, String>, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }) { Text(selected?.let { names[it] ?: "Season $it" } ?: "Season") }
        DropdownMenu(open, { open = false }) { seasons.forEach { s -> DropdownMenuItem(text = { Text(names[s] ?: "Season $s") }, onClick = { open = false; onSelect(s) }) } }
    }
}

@Composable
private fun EpisodeRow(card: Card, ep: EpisodeItem, model: AppModel) {
    val progress = model.progressOf(card, ep)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)).clickable { model.play(ep) }.padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(144.dp, 81.dp).clip(RoundedCornerShape(8.dp))) {
            RemoteImage(ep.posterUrl, Modifier.fillMaxSize(), displaySize = 144.dp)
            Box(Modifier.align(Alignment.Center).size(34.dp).clip(CircleShape).background(Color(0x99000000)), contentAlignment = Alignment.Center) { AppIcon(AppIcons.Play, size = 22.dp, tint = Color.White) }
            if (progress != null && progress.fraction > 0f) LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(listOfNotNull(ep.episode?.let { "$it." }, ep.name ?: "Episode").joinToString(" "), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(ep.runtimeMinutes?.let { "$it min" }, ep.airDate?.let { SimpleDateFormat("MMM d, yyyy").format(Date(if (it < 10_000_000_000L) it * 1000 else it)) }, ep.score?.takeIf { it > 0 }?.let { "★ %.1f".format(it) }).joinToString("  •  ")
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ep.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (progress?.watched == true) AppIcon(AppIcons.Check, tint = MaterialTheme.colorScheme.primary)
        IconButton({ model.play(ep, forDownload = true) }) { AppIcon(AppIcons.Download) }
    }
}

@Composable
private fun SourceDialog(model: AppModel, choice: AppModel.LinkChoice) {
    AlertDialog(
        onDismissRequest = model::cancelLinks,
        confirmButton = { TextButton(onClick = model::cancelLinks) { Text("Cancel") } },
        title = { Text(if (choice.forDownload) "Download source" else "Select source") },
        text = {
            Column {
                if (choice.loading) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Text("Looking for more sources…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (choice.links.subtitles.isNotEmpty()) Text("${choice.links.subtitles.size} subtitles will be loaded", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn {
                    items(choice.links.links.size) { i ->
                        val link = choice.links.links[i]
                        Column(Modifier.fillMaxWidth().clickable { model.start(choice, link) }.padding(vertical = 10.dp)) {
                            Text(link.name.ifBlank { link.source }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${link.source}  •  ${if (link.quality > 0) "${link.quality}p" else "Auto"}  •  ${link.type}${if (link.unsupportedDrm != null) "  •  ${link.unsupportedDrm} DRM (cannot play)" else ""}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
    )
}
