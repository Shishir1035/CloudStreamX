package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.downloads.DownloadItem
import com.lagradost.cloudstream4.desktop.downloads.DownloadStatus

@Composable
fun DownloadsScreen(model: AppModel) {
    val items = model.downloadItems.sortedByDescending { it.createdAt }
    Column(Modifier.fillMaxSize()) {
        Text("Downloads", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(20.dp))
        if (items.isEmpty()) EmptyHint("No downloads yet.\nUse the download button next to an episode or movie.")
        else LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) { items(items, key = { it.id }) { DownloadRow(it, model) } }
    }
}

@Composable
private fun DownloadRow(item: DownloadItem, model: AppModel) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteImage(item.card.posterUrl, Modifier.size(56.dp, 84.dp).clip(RoundedCornerShape(6.dp)), displaySize = 84.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(statusText(item), style = MaterialTheme.typography.labelMedium, color = if (item.status == DownloadStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            if (item.status == DownloadStatus.Downloading || item.status == DownloadStatus.Queued) {
                if (item.progress > 0f) LinearProgressIndicator(progress = { item.progress }, Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        when (item.status) {
            DownloadStatus.Done -> IconButton({ model.playDownload(item) }) { AppIcon(AppIcons.Play) }
            DownloadStatus.Downloading, DownloadStatus.Queued -> IconButton({ model.downloads.cancel(item.id) }) { AppIcon(AppIcons.Close) }
            DownloadStatus.Failed, DownloadStatus.Cancelled -> IconButton({ model.downloads.retry(item.id) }) { AppIcon(AppIcons.Refresh) }
        }
        IconButton({ model.downloads.remove(item.id, deleteFile = true) }) { AppIcon(AppIcons.DeleteOutline) }
    }
}

private fun statusText(i: DownloadItem) = when (i.status) {
    DownloadStatus.Queued -> "Queued"
    DownloadStatus.Downloading -> if (i.totalBytes > 0) "${size(i.bytes)} of ${size(i.totalBytes)}  •  ${(i.progress * 100).toInt()}%" else "${(i.progress * 100).toInt()}%"
    DownloadStatus.Done -> "Done  •  ${size(i.bytes)}"
    DownloadStatus.Failed -> "Failed: ${i.error ?: "unknown error"}"
    DownloadStatus.Cancelled -> "Cancelled"
}

private fun size(bytes: Long) = when {
    bytes >= 1L shl 30 -> "%.2f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1L shl 20).toDouble())
    else -> "${bytes / 1024} KB"
}
