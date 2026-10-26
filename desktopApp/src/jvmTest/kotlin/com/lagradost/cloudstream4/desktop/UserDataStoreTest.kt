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
}
