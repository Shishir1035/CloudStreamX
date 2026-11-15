@file:OptIn(com.lagradost.cloudstream3.Prerelease::class)

package com.lagradost.cloudstream4.desktop.catalog

import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.AnimeSearchResponse
import com.lagradost.cloudstream3.DubStatus
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.utils.CLEARKEY_DRM_UUID
import com.lagradost.cloudstream3.utils.DrmExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLink
import java.util.Collections
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout

/** Everything the UI needs from providers, expressed in plain models. Calls are suspend and safe to run off the UI thread. */
object Catalog {
    fun providers(): List<MainAPI> = APIHolder.allProviders.toList().sortedBy { it.name.lowercase() }

    /** Providers for the given language codes (empty = all). */
    fun providers(languages: Set<String>): List<MainAPI> = providers().filter { languages.isEmpty() || it.lang in languages }

    fun languages(): List<String> = providers().map { it.lang }.distinct().sorted()

    fun provider(apiName: String): MainAPI? = APIHolder.allProviders.firstOrNull { it.name == apiName }

    suspend fun search(api: MainAPI, query: String): List<Card> =
        api.search(query, 1)?.items.orEmpty().map(::card)

    /** Home sections that loaded, plus a note for each that failed (so the UI can say why a page is empty). */
    class HomeResult(val rows: List<HomeRow>, val errors: List<String>)

    /**
     * Loads the provider's home sections in parallel ([parallelism] at a time) and reports each as soon as it arrives,
     * so the first rows appear in a second instead of after the slowest of dozens of requests.
     * [onSection] gets the section's position (to keep the order stable) and its rows; failures go to [onError].
     */
    suspend fun homeStream(
        api: MainAPI, parallelism: Int = 4,
        onSection: suspend (index: Int, rows: List<HomeRow>) -> Unit, onError: suspend (String) -> Unit,
    ) = coroutineScope {
        val gate = Semaphore(parallelism)
        api.mainPage.forEachIndexed { index, section ->
            launch {
                gate.withPermit {
                    runCatching {
                        withTimeout(45_000) {
                            api.getMainPage(1, MainPageRequest(section.name, section.data, section.horizontalImages))
                                ?.items.orEmpty().map { list -> HomeRow(list.name, list.list.map(::card)) }.filter { it.cards.isNotEmpty() }
                        }
                    }.onSuccess { rows -> if (rows.isNotEmpty()) onSection(index, rows) }
                        .onFailure { if (it is kotlinx.coroutines.CancellationException && it !is kotlinx.coroutines.TimeoutCancellationException) throw it
                            ErrorText.log("${api.name} home '${section.name}'", it); onError(ErrorText.of(it)) }
                }
            }
        }
    }

    /** All home sections at once (waits for every one); used where streaming is not needed. */
    suspend fun home(api: MainAPI): HomeResult {
        val rows = java.util.TreeMap<Int, List<HomeRow>>()
        val errors = Collections.synchronizedList(mutableListOf<String>())
        homeStream(api, onSection = { i, r -> synchronized(rows) { rows[i] = r } }, onError = { errors += it })
        return HomeResult(rows.values.flatten(), errors.distinct())
    }

    suspend fun details(api: MainAPI, url: String): Details? = api.load(url)?.let(::toDetails)

    /**
     * Runs the provider's link lookup and hands over each source and subtitle the moment it is found, so playback
     * can start long before the slowest source answers. Returns when the provider is done.
     */
    suspend fun linksStream(api: MainAPI, data: String, onLink: (PlayLink) -> Unit, onSubtitle: (SubtitleItem) -> Unit) {
        api.loadLinks(data, false, { if (isStreamUrl(it.url)) onSubtitle(SubtitleItem(it.lang, it.url, it.headers)) }, { if (isStreamUrl(it.url)) onLink(playLink(it)) })
    }

    private val streamUrl = Regex("^(https?|rtmp[est]?|rtmpte|rtsps?)://", RegexOption.IGNORE_CASE)

