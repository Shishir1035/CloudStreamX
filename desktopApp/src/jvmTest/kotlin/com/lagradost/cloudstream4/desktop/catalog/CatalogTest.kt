package com.lagradost.cloudstream4.desktop.catalog

import com.lagradost.cloudstream4.desktop.plugins.DesktopPluginLoader
import kotlinx.coroutines.runBlocking
import java.io.File
import java.net.URI
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Search -> details -> playable links through an official plugin, as the UI will do it. */
class CatalogTest {
    @Test
    fun searchDetailsAndLinks() = runBlocking {
        val dir = createTempDirectory("cat").toFile()
        val cs3 = File(dir, "InternetArchive.cs3").apply {
            writeBytes(URI("https://raw.githubusercontent.com/recloudstream/extensions/builds/InternetArchiveProvider.cs3").toURL().readBytes())
        }
        DesktopPluginLoader(File(dir, "cache")).load(cs3)
        val api = assertNotNull(Catalog.providers().firstOrNull { it.name.replace(" ", "").contains("InternetArchive", true) })
        val cards = listOf("nosferatu", "charlie chaplin", "public domain movie", "film", "classic movie").firstNotNullOfOrNull { q ->
            Catalog.search(api, q).also { println("query '$q' -> ${it.size}") }.takeIf { it.isNotEmpty() }
        }
        assertNotNull(cards, "no query returned results")
        val found = cards.take(8).firstNotNullOfOrNull { card ->
            val details = Catalog.details(api, card.url)?.takeIf { it.episodes.isNotEmpty() } ?: return@firstNotNullOfOrNull null
            val links = Catalog.links(api, details.episodes.first().data)
            (details to links).takeIf { links.links.isNotEmpty() }
        }
        val (details, links) = assertNotNull(found, "none of ${cards.size} results yielded links")
        println("catalog ok: '${details.name}' ${links.links.size} links, first=${links.links.first().url}")
    }
}
