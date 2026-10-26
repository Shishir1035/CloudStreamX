package com.lagradost.cloudstream4.desktop.catalog

import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.utils.ExtractorLink
import java.util.Collections

/** Everything the UI needs from providers, expressed in plain models. Calls are suspend and safe to run off the UI thread. */
object Catalog {
    fun providers(): List<MainAPI> = APIHolder.allProviders.toList().sortedBy { it.name.lowercase() }

    fun provider(apiName: String): MainAPI? = APIHolder.allProviders.firstOrNull { it.name == apiName }

    suspend fun search(api: MainAPI, query: String): List<Card> =
        api.search(query, 1)?.items.orEmpty().map(::card)

    /** First page of every home section the provider offers; failing sections are skipped. */
    suspend fun home(api: MainAPI): List<HomeRow> =
        api.mainPage.mapNotNull { section ->
            runCatching {
                api.getMainPage(1, MainPageRequest(section.name, section.data, section.horizontalImages))
                    ?.items.orEmpty().flatMap { list -> listOf(HomeRow(list.name, list.list.map(::card))) }
            }.getOrNull()
        }.flatten().filter { it.cards.isNotEmpty() }

    suspend fun details(api: MainAPI, url: String): Details? = api.load(url)?.let(::toDetails)

    /** Collects every link and subtitle the provider reports; returns once the provider finishes. */
    suspend fun links(api: MainAPI, data: String): Links {
        val links = Collections.synchronizedList(mutableListOf<PlayLink>())
        val subs = Collections.synchronizedList(mutableListOf<SubtitleItem>())
        api.loadLinks(data, false, { subs += SubtitleItem(it.lang, it.url, it.headers) }, { links += playLink(it) })
        return Links(links.sortedByDescending { it.quality }, subs.toList())
    }

    private fun card(r: SearchResponse) = Card(r.name, r.url, r.apiName, r.posterUrl, r.posterHeaders, r.type?.name)

    private fun playLink(l: ExtractorLink) =
        PlayLink(l.source, l.name, l.url, l.referer, l.headers, l.quality, l.type.name)

    private fun episode(e: Episode) = EpisodeItem(e.data, e.name, e.season, e.episode, e.posterUrl, e.description)

    private fun toDetails(r: LoadResponse): Details {
        val (episodes, single) = when (r) {
            is TvSeriesLoadResponse -> r.episodes.map(::episode) to false
            is AnimeLoadResponse -> r.episodes.values.flatten().map(::episode) to false
            is MovieLoadResponse -> listOf(EpisodeItem(r.dataUrl, r.name, null, null, null, null)) to true
            is LiveStreamLoadResponse -> listOf(EpisodeItem(r.dataUrl, r.name, null, null, null, null)) to true
            else -> emptyList<EpisodeItem>() to true
        }
        return Details(r.name, r.url, r.apiName, r.type.name, r.posterUrl, r.posterHeaders, r.plot, r.year, r.tags.orEmpty(), episodes, single)
    }
}
