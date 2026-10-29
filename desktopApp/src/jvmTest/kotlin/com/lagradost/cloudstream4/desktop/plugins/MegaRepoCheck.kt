package com.lagradost.cloudstream4.desktop.plugins

import com.lagradost.cloudstream3.plugins.RepositoryManager
import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import com.lagradost.cloudstream4.desktop.compat.DesktopContext
import java.io.File
import java.util.Collections
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertTrue

/** MEGA_CS3=<MegaProvider.cs3>: loading it must add its repositories through RepositoryManager (runs the plugin). */
class MegaRepoCheck {
    @Test
    fun megaAddsRepositories() {
        val cs3 = System.getenv("MEGA_CS3")?.let(::File)?.takeIf { it.exists() } ?: return
        val added = Collections.synchronizedList(mutableListOf<String>())
        RepositoryManager.host = object : RepositoryManager.Host {
            override fun repositories() = emptyList<RepositoryData>()
            override fun add(url: String) = true.also { added += url }
        }
        try {
            val work = createTempDirectory("mega").toFile()
            DesktopPluginLoader(File(work, "cache"), DesktopContext(File(work, "prefs"))).load(cs3)
            val end = System.currentTimeMillis() + 30_000
            while (added.size < 2 && System.currentTimeMillis() < end) Thread.sleep(200)
            Thread.sleep(2000)
            println("MEGA added ${added.size} repositories: ${added.take(40)}")
            assertTrue(added.isNotEmpty(), "Mega added no repositories")
        } finally {
            RepositoryManager.host = null
        }
    }
}
