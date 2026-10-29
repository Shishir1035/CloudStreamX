package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lagradost.cloudstream4.desktop.catalog.Card

val PosterWidth = 132.dp
val PosterHeight = 208.dp

/** Poster display settings, provided once at the app root from the user's preferences. */
data class PosterOptions(
    val scale: Float = 1f, val showTitle: Boolean = true, val showRating: Boolean = true, val showQuality: Boolean = true,
    val showDub: Boolean = true, val showSub: Boolean = true,
)

val LocalPosterOptions = androidx.compose.runtime.compositionLocalOf { PosterOptions() }
private val PosterShape = RoundedCornerShape(10.dp)

/** Small rounded label used for quality / dub / sub / rating on posters. */
@Composable
fun Badge(text: String, background: Color, content: Color = Color.White, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.clip(RoundedCornerShape(5.dp)).background(background).padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(text, color = content, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        trailing?.invoke()
    }
}

/**
 * The poster tile used everywhere: title over a bottom shadow, quality badge top-left, rating and dub/sub
 * top-right, optional watch progress along the bottom (same layout as the Android app's grid item).
 */
@Composable
fun PosterCard(
    card: Card,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    subtitle: String? = null,
    width: androidx.compose.ui.unit.Dp = PosterWidth * LocalPosterOptions.current.scale,
    height: androidx.compose.ui.unit.Dp = PosterHeight * LocalPosterOptions.current.scale,
) {
    val opts = LocalPosterOptions.current
    Box(modifier.size(width, height).clip(PosterShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick)) {
        RemoteImage(card.posterUrl, Modifier.fillMaxWidth().fillMaxHeight(), card.posterHeaders, displaySize = height)
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(70.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))))
        Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 6.dp).padding(bottom = if (progress != null) 10.dp else 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            subtitle?.let { Badge(it, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary) }
            if (opts.showTitle) Text(card.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
        card.quality?.takeIf { opts.showQuality && it.isNotBlank() }?.let { Box(Modifier.align(Alignment.TopStart).padding(6.dp)) { Badge(qualityLabel(it), Color(0xCC000000)) } }
        Column(Modifier.align(Alignment.TopEnd).padding(6.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            card.score?.takeIf { opts.showRating && it > 0 }?.let { s -> Badge("%.1f".format(s), Color(0xCC000000)) { AppIcon(AppIcons.KidStar, size = 10.dp, tint = Color(0xFFFFC107)) } }
            if (card.dubbed && opts.showDub) Badge("DUB", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
            if (card.subbed && opts.showSub) Badge("SUB", Color(0xCC000000))
        }
        progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp)) }
    }
}

private fun qualityLabel(raw: String) = when (raw) {
    "HD", "HdCam" -> "HD"
    "FourK" -> "4K"
    "UHD" -> "UHD"
    "SD" -> "SD"
    "Cam", "CamRip" -> "CAM"
    else -> raw.uppercase()
}

/** A titled horizontal shelf of posters. */
@Composable
fun CardRow(title: String, cards: List<Card>, onOpen: (Card) -> Unit, trailing: (@Composable () -> Unit)? = null, item: @Composable (Card) -> Unit = { PosterCard(it, { onOpen(it) }) }) {
    Column(Modifier.padding(vertical = 10.dp)) {
        if (title.isNotBlank() || trailing != null) Row(Modifier.padding(start = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            trailing?.invoke()
        }
        // Providers often return the same title twice; lazy lists need unique keys
        val unique = androidx.compose.runtime.remember(cards) { cards.distinctBy { it.apiName + it.url } }
        // Let the parent list pre-build a whole screen-width of this row during idle time before it scrolls into view,
        // instead of composing 8-10 posters inside the frame where the row appears
        @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
        val rowState = androidx.compose.foundation.lazy.rememberLazyListState(prefetchStrategy = androidx.compose.foundation.lazy.LazyListPrefetchStrategy(nestedPrefetchItemCount = 10))
        LazyRow(state = rowState, contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(unique, key = { it.apiName + it.url }) { item(it) }
        }
    }
}
