package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream4.desktop.catalog.Card
import kotlinx.serialization.Serializable
import java.io.File

/** Same statuses as the Android app's WatchType; [None] means "not bookmarked". */
enum class WatchStatus(val label: String) {
    None("None"), Watching("Watching"), Completed("Completed"), OnHold("On hold"), Dropped("Dropped"), PlanToWatch("Plan to watch");

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name } ?: None
    }
}

@Serializable
data class SavedCard(
    val name: String, val url: String, val apiName: String, val posterUrl: String? = null, val type: String? = null,
    val quality: String? = null, val score: Double? = null,
) {
    fun toCard() = Card(name, url, apiName, posterUrl, null, type, quality, score)
    fun sameTitle(other: SavedCard) = url == other.url && apiName == other.apiName

    companion object {
        fun of(c: Card) = SavedCard(c.name, c.url, c.apiName, c.posterUrl, c.type, c.quality, c.score)
    }
}

@Serializable
data class Bookmark(val card: SavedCard, val status: String, val at: Long)

/** A title the user follows; [knownEpisodes] is how many episodes existed when last checked. */
@Serializable
data class Subscription(val card: SavedCard, val knownEpisodes: Int)

@Serializable
data class WatchedEntry(val card: SavedCard, val episodeName: String?, val episodeData: String, val at: Long)

/** Resume point for one episode/movie; ids are built by [UserDataStore.progressKey]. */
@Serializable
data class Progress(val positionMs: Long, val durationMs: Long, val at: Long) {
    val fraction: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val watched: Boolean get() = durationMs > 0 && positionMs >= durationMs * 0.9
}

@Serializable
data class UserData(
    val lastProvider: String? = null,
    val favorites: List<SavedCard> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
    /** Newest first, one entry per title. */
    val history: List<WatchedEntry> = emptyList(),
    val progress: Map<String, Progress> = emptyMap(),
    /** Newest first. */
    val searchHistory: List<String> = emptyList(),
) {
    fun statusOf(card: Card) = WatchStatus.of(bookmarks.firstOrNull { it.card.url == card.url && it.card.apiName == card.apiName }?.status)
    fun isSubscribed(card: Card) = subscriptions.any { it.card.url == card.url && it.card.apiName == card.apiName }
    fun isFavorite(card: Card) = favorites.any { it.url == card.url && it.apiName == card.apiName }
}

/** Favorites, bookmarks, watch history, progress and settings; one small JSON file next to the other config. */
class UserDataStore(file: File = File(AppDirs.configDir, "user-data.json")) {
    private val store = JsonStore(file, UserData.serializer()) { UserData() }

    fun read(): UserData = store.read()

    fun replace(data: UserData): UserData = data.also(store::write)

    fun toggleFavorite(card: Card): UserData = store.update { d ->
        val saved = SavedCard.of(card)
        if (d.isFavorite(card)) d.copy(favorites = d.favorites.filterNot { it.sameTitle(saved) }) else d.copy(favorites = d.favorites + saved)
    }

    /** Sets the bookmark status; [WatchStatus.None] removes the bookmark. */
    fun setStatus(card: Card, status: WatchStatus): UserData = store.update { d ->
        val saved = SavedCard.of(card)
        val rest = d.bookmarks.filterNot { it.card.sameTitle(saved) }
        d.copy(bookmarks = if (status == WatchStatus.None) rest else rest + Bookmark(saved, status.name, System.currentTimeMillis()))
    }

    fun toggleSubscription(card: Card, episodeCount: Int): UserData = store.update { d ->
        val saved = SavedCard.of(card)
        if (d.isSubscribed(card)) d.copy(subscriptions = d.subscriptions.filterNot { it.card.sameTitle(saved) }) else d.copy(subscriptions = d.subscriptions + Subscription(saved, episodeCount))
    }

    fun updateKnownEpisodes(card: SavedCard, count: Int): UserData = store.update { d ->
        d.copy(subscriptions = d.subscriptions.map { if (it.card.sameTitle(card)) it.copy(knownEpisodes = count) else it })
    }

    fun recordWatched(card: Card, episodeName: String?, episodeData: String): UserData = store.update { d ->
        val saved = SavedCard.of(card)
        val entry = WatchedEntry(saved, episodeName, episodeData, System.currentTimeMillis())
        d.copy(history = (listOf(entry) + d.history.filterNot { it.card.sameTitle(saved) }).take(100))
    }

    fun saveProgress(key: String, positionMs: Long, durationMs: Long): UserData = store.update { d ->
        d.copy(progress = (d.progress + (key to Progress(positionMs, durationMs, System.currentTimeMillis()))).entries
            .sortedByDescending { it.value.at }.take(5000).associate { it.key to it.value })
    }

    fun removeFromHistory(card: Card): UserData = store.update { d -> d.copy(history = d.history.filterNot { it.card.url == card.url && it.card.apiName == card.apiName }) }

    fun clearHistory(): UserData = store.update { it.copy(history = emptyList()) }

    fun addSearch(query: String): UserData = store.update { d -> d.copy(searchHistory = (listOf(query) + d.searchHistory.filterNot { it.equals(query, true) }).take(30)) }

    fun removeSearch(query: String): UserData = store.update { d -> d.copy(searchHistory = d.searchHistory - query) }

    fun clearSearches(): UserData = store.update { it.copy(searchHistory = emptyList()) }

    fun setLastProvider(name: String?): UserData = store.update { it.copy(lastProvider = name) }

    companion object {
        fun progressKey(card: Card, episodeData: String) = "${card.apiName}|${card.url}|$episodeData"
    }
}
