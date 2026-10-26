package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.lagradost.cloudstream4.desktop.ExtensionManager
import com.lagradost.cloudstream4.desktop.Prefs
import com.lagradost.cloudstream4.desktop.Settings
import com.lagradost.cloudstream4.desktop.UserDataStore
import com.lagradost.cloudstream4.desktop.downloads.DownloadManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertTrue

/** Renders each tab off-screen (no window, no desktop capture); set UI_SHOTS=<dir> to keep the PNGs. */
@OptIn(ExperimentalComposeUiApi::class)
class UiRenderTest {
    @Test
    fun everyTabRenders() {
        val dir = createTempDirectory("ui").toFile()
        val model = AppModel(
            CoroutineScope(SupervisorJob() + Dispatchers.Default),
            ExtensionManager(File(dir, "cfg"), File(dir, "plugins"), File(dir, "cache")),
            UserDataStore(File(dir, "user.json")),
            prefs = Prefs(File(dir, "settings.json")).also { it[Settings.SetupDone] = true },
            downloads = DownloadManager({ File(dir, "dl") }, File(dir, "dl.json")),
        )
        val shots = System.getenv("UI_SHOTS")?.let(::File)?.also { it.mkdirs() }
        val scene = ImageComposeScene(1280, 800, Density(1f)) { App(model) }
        try {
            for (tab in Tab.entries) {
                model.tab = tab
                var image = scene.render(0)
                repeat(3) { image = scene.render((it + 1) * 100_000_000L) }
                val png = image.encodeToData(EncodedImageFormat.PNG)!!.bytes
                assertTrue(png.size > 5_000, "$tab rendered an empty frame")
                shots?.let { File(it, "${tab.name}.png").writeBytes(png) }
            }
        } finally {
            scene.close()
        }
    }

    @Test
    fun homeWithContentRenders() {
        val dir = createTempDirectory("ui").toFile()
        val model = AppModel(
            CoroutineScope(SupervisorJob() + Dispatchers.Default),
            ExtensionManager(File(dir, "cfg"), File(dir, "plugins"), File(dir, "cache")),
            UserDataStore(File(dir, "user.json")),
            autoLoad = false,
            prefs = Prefs(File(dir, "settings.json")).also { it[Settings.SetupDone] = true },
            downloads = DownloadManager({ File(dir, "dl") }, File(dir, "dl.json")),
        )
        DemoData.populate(model)
        val shots = System.getenv("UI_SHOTS")?.let(::File)?.also { it.mkdirs() }
        val scene = ImageComposeScene(1280, 800, Density(1f)) { App(model) }
        try {
            var image = scene.render(0)
            // Give the poster downloads time to land between frames
            repeat(12) { Thread.sleep(400); image = scene.render((it + 1) * 400_000_000L) }
            val png = image.encodeToData(EncodedImageFormat.PNG)!!.bytes
            assertTrue(png.size > 20_000, "home with content rendered too little")
            shots?.let { File(it, "HomeContent.png").writeBytes(png) }
        } finally {
            scene.close()
        }
    }

    private fun demoModel(): AppModel {
        val dir = createTempDirectory("ui").toFile()
        return AppModel(
            CoroutineScope(SupervisorJob() + Dispatchers.Default),
            ExtensionManager(File(dir, "cfg"), File(dir, "plugins"), File(dir, "cache")),
            UserDataStore(File(dir, "user.json")),
            autoLoad = false,
            prefs = Prefs(File(dir, "settings.json")).also { it[Settings.SetupDone] = true },
            downloads = DownloadManager({ File(dir, "dl") }, File(dir, "dl.json")),
        ).also { DemoData.populate(it) }
    }

