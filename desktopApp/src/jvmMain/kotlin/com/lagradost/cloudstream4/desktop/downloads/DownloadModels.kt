package com.lagradost.cloudstream4.desktop.downloads

import com.lagradost.cloudstream4.desktop.SavedCard
import kotlinx.serialization.Serializable

@Serializable
enum class DownloadStatus { Queued, Downloading, Done, Failed, Cancelled }

/** Everything needed to fetch a stream later, independent of the live provider objects. */
@Serializable
data class DownloadSource(val url: String, val referer: String, val headers: Map<String, String>, val type: String, val subtitleUrls: List<String> = emptyList())

@Serializable
data class DownloadItem(
    val id: String,
    val card: SavedCard,
    val episodeName: String?,
    val episodeData: String,
    val source: DownloadSource,
    /** Final file, relative to the downloads folder. */
    val fileName: String,
    val status: DownloadStatus = DownloadStatus.Queued,
    val bytes: Long = 0,
    val totalBytes: Long = 0,
    /** 0..1 when known (bytes for direct files, playback time for streams). */
    val progress: Float = 0f,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val title: String get() = listOfNotNull(card.name, episodeName?.takeIf { it != card.name }).joinToString(" - ")
}
