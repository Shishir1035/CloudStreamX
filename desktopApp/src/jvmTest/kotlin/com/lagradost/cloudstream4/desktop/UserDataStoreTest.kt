package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream4.desktop.catalog.Card
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class UserDataStoreTest {
    private fun card(n: String) = Card(n, "u-$n", "api", null, null, "Movie")

    @Test
    fun favoritesToggleAndPersist() {
        val file = File(createTempDirectory("ud").toFile(), "d.json")
        val s = UserDataStore(file)
        s.toggleFavorite(card("a")); s.toggleFavorite(card("b"))
        assertEquals(listOf("a", "b"), UserDataStore(file).read().favorites.map { it.name })
        s.toggleFavorite(card("a"))
        assertEquals(listOf("b"), s.read().favorites.map { it.name })
    }

    @Test
    fun historyKeepsNewestFirstOnePerTitle() {
        val s = UserDataStore(File(createTempDirectory("ud").toFile(), "d.json"))
        s.recordWatched(card("a"), "e1", "d1"); s.recordWatched(card("b"), null, "d2"); s.recordWatched(card("a"), "e2", "d3")
        val h = s.read().history
        assertEquals(listOf("a", "b"), h.map { it.card.name })
        assertEquals("e2", h.first().episodeName)
    }

    @Test
    fun bookmarkStatusAndProgress() {
        val s = UserDataStore(File(createTempDirectory("ud").toFile(), "d.json"))
        val c = card("a")
        assertEquals(WatchStatus.None, s.read().statusOf(c))
        assertEquals(WatchStatus.Watching, s.setStatus(c, WatchStatus.Watching).statusOf(c))
        assertEquals(WatchStatus.Completed, s.setStatus(c, WatchStatus.Completed).statusOf(c))
        assertEquals(1, s.read().bookmarks.size)
        assertEquals(WatchStatus.None, s.setStatus(c, WatchStatus.None).statusOf(c))
        val key = UserDataStore.progressKey(c, "ep1")
        val p = s.saveProgress(key, 95_000, 100_000).progress.getValue(key)
        assertEquals(true, p.watched)
        assertEquals(0.95f, p.fraction)
    }

    @Test
    fun searchHistoryDedupesAndCaps() {
        val s = UserDataStore(File(createTempDirectory("ud").toFile(), "d.json"))
        s.addSearch("a"); s.addSearch("b"); s.addSearch("A")
        assertEquals(listOf("A", "b"), s.read().searchHistory)
        assertEquals(listOf("A"), s.removeSearch("b").searchHistory)
    }

    @Test
    fun subscriptionsTrackKnownEpisodes() {
        val s = UserDataStore(File(createTempDirectory("ud").toFile(), "d.json"))
        val c = card("a")
        assertEquals(true, s.toggleSubscription(c, 10).isSubscribed(c))
        assertEquals(12, s.updateKnownEpisodes(SavedCard.of(c), 12).subscriptions.single().knownEpisodes)
        assertEquals(false, s.toggleSubscription(c, 12).isSubscribed(c))
    }
}