    /**
     * Whether [url] is a network stream the player may open. Addresses come from websites, and mpv would just as
     * happily open file://, edl:// or lavfi:// ones, which read local files or run filters; those are dropped.
     */
    fun isStreamUrl(url: String): Boolean = streamUrl.containsMatchIn(url.trim())

    /** Collects every link and subtitle the provider reports; returns once the provider finishes. */
    suspend fun links(api: MainAPI, data: String): Links {
        val links = Collections.synchronizedList(mutableListOf<PlayLink>())
        val subs = Collections.synchronizedList(mutableListOf<SubtitleItem>())
        linksStream(api, data, { links += it }, { subs += it })
        return Links(links.sortedByDescending { it.quality }, subs.toList())
    }

    private fun card(r: SearchResponse): Card {
        val dubs = (r as? AnimeSearchResponse)?.dubStatus.orEmpty()
        return Card(
            r.name, r.url, r.apiName, r.posterUrl, r.posterHeaders, r.type?.name,
            quality = r.quality?.name, score = r.score?.toDouble(10),
            dubbed = DubStatus.Dubbed in dubs, subbed = DubStatus.Subbed in dubs,
        )
    }

    private fun playLink(l: ExtractorLink): PlayLink {
        val drm = l as? DrmExtractorLink
        val clearKey = drm?.takeIf { it.uuid == CLEARKEY_DRM_UUID }?.key?.let(::base64UrlToHex)
        val unsupported = if (drm != null && clearKey == null) "Widevine" else null
        return PlayLink(l.source, l.name, l.url, l.referer, l.headers, l.quality, l.type.name, unsupported, clearKey)
    }

    /** ClearKey keys arrive as base64url (JWK "k"); ffmpeg wants hex. Hex input is passed through. */
    internal fun base64UrlToHex(k: String): String? = runCatching {
        if (k.length == 32 && k.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) k.lowercase()
        else java.util.Base64.getUrlDecoder().decode(k.trimEnd('=')).joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private fun episode(e: Episode, dub: DubStatus? = null) =
        EpisodeItem(e.data, e.name, e.season, e.episode, e.posterUrl, e.description, e.runTime, dub?.takeIf { it != DubStatus.None }?.name, e.date, e.score?.toDouble(10))

    private fun toDetails(r: LoadResponse): Details {
        val (episodes, single) = when (r) {
            is TvSeriesLoadResponse -> r.episodes.map(::episode) to false
            is AnimeLoadResponse -> r.episodes.flatMap { (dub, list) -> list.map { episode(it, dub) } } to false
            is MovieLoadResponse -> listOf(EpisodeItem(r.dataUrl, r.name, null, null, null, null)) to true
            is LiveStreamLoadResponse -> listOf(EpisodeItem(r.dataUrl, r.name, null, null, null, null)) to true
            else -> emptyList<EpisodeItem>() to true
        }
        val seasons = when (r) {
            is TvSeriesLoadResponse -> r.seasonNames
            is AnimeLoadResponse -> r.seasonNames
            else -> null
        }.orEmpty().associate { s -> s.season to (s.name ?: "Season ${s.displaySeason ?: s.season}") }
        return Details(
            r.name, r.url, r.apiName, r.type.name, r.posterUrl, r.posterHeaders, r.plot, r.year, r.tags.orEmpty(), episodes, single,
            backdropUrl = r.backgroundPosterUrl, logoUrl = r.logoUrl, score = r.score?.toDouble(10), durationMinutes = r.duration,
            contentRating = r.contentRating, status = (r as? TvSeriesLoadResponse)?.showStatus?.name ?: (r as? AnimeLoadResponse)?.showStatus?.name,
            actors = r.actors.orEmpty().map { ActorItem(it.actor.name, it.actor.image, it.roleString ?: it.role?.name) },
            recommendations = r.recommendations.orEmpty().map(::card),
            trailers = r.trailers.map { it.extractorUrl }.filter(::isStreamUrl),
            dubStatuses = (r as? AnimeLoadResponse)?.episodes?.keys?.filter { it != DubStatus.None }?.map { it.name }.orEmpty(),
            seasonNames = seasons,
        )
    }
}
