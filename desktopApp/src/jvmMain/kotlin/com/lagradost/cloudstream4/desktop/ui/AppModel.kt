package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lagradost.cloudstream3.CommonActivity
import com.lagradost.cloudstream3.plugins.RepositoryManager
import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import com.lagradost.cloudstream4.desktop.Backup
import com.lagradost.cloudstream4.desktop.BackupFormat
import com.lagradost.cloudstream4.desktop.ExtensionManager
import com.lagradost.cloudstream4.desktop.Prefs
import com.lagradost.cloudstream4.desktop.Settings
import com.lagradost.cloudstream4.desktop.UserData
import com.lagradost.cloudstream4.desktop.UserDataStore
import com.lagradost.cloudstream4.desktop.WatchStatus
import com.lagradost.cloudstream4.desktop.SavedCard
import com.lagradost.cloudstream4.desktop.catalog.Card
import com.lagradost.cloudstream4.desktop.downloads.DownloadItem
import com.lagradost.cloudstream4.desktop.downloads.DownloadManager
import com.lagradost.cloudstream4.desktop.downloads.DownloadSource
import com.lagradost.cloudstream4.desktop.catalog.Catalog
import com.lagradost.cloudstream4.desktop.catalog.ErrorText
import com.lagradost.cloudstream4.desktop.catalog.Details
import com.lagradost.cloudstream4.desktop.catalog.EpisodeItem
import com.lagradost.cloudstream4.desktop.catalog.HomeRow
import com.lagradost.cloudstream4.desktop.catalog.Links
import com.lagradost.cloudstream4.desktop.catalog.PlayLink
import com.lagradost.cloudstream4.desktop.catalog.SubtitleItem
import com.lagradost.cloudstream4.desktop.player.MpvOptions
import com.lagradost.cloudstream4.desktop.repo.Http
import com.lagradost.cloudstream4.desktop.player.MpvPlayer
import com.lagradost.cloudstream4.desktop.player.PlaybackState
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class Tab(val label: String) { Home("Home"), Search("Search"), Library("Library"), Favorites("Favorites"), Downloads("Downloads"), Settings("Settings") }

enum class SettingsPage(val label: String) { General("General"), Player("Player"), Appearance("UI"), Updates("Updates"), Account("Account"), Extensions("Extensions"), Logs("Logs"), About("About") }


