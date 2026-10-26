package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream4.desktop.catalog.Card
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class SavedCard(val name: String, val url: String, val apiName: String, val posterUrl: String? = null, val type: String? = null) {
    fun toCard() = Card(name, url, apiName, posterUrl, null, type)
}

@Serializable
data class WatchedEntry(val card: SavedCard, val episodeName: String?, val episodeData: String, val at: Long)

@Serializable
data class UserData(
    val theme: String = "Dark",
    val lastProvider: String? = null,
    val favorites: List<SavedCard> = emptyList(),
    /** Newest first, one entry per title. */
    val history: List<WatchedEntry> = emptyList(),
)

/** Favorites, watch history and settings; one small JSON file next to the other config. */
class UserDataStore(file: File = File(AppDirs.configDir, "user-data.json")) {
    private val store = JsonStore(file, UserData.serializer()) { UserData() }

    fun read(): UserData = store.read()

    fun toggleFavorite(card: Card): UserData = store.update { d ->
        val saved = SavedCard(card.name, card.url, card.apiName, card.posterUrl, card.type)
        if (d.favorites.any { it.url == card.url && it.apiName == card.apiName }) d.copy(favorites = d.favorites.filterNot { it.url == card.url && it.apiName == card.apiName })
        else d.copy(favorites = d.favorites + saved)
    }

    fun recordWatched(card: Card, episodeName: String?, episodeData: String): UserData = store.update { d ->
        val entry = WatchedEntry(SavedCard(card.name, card.url, card.apiName, card.posterUrl, card.type), episodeName, episodeData, System.currentTimeMillis())
        d.copy(history = (listOf(entry) + d.history.filterNot { it.card.url == card.url && it.card.apiName == card.apiName }).take(100))
    }

    fun clearHistory(): UserData = store.update { it.copy(history = emptyList()) }

    fun setTheme(name: String): UserData = store.update { it.copy(theme = name) }

    fun setLastProvider(name: String?): UserData = store.update { it.copy(lastProvider = name) }
}
