package com.lagradost.cloudstream4.desktop.catalog

/** UI-facing models; the screens never touch provider classes directly. */
data class Card(
    val name: String,
    val url: String,
    val apiName: String,
    val posterUrl: String?,
    val posterHeaders: Map<String, String>?,
    val type: String?,
)

data class EpisodeItem(
    val data: String,
    val name: String?,
    val season: Int?,
    val episode: Int?,
    val posterUrl: String?,
    val description: String?,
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
)

data class SubtitleItem(val lang: String, val url: String, val headers: Map<String, String>?)

data class Links(val links: List<PlayLink>, val subtitles: List<SubtitleItem>)
