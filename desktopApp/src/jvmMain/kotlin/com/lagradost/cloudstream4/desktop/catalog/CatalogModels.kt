package com.lagradost.cloudstream4.desktop.catalog

/** UI-facing models; the screens never touch provider classes directly. */
data class Card(
    val name: String,
    val url: String,
    val apiName: String,
    val posterUrl: String?,
    val posterHeaders: Map<String, String>?,
    val type: String?,
    val quality: String? = null,
    /** 0..10, null when unknown. */
    val score: Double? = null,
    val dubbed: Boolean = false,
    val subbed: Boolean = false,
)

data class ActorItem(val name: String, val image: String?, val role: String?)

data class EpisodeItem(
    val data: String,
    val name: String?,
    val season: Int?,
    val episode: Int?,
    val posterUrl: String?,
    val description: String?,
    val runtimeMinutes: Int? = null,
    val dubStatus: String? = null,
    val airDate: Long? = null,
    val score: Double? = null,
)

data class Details(
    val name: String,
    val url: String,
    val apiName: String,
    val type: String,
    val posterUrl: String?,
    val posterHeaders: Map<String, String>?,
    val plot: String?,
    val year: Int?,
    val tags: List<String>,
    /** Episodes, or a single entry for movies / live streams. */
    val episodes: List<EpisodeItem>,
    val isSingle: Boolean,
    val backdropUrl: String? = null,
    val logoUrl: String? = null,
    val score: Double? = null,
    val durationMinutes: Int? = null,
    val contentRating: String? = null,
    val status: String? = null,
    val actors: List<ActorItem> = emptyList(),
    val recommendations: List<Card> = emptyList(),
    val trailers: List<String> = emptyList(),
    /** For anime: the audio variants available ("Subbed"/"Dubbed"); empty otherwise. */
    val dubStatuses: List<String> = emptyList(),
    val seasonNames: Map<Int, String> = emptyMap(),
)

data class HomeRow(val name: String, val cards: List<Card>)

data class PlayLink(
    val source: String,
    val name: String,
    val url: String,
    val referer: String,
    val headers: Map<String, String>,
    val quality: Int,
    val type: String,
    /** "Widevine" etc. when the stream is DRM-protected in a way mpv cannot play; null for clear or ClearKey streams. */
    val unsupportedDrm: String? = null,
    /** Hex AES key for ClearKey-encrypted (CENC) streams, which ffmpeg/mpv can decrypt. */
    val clearKeyHex: String? = null,
)

data class SubtitleItem(val lang: String, val url: String, val headers: Map<String, String>?)

data class Links(val links: List<PlayLink>, val subtitles: List<SubtitleItem>)
