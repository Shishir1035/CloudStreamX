package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream3.APIHolder
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExtensionManagerTest {
    private fun manager(dir: File) = ExtensionManager(File(dir, "cfg"), File(dir, "plugins"), File(dir, "cache"))
    private val officialRepo = "https://raw.githubusercontent.com/recloudstream/extensions/refs/heads/master/repo.json"
    private fun hasProvider(name: String) = APIHolder.allProviders.any { it.name.contains(name, ignoreCase = true) }

    @Test
    fun fullLifecycleAgainstOfficialRepository() {
        val dir = createTempDirectory("ext").toFile()
        val m = manager(dir)
        assertNull(m.addRepository("this is not a repo"))
        val repo = assertNotNull(m.addRepository(officialRepo))
        assertEquals(listOf(repo), m.repositories())

        val listing = m.available().first { it.plugin.internalName == "DailymotionProvider" }
        m.install(listing)
        assertTrue(hasProvider("Dailymotion"))
        assertEquals(listOf("DailymotionProvider"), m.installed().map { it.internalName })

        // A fresh manager (new app start) restores repos + plugins from disk
        val restarted = manager(dir)
        assertEquals(listOf(repo), restarted.repositories())
        assertTrue(restarted.loadAll().values.all { it == null })

        restarted.removeRepository(repo)
        assertTrue(!hasProvider("Dailymotion"), "provider still registered after repo removal")
        assertTrue(restarted.installed().isEmpty())
        assertTrue(restarted.repositories().isEmpty())
    }
}
