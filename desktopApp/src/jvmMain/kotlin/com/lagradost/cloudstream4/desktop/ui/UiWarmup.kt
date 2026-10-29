package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.lagradost.cloudstream4.desktop.ExtensionManager
import com.lagradost.cloudstream4.desktop.Prefs
import com.lagradost.cloudstream4.desktop.Settings
import com.lagradost.cloudstream4.desktop.UserDataStore
import com.lagradost.cloudstream4.desktop.catalog.ActorItem
import com.lagradost.cloudstream4.desktop.catalog.Card
import com.lagradost.cloudstream4.desktop.catalog.Details
import com.lagradost.cloudstream4.desktop.catalog.EpisodeItem
import com.lagradost.cloudstream4.desktop.catalog.HomeRow
import com.lagradost.cloudstream4.desktop.catalog.PlayLink
import com.lagradost.cloudstream4.desktop.downloads.DownloadManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import kotlin.io.path.createTempDirectory

/**
 * The JVM loads and compiles UI code the first time a screen appears, which shows up as a 100+ ms stall the first
 * time you open Search, scroll Home, etc. Shortly after launch this renders every screen once off-screen with
 * throwaway sample data, so those costs are paid before the user gets there.
 * Compose only allows one UI thread, so the work runs on the Swing thread one frame at a time, yielding in between.
 */
@OptIn(ExperimentalComposeUiApi::class)
object UiWarmup {
    fun start(delayMs: Long = 1200) {
        @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
        kotlinx.coroutines.GlobalScope.launch(Dispatchers.Main) {
            kotlinx.coroutines.delay(delayMs)
            val started = System.currentTimeMillis()
            runCatching { run() }
                .onSuccess { System.err.println("ui-warmup: done in ${System.currentTimeMillis() - started} ms") }
                .onFailure { System.err.println("ui-warmup: skipped ($it)") }
        }
    }

    private suspend fun run() {
        val dir = createTempDirectory("cloudstream-warmup").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val model = AppModel(
                scope, ExtensionManager(File(dir, "cfg"), File(dir, "plugins"), File(dir, "cache")), UserDataStore(File(dir, "user.json")),
                autoLoad = false, prefs = Prefs(File(dir, "settings.json")).also { it[Settings.SetupDone] = true },
                downloads = DownloadManager({ File(dir, "dl") }, File(dir, "dl.json")),
            )
            val cards = (1..24).map { Card("Title $it", "warmup/$it", "Warmup", null, null, if (it % 3 == 0) "TvSeries" else "Movie", "HD", 7.5, it % 2 == 0, true) }
            model.providers += "Warmup"; model.provider = "Warmup"
            model.homeRows = (1..6).map { HomeRow("Row $it", cards) }
            val scene = ImageComposeScene(1280, 800, Density(1f)) { App(model) }
            var time = 0L
            // One frame per UI event-loop turn, so real input and drawing get in between
            suspend fun frames(n: Int = 3) = repeat(n) { scene.render(time); time += 16_000_000; kotlinx.coroutines.delay(8) }
            try {
                frames()
                repeat(6) { i -> model.homeListState.scrollToItem(i); frames(2) }
                Tab.entries.forEach { model.tab = it; frames() }
                model.tab = Tab.Search; model.query = "warm"; model.searchedQuery = "warm"; model.searchResults = cards; frames()
                model.searchGridState.scrollToItem(12); frames(2)
                model.tab = Tab.Home
                val episodes = (1..12).map { EpisodeItem("e$it", "Episode $it", 1 + it / 7, it, null, "Synopsis", 24) }
                model.detailsCard = cards[0]
                model.details = Details("Title", "warmup/1", "Warmup", "TvSeries", null, null, "Plot", 2024, listOf("Drama"), episodes, false,
                    actors = listOf(ActorItem("Actor", null, "Role")), recommendations = cards, dubStatuses = listOf("Subbed", "Dubbed"))
                frames()
                model.detailsListState.scrollToItem(8); frames(2)
                model.linkChoice = AppModel.LinkChoice(episodes[0]).also { it.addLink(PlayLink("Warmup", "Source", "http://localhost/v.m3u8", "", emptyMap(), 1080, "M3U8")) }
                frames()
                model.linkChoice = null; model.closeDetails()
                model.tab = Tab.Settings
                (listOf(null) + SettingsPage.entries.filter { it != SettingsPage.Extensions }).forEach { model.settingsPage = it; frames(2) }
            } finally {
                scene.close()
            }
        } finally {
            scope.cancel()
            dir.deleteRecursively()
        }
    }
}
