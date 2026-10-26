package com.lagradost.cloudstream4.desktop.plugins

import com.lagradost.cloudstream3.APIHolder
import java.net.URI
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertTrue

/** End to end: download a real official plugin, convert, load, and use its provider. */
class DesktopPluginLoaderTest {
    private val base = "https://raw.githubusercontent.com/recloudstream/extensions/builds"

    private fun download(name: String, dir: File) = File(dir, "$name.cs3").also {
        it.writeBytes(URI("$base/$name.cs3").toURL().readBytes())
    }

    @Test
    fun officialPluginsLoadAndRegisterProviders() {
        val dir = createTempDirectory("cs-plugins").toFile()
        val loader = DesktopPluginLoader(File(dir, "cache"))
        for (name in listOf("DailymotionProvider", "InternetArchiveProvider", "InvidiousProvider", "TwitchProvider", "YoutubeProvider")) {
            val before = APIHolder.allProviders.size
            loader.load(download(name, dir))
            assertTrue(APIHolder.allProviders.size > before, "$name registered no MainAPI")
        }
    }
}
