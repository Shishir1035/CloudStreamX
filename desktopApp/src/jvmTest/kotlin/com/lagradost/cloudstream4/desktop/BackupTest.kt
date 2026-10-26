package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream4.desktop.repo.InstalledPlugin
import com.lagradost.cloudstream4.desktop.repo.RepositoryData
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BackupTest {
    private val officialRepo = "https://raw.githubusercontent.com/recloudstream/extensions/refs/heads/master/repo.json"

    @Test
    fun formatRoundTripsEverything() {
        val card = SavedCard("T", "u", "api")
        val user = UserData(favorites = listOf(card), bookmarks = listOf(Bookmark(card, WatchStatus.Watching.name, 1)), searchHistory = listOf("x"))
        val b = Backup(user = user, settings = mapOf("theme" to "Amoled"), repositories = listOf(RepositoryData("r", "https://r/repo.json")), installed = listOf(InstalledPlugin("P", "P", 2, "https://r/repo.json", "x/P.cs3")))
        assertEquals(b.copy(createdAt = 0), BackupFormat.decode(BackupFormat.encode(b)).copy(createdAt = 0))
        assertFailsWith<Exception> { BackupFormat.decode("not json") }
    }

    @Test
    fun restoreReinstallsExtensionsFromBackup() {
        val dir = createTempDirectory("bk").toFile()
        val m = ExtensionManager(File(dir, "cfg"), File(dir, "plugins"), File(dir, "cache"))
        val repo = m.addRepository(officialRepo)!!
        m.install(m.available().first { it.plugin.internalName == "InternetArchiveProvider" })
        val backup = Backup(user = UserData(), settings = emptyMap(), repositories = m.repositories(), installed = m.installed())

        val dir2 = createTempDirectory("bk2").toFile()
        val fresh = ExtensionManager(File(dir2, "cfg"), File(dir2, "plugins"), File(dir2, "cache"))
        assertEquals(1, fresh.restore(backup.repositories, backup.installed))
        assertEquals(listOf(repo), fresh.repositories())
        assertTrue(fresh.installed().any { it.internalName == "InternetArchiveProvider" })
        fresh.removeRepository(repo); m.removeRepository(repo)
    }
}