/** All UI state and actions in one place; screens only read fields and call functions (MVI-style single state holder). */
class AppModel(private val scope: CoroutineScope, val extensions: ExtensionManager = ExtensionManager(), val userStore: UserDataStore = UserDataStore(), autoLoad: Boolean = true,
    val prefs: Prefs = Prefs(),
    val downloads: DownloadManager = DownloadManager({ downloadFolder(prefs) }, parallel = prefs[Settings.ParallelDownloads]),
    /** Only the real app's model wires itself into process-wide hooks (toasts, repo bridge, url rewrite). */
    globalHooks: Boolean = autoLoad,
) {
    var tab by mutableStateOf(Tab.Home)
    /** Scroll positions live here so they survive tab switches (and so the perf harness can drive them). */
    val homeListState = androidx.compose.foundation.lazy.LazyListState()
    val searchGridState = androidx.compose.foundation.lazy.grid.LazyGridState()
    var detailsListState by mutableStateOf(androidx.compose.foundation.lazy.LazyListState())
    var settingsPage by mutableStateOf<SettingsPage?>(null)
    var details by mutableStateOf<Details?>(null)
    var detailsCard by mutableStateOf<Card?>(null)
    var detailsLoading by mutableStateOf(false)
    var user by mutableStateOf(userStore.read())
    var message by mutableStateOf<String?>(null)
    val providers = mutableStateListOf<String>()
    var provider by mutableStateOf<String?>(null)

    var homeRows by mutableStateOf<List<HomeRow>>(emptyList())
    var homeLoading by mutableStateOf(false)
    /** Empty = every type. */
    var homeTypes by mutableStateOf<Set<String>>(emptySet())
    /** Why the Home page is empty, when a provider failed. */
    var homeError by mutableStateOf<String?>(null)
    /** Extensions that are installed but failed to load, by name. */
    var pluginErrors by mutableStateOf<Map<String, String>>(emptyMap())

    var query by mutableStateOf("")
    var searchResults by mutableStateOf<List<Card>>(emptyList())
    /** Empty = search every installed provider. */
    var searchProviders by mutableStateOf<Set<String>>(emptySet())
    /** Empty = show every type. */
    var searchTypes by mutableStateOf<Set<String>>(emptySet())
    var searchedQuery by mutableStateOf("")
    var searchPending by mutableStateOf(0)

    /** Details fetched for hero banner items, keyed by provider+url, so the banner can show backdrop and plot. */
    val heroDetails = mutableStateMapOf<String, Details>()
    var heroIndex by mutableStateOf(0)
    var bookmarkFilter by mutableStateOf(WatchStatus.Watching)

    var linkChoice by mutableStateOf<LinkChoice?>(null)
    var linksLoading by mutableStateOf(false)

    /** Sources found so far for an episode; the list grows while providers are still answering. */
    class LinkChoice(val episode: EpisodeItem, initial: Links = Links(emptyList(), emptyList()), val forDownload: Boolean = false) {
        private val sources = mutableStateListOf<PlayLink>().apply { addAll(initial.links) }
        private val subs = mutableStateListOf<SubtitleItem>().apply { addAll(initial.subtitles) }
        var loading by mutableStateOf(false)
        val links: Links get() = Links(sources.toList(), subs.toList())
        /** Best first: higher quality, then the types that start fastest (direct file, HLS, then DASH). */
        internal fun addLink(link: PlayLink) {
            fun rank(l: PlayLink) = when (l.type) { "VIDEO" -> 0; "M3U8" -> 1; "DASH" -> 2; else -> 3 }
            val at = sources.indexOfFirst { it.quality < link.quality || (it.quality == link.quality && rank(it) > rank(link)) }
            sources.add(if (at >= 0) at else sources.size, link)
        }
        internal fun addSubtitle(sub: SubtitleItem) { subs.add(sub) }
    }

    var downloadItems by mutableStateOf(downloads.items.value)

    init {
        if (globalHooks) {
            CommonActivity.toastListener = { message = it }
            RepositoryManager.host = object : RepositoryManager.Host {
                override fun repositories() = extensions.repositories().map { RepositoryData(it.iconUrl, it.name, it.url, it.description) }
                override fun add(url: String) = (extensions.addRepository(url) != null).also { scope.launch(Dispatchers.Main) { message = if (it) "Repository added" else "Could not add repository" } }
            }
            Http.rewrite = { url -> if (prefs[Settings.JsDelivrProxy]) Http.toJsDelivr(url) else url }
        }
        scope.launch(Dispatchers.Main) { downloads.items.collect { downloadItems = it } }
        if (autoLoad) scope.launch(Dispatchers.IO) {
            pluginErrors = extensions.loadAll().filterValues { it != null }.entries.associate { (p, t) -> ErrorText.log("loading ${p.name}", t!!); p.internalName to ErrorText.of(t) }
            if (prefs[Settings.AutoUpdateExtensions]) updateExtensions(silent = true)
            withContext(Dispatchers.Main) { checkSubscriptionsLater() }
            withContext(Dispatchers.Main) { refreshProviders(); provider = user.lastProvider?.takeIf { it in providers } ?: providers.firstOrNull(); loadHome() }
            if (prefs[Settings.ResumeLastPlayed]) resumeLastPlayed()
        }
    }

    /** Plays the most recently watched title again (same episode, resuming where it stopped); needs its extension installed. */
    private suspend fun resumeLastPlayed() {
        val last = user.history.firstOrNull() ?: return
        val card = last.card.toCard()
        val api = Catalog.provider(card.apiName) ?: return
        val d = runCatching { Catalog.details(api, card.url) }.getOrNull() ?: return
        val episode = d.episodes.firstOrNull { it.data == last.episodeData } ?: EpisodeItem(last.episodeData, last.episodeName, null, null, null, null)
        val links = runCatching { Catalog.links(api, episode.data) }.getOrNull()?.takeIf { it.links.isNotEmpty() } ?: return fail("Could not resume ${card.name}: no playable sources")
        withContext(Dispatchers.Main) { detailsCard = card; details = d; start(LinkChoice(episode, links), pickLink(links.links)) }
    }

    /** Installs newer versions of every installed extension; reports how many were updated. */
    private fun checkSubscriptionsLater() { scope.launch(Dispatchers.Main) { kotlinx.coroutines.delay(1500); checkSubscriptions() } }

    fun updateExtensions(silent: Boolean = false) {
        val work = {
            val pending = runCatching { extensions.updates() }.getOrDefault(emptyList())
            val updated = pending.count { runCatching { extensions.install(it) }.isSuccess }
            if (updated > 0 || !silent) fail(if (pending.isEmpty()) "Extensions are up to date" else "Updated $updated of ${pending.size} extensions")
            if (updated > 0) scope.launch(Dispatchers.Main) { refreshProviders() }
        }
        if (silent) work() else scope.launch(Dispatchers.IO) { work() }
    }

    /** Language codes the user wants providers for; empty means every language. */
    fun providerLanguages(): Set<String> = prefs[Settings.ProviderLanguages].split(',').filter { it.isNotBlank() }.toSet()

    fun setProviderLanguages(codes: Set<String>) { prefs[Settings.ProviderLanguages] = codes.sorted().joinToString(","); refreshProviders() }

    fun refreshProviders() {
        providers.clear(); providers += Catalog.providers(providerLanguages()).map { it.name }
        if (provider == null || provider !in providers) { provider = providers.firstOrNull(); loadHome() }
    }

    fun selectProvider(name: String) { provider = name; user = userStore.setLastProvider(name); loadHome() }

    /** Banner items: the first posters of the provider's first non-empty section. */
    val heroCards: List<Card> get() = homeRows.firstOrNull { it.cards.size >= 3 }?.cards?.filter { it.posterUrl != null }?.take(8).orEmpty()

    /** Opens a random title from what the Home page currently shows. */
    fun openRandom() {
        homeRows.flatMap { it.cards }.takeIf { it.isNotEmpty() }?.random()?.let(::open) ?: run { message = "Nothing to pick from yet" }
    }

    fun heroKey(card: Card) = card.apiName + card.url

    fun loadHeroDetails(card: Card) {
        if (heroKey(card) in heroDetails) return
        val api = Catalog.provider(card.apiName) ?: return
        scope.launch(Dispatchers.IO) {
            val d = runCatching { Catalog.details(api, card.url) }.getOrNull() ?: return@launch
            withContext(Dispatchers.Main) { heroDetails[heroKey(card)] = d }
        }
    }

    fun setStatus(card: Card, status: WatchStatus) { user = userStore.setStatus(card, status) }

    fun statusOf(card: Card) = user.statusOf(card)

    private var homeJob: kotlinx.coroutines.Job? = null

    /** Loads the provider's home page in parallel; rows appear as their sections arrive, in the provider's order. */
    fun loadHome() {
        homeJob?.cancel()
        val api = provider?.let(Catalog::provider) ?: run { homeRows = emptyList(); homeError = null; homeLoading = false; return }
        homeLoading = true; homeError = null; homeRows = emptyList(); heroIndex = 0
        val sections = java.util.TreeMap<Int, List<HomeRow>>()
        homeJob = scope.launch(Dispatchers.IO) {
            runCatching {
                Catalog.homeStream(api,
                    onSection = { i, rows -> withContext(Dispatchers.Main) { sections[i] = rows; homeRows = sections.values.flatten() } },
                    onError = { err -> withContext(Dispatchers.Main) { if (homeRows.isEmpty()) homeError = "${api.name}: $err" } },
                )
            }.onFailure { if (it !is kotlinx.coroutines.CancellationException) ErrorText.log("${api.name} home", it) }
            withContext(Dispatchers.Main + kotlinx.coroutines.NonCancellable) { homeLoading = false; if (homeRows.isNotEmpty()) homeError = null }
        }
    }

    /** Searches the chosen providers (all by default) in parallel; results appear as each provider answers. */
    fun search(text: String = query) {
        val q = text.trim().takeIf { it.isNotEmpty() } ?: return
        query = q; searchedQuery = q
        if (prefs[Settings.SearchSuggestions]) user = userStore.addSearch(q)
        searchResults = emptyList()
        val apis = Catalog.providers(providerLanguages()).filter { searchProviders.isEmpty() || it.name in searchProviders }
        searchPending = apis.size
        scope.launch {
            // At most 8 providers are queried at once, so installing dozens of extensions does not flood the network
            val gate = kotlinx.coroutines.sync.Semaphore(8)
            apis.map { api ->
                async(Dispatchers.IO) { gate.withPermit {
                    val cards = withTimeoutOrNull(25_000) { runCatching { Catalog.search(api, q) }.getOrElse { ErrorText.log("${api.name} search", it); emptyList() } }.orEmpty()
                    withContext(Dispatchers.Main) {
                        if (searchedQuery == q) { searchResults = searchResults + cards; searchPending-- }
                    }
                } }
            }.awaitAll()
        }
    }

    fun clearSearch() { query = ""; searchedQuery = ""; searchResults = emptyList(); searchPending = 0 }

    fun removeSearchHistory(q: String) { user = userStore.removeSearch(q) }

    fun clearSearchHistory() { user = userStore.clearSearches() }

    fun open(card: Card) {
        detailsCard = card; details = null; detailsLoading = true; detailsListState = androidx.compose.foundation.lazy.LazyListState()
        val api = Catalog.provider(card.apiName) ?: run { fail("Provider ${card.apiName} is not installed"); detailsLoading = false; return }
        scope.launch(Dispatchers.IO) {
            val d = runCatching { Catalog.details(api, card.url) }.getOrElse { fail("Failed to load: ${it.message}"); null }
            withContext(Dispatchers.Main) { details = d; detailsLoading = false; if (d == null && message == null) message = "Nothing found for ${card.name}" }
        }
    }

    fun closeDetails() { details = null; detailsCard = null; linkChoice = null }

    fun toggleFavorite(card: Card) { user = userStore.toggleFavorite(card) }

    fun isFavorite(card: Card) = user.isFavorite(card)

    fun isSubscribed(card: Card) = user.isSubscribed(card)

    fun toggleSubscription(card: Card) {
        val count = details?.takeIf { it.url == card.url }?.episodes?.size ?: 0
        user = userStore.toggleSubscription(card, count)
        message = if (user.isSubscribed(card)) "Subscribed: you'll be told about new episodes of ${card.name}" else "Unsubscribed"
    }

    /** Looks for new episodes of subscribed titles and reports them; runs in the background at startup. */
    fun checkSubscriptions() {
        scope.launch(Dispatchers.IO) {
            val fresh = mutableListOf<String>()
            for (sub in userStore.read().subscriptions) {
                val api = Catalog.provider(sub.card.apiName) ?: continue
                val count = runCatching { Catalog.details(api, sub.card.url)?.episodes?.size }.getOrNull() ?: continue
                if (count > sub.knownEpisodes) fresh += "${sub.card.name} (+${count - sub.knownEpisodes})"
                if (count != sub.knownEpisodes) userStore.updateKnownEpisodes(sub.card, count)
            }
            withContext(Dispatchers.Main) { user = userStore.read(); if (fresh.isNotEmpty()) message = "New episodes: ${fresh.joinToString()}" }
        }
    }

    /** Progress for one episode of the open title, or null if never started. */
    fun progressOf(card: Card, episode: EpisodeItem) = user.progress[UserDataStore.progressKey(card, episode.data)]

    /** The episode to resume: the last one watched for this title, else the first. */
    fun resumeEpisode(card: Card, episodes: List<EpisodeItem>): EpisodeItem? {
        val last = user.history.firstOrNull { it.card.url == card.url && it.card.apiName == card.apiName }
        val current = last?.let { l -> episodes.firstOrNull { it.data == l.episodeData } }
        if (current != null && progressOf(card, current)?.watched == true) return episodes.getOrNull(episodes.indexOf(current) + 1) ?: current
        return current ?: episodes.firstOrNull()
    }

    /** Copies the title's page url to the clipboard. */
    fun share(card: Card) {
        runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(card.url), null) }
        message = "Link copied"
    }

    fun playTrailer(url: String) {
        scope.launch(Dispatchers.IO) {
            runCatching { MpvPlayer.playUrl(url, "Trailer") }.onFailure { fail(it.message ?: "Could not play the trailer") }
        }
    }

    private var linksJob: kotlinx.coroutines.Job? = null

    /**
     * Looks up sources for [episode]. The source picker opens as soon as the first one is found and keeps filling
     * while slower sources are still being resolved, instead of waiting for all of them.
     */
    fun play(episode: EpisodeItem, forDownload: Boolean = false) {
        val card = detailsCard ?: return
        val api = Catalog.provider(card.apiName) ?: return
        linksJob?.cancel()
        val choice = LinkChoice(episode, forDownload = forDownload).also { it.loading = true }
        linksLoading = true; linkChoice = null
        linksJob = scope.launch(Dispatchers.IO) {
            runCatching {
                Catalog.linksStream(api, episode.data,
                    onLink = { l -> scope.launch(Dispatchers.Main) { choice.addLink(l); if (linkChoice == null && linksLoading) { linkChoice = choice; linksLoading = false } } },
                    onSubtitle = { s -> scope.launch(Dispatchers.Main) { choice.addSubtitle(s) } },
                )
            }.onFailure { if (it !is kotlinx.coroutines.CancellationException) { ErrorText.log("${api.name} links", it); fail("Could not get sources: ${ErrorText.of(it)}") } }
            withContext(Dispatchers.Main + kotlinx.coroutines.NonCancellable) {
                choice.loading = false
                if (linksLoading) { linksLoading = false; if (choice.links.links.isEmpty()) message = "No playable sources were found for this title" }
            }
        }
    }

    /** Closes the source picker and stops looking for more sources. */
    fun cancelLinks() { linksJob?.cancel(); linkChoice = null; linksLoading = false }

    /** What is playing in the in-app player. [fallbacks] are the other sources to try if this one fails. */
    class PlayerSession(
        val card: Card, val choice: LinkChoice, val link: PlayLink, val startSeconds: Long, val title: String, val key: String,
        val fallbacks: List<PlayLink> = emptyList(),
    ) {
        internal var started = false
    }

    /** What happened to the last playback attempt, for troubleshooting ("OK <source>" or the failure reason). */
    var lastPlayOutcome by mutableStateOf<String?>(null)
    var player by mutableStateOf<PlayerSession?>(null)
    var fullscreen by mutableStateOf(false)
    private var active: MpvPlayer.Session? = null

    /** Plays [link], resuming where the user left off and saving progress while it plays. */
    fun start(choice: LinkChoice, link: PlayLink) {
        val card = detailsCard ?: return
        if (choice.forDownload) {
            linkChoice = null
            downloads.enqueue(SavedCard.of(card), choice.episode.name, choice.episode.data, DownloadSource(link.url, link.referer, link.headers, link.type, choice.links.subtitles.map { it.url }))
            message = "Downloading ${choice.episode.name ?: card.name}"
            return
        }
        if (link.unsupportedDrm != null) { message = "${link.source} is protected by ${link.unsupportedDrm} DRM, which the desktop player cannot play. Pick another source."; return }
        val title = listOfNotNull(card.name, choice.episode.name?.takeIf { it != card.name }).joinToString(" - ")
        val key = UserDataStore.progressKey(card, choice.episode.data)
        val resumeAt = user.progress[key]?.takeIf { !it.watched && it.positionMs > 10_000 }?.positionMs?.div(1000) ?: 0
        linkChoice = null
        user = userStore.recordWatched(card, choice.episode.name, choice.episode.data)
        // Other sources of the same title, best first, in case this one cannot be played
        val fallbacks = choice.links.links.filter { it !== link && it.unsupportedDrm == null }
        val session = PlayerSession(card, choice, link, resumeAt, title, key, fallbacks)
        message = "Starting ${link.name.ifBlank { link.source }}…"
        if (prefs[Settings.EmbeddedPlayer]) player = session else { session.started = true; launchPlayer(session, null) }
    }

    /** Called by the player screen once its video surface exists. */
    fun attachPlayer(windowId: Long) { player?.takeIf { !it.started }?.let { it.started = true; launchPlayer(it, windowId) } }

    private fun launchPlayer(s: PlayerSession, windowId: Long?) {
        scope.launch(Dispatchers.IO) {
            MpvPlayer.extraArguments = MpvOptions.fromPrefs(prefs)
            MpvPlayer.preferredSubtitleLanguage = prefs[Settings.PreferredSubtitleLang]
            var lastSaved = 0L
            runCatching {
                active = MpvPlayer.startSession(s.link, s.choice.links.subtitles, s.title, s.startSeconds, windowId,
                    onProgress = { state ->
                        val now = System.currentTimeMillis()
                        if (state.durationMs > 0 && now - lastSaved > 30_000) { lastSaved = now; userStore.saveProgress(s.key, state.positionMs, state.durationMs) }
                    },
                    onEnd = { end, output -> scope.launch(Dispatchers.IO) { finishPlayback(s, end, output, windowId) } },
                )
            }.onFailure { fail(it.message ?: "Could not start the player"); withContext(Dispatchers.Main) { player = null } }
        }
    }

    private suspend fun finishPlayback(s: PlayerSession, end: PlaybackState, output: List<String>, windowId: Long?) {
        active = null
        val neverPlayed = end.durationMs <= 0 && end.positionMs <= 0
        if (!neverPlayed) lastPlayOutcome = "OK ${s.link.source} ${s.link.type} ${s.link.quality}p"
        if (neverPlayed && (player === s || windowId == null)) {
            // This source failed. Try the next one automatically, otherwise explain why.
            val reason = MpvPlayer.failureReason(output)
            System.err.println("ERROR playing ${s.link.source} (${s.link.type}) ${s.link.url.take(120)}: $reason")
            val next = s.fallbacks.firstOrNull()
            if (next != null) {
                withContext(Dispatchers.Main) {
                    message = "${s.link.source} failed ($reason). Trying ${next.name.ifBlank { next.source }}…"
                    val retry = PlayerSession(s.card, s.choice, next, s.startSeconds, s.title, s.key, s.fallbacks.drop(1)).also { it.started = true }
                    if (windowId != null) player = retry
                    launchPlayer(retry, windowId)
                }
            } else withContext(Dispatchers.Main) { player = null; fullscreen = false; message = "Could not play this title: $reason"; lastPlayOutcome = "FAILED $reason" }
            return
        }
        val saved = if (end.durationMs > 0) userStore.saveProgress(s.key, end.positionMs, end.durationMs) else userStore.read()
        withContext(Dispatchers.Main) {
            user = saved
            if (player === s) { player = null; fullscreen = false }
            if (prefs[Settings.AutoplayNext] && saved.progress[s.key]?.watched == true) playNext(s.card, s.choice.episode)
        }
    }

    /** Leaves the in-app player; progress is saved when mpv exits. */
    fun stopPlayer() { active?.stop(); if (active == null) { player = null; fullscreen = false } }

    /** Starts the episode after [current] straight away, using the best source for the preferred quality. */
    private fun playNext(card: Card, current: EpisodeItem) {
        val d = details?.takeIf { it.url == card.url } ?: return
        val list = d.episodes.filter { it.season == current.season && it.dubStatus == current.dubStatus }
        val next = list.getOrNull(list.indexOfFirst { it.data == current.data } + 1) ?: return
        if (list.indexOfFirst { it.data == current.data } < 0) return
        val api = Catalog.provider(card.apiName) ?: return
        scope.launch(Dispatchers.IO) {
            val links = runCatching { Catalog.links(api, next.data) }.getOrNull()?.takeIf { it.links.isNotEmpty() } ?: return@launch
            withContext(Dispatchers.Main) {
                message = "Playing next: ${next.name ?: "episode"}"
                start(LinkChoice(next, links), pickLink(links.links))
            }
        }
    }

    /** Quality 0 = best available; otherwise the closest quality at or below the preference. */
    private fun pickLink(links: List<PlayLink>): PlayLink {
        val wanted = prefs[Settings.PreferredQuality]
        if (wanted <= 0) return links.first()
        return links.filter { it.quality in 1..wanted }.maxByOrNull { it.quality } ?: links.first()
    }

    /** Opens a finished download in mpv. */
    fun playDownload(item: DownloadItem) {
        val file = downloads.fileOf(item)
        scope.launch(Dispatchers.IO) {
            runCatching { MpvPlayer.play(PlayLink("Download", item.title, file.absolutePath, "", emptyMap(), 0, "VIDEO"), emptyList(), item.title) }
                .onFailure { fail(it.message ?: "Could not start the player") }
        }
    }

    fun backup() {
        val target = FileChooser.save("Save backup", "cloudstream-backup-${java.time.LocalDate.now()}.json") ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                target.writeText(BackupFormat.encode(Backup(user = userStore.read(), settings = prefs.all(), repositories = extensions.repositories(), installed = extensions.installed())))
            }.onSuccess { fail("Backup saved to ${target.name}") }.onFailure { fail("Backup failed: ${it.message}") }
        }
    }

    /** Replaces library data and settings from a backup file, then reinstalls its extensions in the background. */
    fun restore() {
        val source = FileChooser.open("Restore backup") ?: return
        scope.launch(Dispatchers.IO) {
            val backup = runCatching { BackupFormat.decode(source.readText()) }.getOrElse { fail("Not a valid backup: ${it.message}"); return@launch }
            val restored = userStore.replace(backup.user)
            withContext(Dispatchers.Main) { user = restored; prefs.replaceAll(backup.settings - Settings.ExtraMpvArgs.key) }
            fail("Restoring ${backup.installed.size} extensions…")
            val count = extensions.restore(backup.repositories, backup.installed)
            withContext(Dispatchers.Main) { refreshProviders(); if (provider == null) provider = providers.firstOrNull(); loadHome() }
            fail("Restored backup: $count of ${backup.installed.size} extensions")
        }
    }

    fun clearHistory() { user = userStore.clearHistory() }

    fun setTheme(name: String) { prefs[Settings.Theme] = name }

    fun dismissMessage() { message = null }

    private fun fail(text: String) { scope.launch(Dispatchers.Main) { message = text } }
}

/** Download folder from settings, or ~/Videos/CloudStream by default. */
fun downloadFolder(prefs: Prefs): java.io.File =
    (prefs[Settings.DownloadPath].takeIf { it.isNotBlank() }?.let(::File) ?: File(System.getProperty("user.home"), "Videos/CloudStream")).apply { mkdirs() }
