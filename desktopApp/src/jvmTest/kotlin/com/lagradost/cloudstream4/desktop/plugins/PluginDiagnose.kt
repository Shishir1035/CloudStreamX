package com.lagradost.cloudstream4.desktop.plugins

import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream4.desktop.catalog.ErrorText
import com.lagradost.cloudstream4.desktop.compat.DesktopContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test

/**
 * Debug aid, not a pass/fail test. CS3_DIAG=<dir of .cs3> (plugins YOU installed and trust; loading runs their code).
 * Loads each, then calls home pages, search, load and loadLinks and prints the first failure of each with its stack.
 */
class PluginDiagnose {
    private fun stack(t: Throwable) = generateSequence(t) { it.cause?.takeIf { c -> c !== it } }.last().let { r ->
        "${r.javaClass.name}: ${r.message}\n" + r.stackTrace.take(8).joinToString("\n") { "        at $it" }
    }

    @Test
    fun diagnose() {
        val dir = System.getenv("CS3_DIAG")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val only = System.getenv("CS3_DIAG_ONLY")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
        val work = createTempDirectory("diag").toFile()
        val loader = DesktopPluginLoader(File(work, "cache"), DesktopContext(File(work, "prefs")))
        for (f in dir.listFiles { x -> x.extension == "cs3" }!!.sortedBy { it.name }.filter { only == null || it.nameWithoutExtension in only }) {
            println("DIAG ===== ${f.nameWithoutExtension}")
            val before = APIHolder.allProviders.toList()
            runCatching { loader.load(f) }.onFailure { println("DIAG LOAD FAILED: ${stack(it)}"); return@onFailure }.onSuccess { println("DIAG loaded") }
            for (api in APIHolder.allProviders.filter { it !in before }) {
                println("DIAG provider '${api.name}' lang=${api.lang} url=${api.mainUrl} sections=${api.mainPage.size}")
                var firstUrl: String? = null
                for (section in api.mainPage.take(3)) {
                    runCatching { runBlocking { withTimeout(40_000) { api.getMainPage(1, MainPageRequest(section.name, section.data, section.horizontalImages)) } } }
                        .onSuccess { r -> val n = r?.items?.sumOf { it.list.size } ?: 0; println("DIAG   home '${section.name}': ${r?.items?.size} lists, $n items"); if (firstUrl == null) firstUrl = r?.items?.firstOrNull()?.list?.firstOrNull()?.url }
                        .onFailure { println("DIAG   home '${section.name}' FAILED: ${stack(it)}") }
                }
                runCatching { runBlocking { withTimeout(40_000) { api.search("love", 1)?.items.orEmpty() } } }
                    .onSuccess { println("DIAG   search 'love': ${it.size} results"); if (firstUrl == null) firstUrl = it.firstOrNull()?.url }
                    .onFailure { println("DIAG   search FAILED: ${stack(it)}") }
                val url = firstUrl ?: continue
                runCatching { runBlocking { withTimeout(60_000) { com.lagradost.cloudstream4.desktop.catalog.Catalog.details(api, url) } } }
                    .onSuccess { d ->
                        println("DIAG   load ok: ${d?.name} (${d?.type}, ${d?.episodes?.size} entries)")
                        val data = d?.episodes?.firstOrNull()?.data ?: return@onSuccess
                        runCatching { runBlocking { withTimeout(90_000) { com.lagradost.cloudstream4.desktop.catalog.Catalog.links(api, data) } } }
                            .onSuccess { l -> println("DIAG   links: ${l.links.size} links, ${l.subtitles.size} subtitles; first=${l.links.firstOrNull()?.let { "${it.source} ${it.quality}p ${it.type} ${it.url.take(90)}" }}") }
                            .onFailure { println("DIAG   links FAILED: ${stack(it)}") }
                    }
                    .onFailure { println("DIAG   load FAILED: ${stack(it)}") }
            }
        }
    }
}
