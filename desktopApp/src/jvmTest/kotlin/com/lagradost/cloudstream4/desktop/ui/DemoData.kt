package com.lagradost.cloudstream4.desktop.ui

import com.lagradost.cloudstream4.desktop.WatchStatus
import com.lagradost.cloudstream4.desktop.catalog.ActorItem
import com.lagradost.cloudstream4.desktop.catalog.Card
import com.lagradost.cloudstream4.desktop.catalog.Details
import com.lagradost.cloudstream4.desktop.catalog.EpisodeItem
import com.lagradost.cloudstream4.desktop.catalog.HomeRow

/** Offline-safe sample content for rendering screens in tests; posters use public-domain Internet Archive thumbnails. */
object DemoData {
    private val ids = listOf("night_of_the_living_dead", "Nosferatu_1922", "TheGeneral", "metropolis_1927", "DasKabinettdesDoktorCaligari", "charlie_chaplin_the_kid", "Safety_Last_1923", "TheGoldRush")
    private fun poster(id: String) = "https://archive.org/services/img/$id"
    fun cards(prefix: String = "", type: String = "Movie") = ids.mapIndexed { i, id ->
        Card("$prefix${id.replace('_', ' ')}", "u/$id", "Demo", poster(id), null, type, quality = if (i % 3 == 0) "HD" else null, score = if (i % 2 == 0) 6.0 + i / 2.0 else null, dubbed = i == 2, subbed = i == 2)
    }

    fun populate(m: AppModel) {
        m.providers.clear(); m.providers += "Demo"; m.provider = "Demo"
        m.homeRows = listOf(HomeRow("Trending", cards()), HomeRow("Classics", cards("", "TvSeries").reversed()), HomeRow("Anime", cards("A: ", "Anime")))
        val hero = m.heroCards.first()
        m.heroDetails[m.heroKey(hero)] = Details(
            hero.name, hero.url, "Demo", "Movie", hero.posterUrl, null,
            "A group of strangers barricade themselves in a farmhouse while the dead walk. A landmark of independent horror cinema, restored from the original 35mm print.",
            1968, listOf("Horror", "Classic", "Black & white"), listOf(EpisodeItem("d", hero.name, null, null, null, null)), true,
            backdropUrl = hero.posterUrl, score = 7.8, durationMinutes = 96,
            actors = listOf(ActorItem("Duane Jones", null, "Ben"), ActorItem("Judith O'Dea", null, "Barbra")),
            recommendations = cards("R: "),
        )
        val c = cards()
        m.setStatus(c[1], WatchStatus.Watching); m.setStatus(c[2], WatchStatus.Watching); m.setStatus(c[3], WatchStatus.PlanToWatch)
        listOf(c[4], c[5], c[6]).forEach { m.user = m.userStore.recordWatched(it, "Episode 3", "e3") }
        m.user = m.userStore.saveProgress(com.lagradost.cloudstream4.desktop.UserDataStore.progressKey(c[4], "e3"), 40_000, 100_000)
    }
}
