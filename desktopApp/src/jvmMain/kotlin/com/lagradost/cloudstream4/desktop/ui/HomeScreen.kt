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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.lagradost.cloudstream4.desktop.UserDataStore
import com.lagradost.cloudstream4.desktop.WatchStatus
import com.lagradost.cloudstream4.desktop.catalog.Card
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(model: AppModel) {
    Box(Modifier.fillMaxSize()) {
        when {
            model.providers.isEmpty() && model.user.history.isEmpty() && model.user.bookmarks.isEmpty() ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EmptyHint("No extensions installed yet.\nOpen Settings → Extensions, add a repository and install a provider.") }
            else -> LazyColumn(Modifier.fillMaxSize(), state = model.homeListState) {
                if (model.prefs[Settings.HeroBanner]) item { Hero(model) } else item { Box(Modifier.height(72.dp)) }
                if (model.user.history.isNotEmpty()) item { ContinueWatching(model) }
                if (model.user.bookmarks.isNotEmpty()) item { Bookmarks(model) }
                if (!model.homeLoading && model.homeRows.isEmpty() && model.providers.isNotEmpty()) item {
                    Column(Modifier.padding(horizontal = 28.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(model.homeError?.let { "${it}" } ?: "${model.provider} has no Home page.", style = MaterialTheme.typography.titleMedium, color = if (model.homeError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Try Search, or pick another provider with the button in the top right. Details are in Settings → Logs.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (model.pluginErrors.isNotEmpty()) item {
                    Text("${model.pluginErrors.size} extension(s) failed to load: ${model.pluginErrors.keys.joinToString()}. See Settings → Extensions.", Modifier.padding(horizontal = 28.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (model.homeLoading) item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                item { HomeTypeChips(model) }
                items(model.homeRows) { row ->
                    val cards = row.cards.filter { model.homeTypes.isEmpty() || it.type in model.homeTypes }
                    if (cards.isNotEmpty()) CardRow(row.name, cards, model::open)
                }
                item { Box(Modifier.height(24.dp)) }
            }
        }
        TopBar(model)
    }
}

/** Search pill, provider selector and profile bubble floating over the banner, like the Android header. */
@Composable
private fun TopBar(model: AppModel) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.weight(1f).widthIn(max = 560.dp).height(44.dp).clip(RoundedCornerShape(22.dp)).background(Color(0x99000000)).clickable { model.tab = Tab.Search }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppIcon(AppIcons.Search, size = 20.dp, tint = Color.White)
            Text("Search", color = Color(0xCCFFFFFF))
        }
        Box(Modifier.weight(1f))
        if (model.prefs[Settings.RandomButton]) IconButton(model::openRandom, Modifier.clip(CircleShape).background(Color(0x99000000))) { AppIcon(AppIcons.Replay, tint = Color.White) }
        ProviderPicker(model.providers, model.provider, model::selectProvider)
        Box(Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) { AppIcon(AppIcons.Account, size = 22.dp, tint = MaterialTheme.colorScheme.onPrimary) }
    }
}

@Composable
private fun Hero(model: AppModel) {
    val cards = model.heroCards
    if (cards.isEmpty()) { Box(Modifier.height(72.dp)); return }
    val index = model.heroIndex.coerceIn(0, cards.lastIndex)
    val card = cards[index]
    LaunchedEffect(card.url) { model.loadHeroDetails(card) }
    LaunchedEffect(model.heroIndex, cards.size) { delay(9000); model.heroIndex = (model.heroIndex + 1) % cards.size }
    val details = model.heroDetails[model.heroKey(card)]
    Box(Modifier.fillMaxWidth().height(440.dp)) {
        RemoteImage(details?.backdropUrl ?: details?.posterUrl ?: card.posterUrl, Modifier.fillMaxSize(), details?.posterHeaders ?: card.posterHeaders, displaySize = 1280.dp)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.background.copy(alpha = 0.92f), Color.Transparent))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to MaterialTheme.colorScheme.background)))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 28.dp, bottom = 36.dp).widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(card.name, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(card.type, details?.year?.toString(), card.score?.let { "★ %.1f".format(it) }, details?.durationMinutes?.let { "$it min" }).joinToString("  •  "), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (details?.tags?.isNotEmpty() == true) Text(details.tags.take(5).joinToString("  •  "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            details?.plot?.let { Text(it, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                WhiteIconButton(AppIcons.Play, "Play", { model.open(card) })
                OutlineIconButton(AppIcons.Info, "Info", { model.open(card) })
                BookmarkMenu(model, card)
            }
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(28.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            cards.indices.forEach { i -> Box(Modifier.size(if (i == index) 10.dp else 7.dp).clip(CircleShape).background(if (i == index) Color.White else Color(0x80FFFFFF)).clickable { model.heroIndex = i }) }
        }
    }
}

/** Bookmark button that opens the same status list as Android's watch-type dialog. */
@Composable
fun BookmarkMenu(model: AppModel, card: Card, compact: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    val status = model.statusOf(card)
    Box {
        if (compact) IconButton({ open = true }) { AppIcon(if (status == WatchStatus.None) AppIcons.BookmarkOutline else AppIcons.Bookmark) }
        else OutlineIconButton(if (status == WatchStatus.None) AppIcons.BookmarkOutline else AppIcons.Bookmark, if (status == WatchStatus.None) "Bookmark" else status.label, { open = true })
        DropdownMenu(open, { open = false }) {
            WatchStatus.entries.forEach { s -> DropdownMenuItem(text = { Text(if (s == WatchStatus.None) "Remove bookmark" else s.label, fontWeight = if (s == status) FontWeight.Bold else null) }, onClick = { open = false; model.setStatus(card, s) }) }
        }
    }
}

@Composable
private fun ContinueWatching(model: AppModel) {
    val entries = model.user.history.take(20)
    CardRow("Continue watching", entries.map { it.card.toCard() }, model::open, trailing = { IconButton(model::clearHistory) { AppIcon(AppIcons.DeleteOutline, size = 20.dp) } }) { card ->
        val entry = entries.first { it.card.url == card.url && it.card.apiName == card.apiName }
        val progress = model.user.progress[UserDataStore.progressKey(card, entry.episodeData)]
        PosterCard(card, { model.open(card) }, progress = progress?.fraction, subtitle = entry.episodeName?.takeIf { it != card.name && model.prefs[Settings.ShowEpisodeText] })
    }
}

@Composable
private fun Bookmarks(model: AppModel) {
    val statuses = WatchStatus.entries.filter { it != WatchStatus.None }
    Column {
        Row(Modifier.padding(start = 20.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Bookmarks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            statuses.forEach { s -> FilterChip(model.bookmarkFilter == s, { model.bookmarkFilter = s }, { Text(s.label) }) }
        }
        val cards = model.user.bookmarks.filter { it.status == model.bookmarkFilter.name }.sortedByDescending { it.at }.map { it.card.toCard() }
        if (cards.isEmpty()) Text("Nothing in ${model.bookmarkFilter.label}.", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        else CardRow("", cards, model::open)
    }
}

@Composable
fun EmptyHint(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(32.dp))

@Composable
private fun HomeTypeChips(model: AppModel) {
    val present = model.homeRows.flatMap { it.cards }.mapNotNull { it.type }.distinct()
    if (present.size < 2) return
    Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        present.forEach { t -> FilterChip(t in model.homeTypes, { model.homeTypes = if (t in model.homeTypes) model.homeTypes - t else model.homeTypes + t }, { Text(t) }) }
    }
}