    private fun shot(model: AppModel, name: String, settleMs: Long = 4000) {
        val shots = System.getenv("UI_SHOTS")?.let(::File)?.also { it.mkdirs() }
        val scene = ImageComposeScene(1280, 800, Density(1f)) { App(model) }
        try {
            var image = scene.render(0)
            repeat((settleMs / 400).toInt()) { Thread.sleep(400); image = scene.render((it + 1) * 400_000_000L) }
            val png = image.encodeToData(EncodedImageFormat.PNG)!!.bytes
            assertTrue(png.size > 10_000, "$name rendered too little")
            shots?.let { File(it, "$name.png").writeBytes(png) }
        } finally {
            scene.close()
        }
    }

    @Test
    fun searchAndLibraryAndDetailsRender() {
        val m = demoModel()
        m.tab = Tab.Search; m.query = "night"; m.searchedQuery = "night"; m.searchResults = DemoData.cards()
        shot(m, "SearchResults")
        m.tab = Tab.Library; m.bookmarkFilter = com.lagradost.cloudstream4.desktop.WatchStatus.Watching
        shot(m, "LibraryScreen")
        val card = DemoData.cards().first()
        m.detailsCard = card
        m.details = m.heroDetails[m.heroKey(m.heroCards.first())]!!.copy(
            isSingle = false,
            episodes = (1..6).map { com.lagradost.cloudstream4.desktop.catalog.EpisodeItem("e$it", "Episode title $it", 1, it, null, "A short synopsis of what happens in this episode of the show.", 24) },
        )
        shot(m, "DetailsScreen")
    }

    @Test
    fun settingsPagesRender() {
        val m = demoModel()
        m.tab = Tab.Settings
        for (page in SettingsPage.entries) {
            m.settingsPage = page
            shot(m, "Settings-${page.name}", 800)
        }
    }

    @Test
    fun setupWizardShowsOnFirstRun() {
        val dir = createTempDirectory("ui").toFile()
        val m = AppModel(
            CoroutineScope(SupervisorJob() + Dispatchers.Default),
            ExtensionManager(File(dir, "cfg"), File(dir, "plugins"), File(dir, "cache")),
            UserDataStore(File(dir, "user.json")), autoLoad = false,
            prefs = Prefs(File(dir, "settings.json")),
            downloads = DownloadManager({ File(dir, "dl") }, File(dir, "dl.json")),
        )
        shot(m, "SetupWizard", 800)
    }

    /** Prints average and worst frame time for Home and Search grids; software-rendered, so it shows composition cost only. */
    @Test
    fun framePerformance() {
        val m = demoModel()
        val scene = ImageComposeScene(1280, 800, Density(1f)) { App(m) }
        try {
            fun measure(label: String, frames: Int = 60) {
                var t = 0L
                repeat(10) { scene.render(t); t += 16_000_000 }
                val times = (0 until frames).map { val s = System.nanoTime(); scene.render(t); t += 16_000_000; (System.nanoTime() - s) / 1e6 }
                println("PERF $label avg=%.1fms worst=%.1fms".format(times.average(), times.max()))
            }
            Thread.sleep(3000)
            measure("home")
            m.tab = Tab.Search; m.searchedQuery = "x"; m.searchResults = DemoData.cards() + DemoData.cards("b") + DemoData.cards("c")
            measure("search-grid")
        } finally { scene.close() }
    }

    @Test
    fun duplicateItemsFromProvidersDoNotCrashLists() {
        val m = demoModel()
        val dupes = DemoData.cards() + DemoData.cards()
        m.homeRows = listOf(com.lagradost.cloudstream4.desktop.catalog.HomeRow("Dup", dupes))
        m.tab = Tab.Search; m.searchedQuery = "x"; m.searchResults = dupes
        shot(m, "DupSearch", 800)
        m.tab = Tab.Home
        shot(m, "DupHome", 800)
        m.detailsCard = dupes.first()
        m.details = m.heroDetails[m.heroKey(m.heroCards.first())]!!.copy(isSingle = false, episodes = (1..3).flatMap { listOf(com.lagradost.cloudstream4.desktop.catalog.EpisodeItem("same", "E", 1, 1, null, null)) }, recommendations = dupes)
        shot(m, "DupDetails", 800)
    }
}
