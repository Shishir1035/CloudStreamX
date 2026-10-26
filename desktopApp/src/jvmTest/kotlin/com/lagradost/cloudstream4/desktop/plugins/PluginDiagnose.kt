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
    private inline fun <T> timed(label: String, block: () -> T): T { val t = System.nanoTime(); try { return block() } finally { println("DIAG   TIME $label ${(System.nanoTime() - t) / 1_000_000} ms") } }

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
            runCatching { timed("load plugin") { loader.load(f) } }.onFailure { println("DIAG LOAD FAILED: ${stack(it)}"); return@onFailure }.onSuccess { println("DIAG loaded") }
            for (api in APIHolder.allProviders.filter { it !in before }) {
                println("DIAG provider '${api.name}' lang=${api.lang} url=${api.mainUrl} sections=${api.mainPage.size}")
                var firstUrl: String? = null
                for (section in api.mainPage.take(3)) {
                    runCatching { timed("home section '${section.name}'") { runBlocking { withTimeout(40_000) { api.getMainPage(1, MainPageRequest(section.name, section.data, section.horizontalImages)) } } } }
                        .onSuccess { r -> val n = r?.items?.sumOf { it.list.size } ?: 0; println("DIAG   home '${section.name}': ${r?.items?.size} lists, $n items"); if (firstUrl == null) firstUrl = r?.items?.firstOrNull()?.list?.firstOrNull()?.url }
                        .onFailure { println("DIAG   home '${section.name}' FAILED: ${stack(it)}") }
                }
                runCatching { timed("search") { runBlocking { withTimeout(40_000) { api.search("love", 1)?.items.orEmpty() } } } }
                    .onSuccess { println("DIAG   search 'love': ${it.size} results"); if (firstUrl == null) firstUrl = it.firstOrNull()?.url }
                    .onFailure { println("DIAG   search FAILED: ${stack(it)}") }
                val url = firstUrl ?: continue
                runCatching { timed("details") { runBlocking { withTimeout(60_000) { com.lagradost.cloudstream4.desktop.catalog.Catalog.details(api, url) } } } }
                    .onSuccess { d ->
                        println("DIAG   load ok: ${d?.name} (${d?.type}, ${d?.episodes?.size} entries)")
                        val data = d?.episodes?.firstOrNull()?.data ?: return@onSuccess
                        runCatching { timed("links") { runBlocking { withTimeout(90_000) { com.lagradost.cloudstream4.desktop.catalog.Catalog.links(api, data) } } } }
                            .onSuccess { l ->
                                println("DIAG   links: ${l.links.size} links, ${l.subtitles.size} subtitles; first=${l.links.firstOrNull()?.let { "${it.source} ${it.quality}p ${it.type} ${it.url.take(90)}" }}")
                                if (System.getenv("CS3_DIAG_LIST") != null) l.links.forEach { println("DIAG   LINK ${it.quality}p ${it.type} drm=${it.unsupportedDrm} key=${it.clearKeyHex != null} hdr=${it.headers.keys} ${it.url.take(150)}") }
                                if (System.getenv("CS3_DIAG_PLAY") != null) l.links.take(2).forEach { link -> println("DIAG   play ${link.quality}p ${link.type}: ${tryMpv(link)}") }
                            }
                            .onFailure { println("DIAG   links FAILED: ${stack(it)}") }
                    }
                    .onFailure { println("DIAG   load FAILED: ${stack(it)}") }
            }
        }
    }

    /** Plays 4 seconds headlessly with exactly the arguments the app would use; returns exit code and mpv's warnings. */
    private fun tryMpv(link: com.lagradost.cloudstream4.desktop.catalog.PlayLink): String {
        val mpv = com.lagradost.cloudstream4.desktop.player.MpvPlayer.findExecutable() ?: return "no mpv"
        val args = listOf(mpv, "--vo=null", "--ao=null", "--length=4", "--msg-level=all=warn") +
            com.lagradost.cloudstream4.desktop.player.MpvPlayer.arguments(link, "diag")
        println("DIAG     headers=${link.headers.keys} referer=${link.referer}")
        if (System.getenv("CS3_DIAG_DUMP") != null && !java.io.File(System.getenv("CS3_DIAG_DUMP")).exists()) { java.io.File(System.getenv("CS3_DIAG_DUMP")).writeText(link.url + "\n" + link.headers.entries.joinToString("\n") { "${it.key}\t${it.value}" }) }
        runCatching {
            val req = java.net.http.HttpRequest.newBuilder(java.net.URI.create(link.url)).header("Range", "bytes=0-1")
            link.headers.forEach { (k, v) -> runCatching { req.header(k, v) } }
            if (link.referer.isNotBlank() && link.headers.keys.none { it.equals("referer", true) }) req.header("Referer", link.referer)
            val res = java.net.http.HttpClient.newHttpClient().send(req.build(), java.net.http.HttpResponse.BodyHandlers.ofString())
            println("DIAG     http ${res.statusCode()} type=${res.headers().firstValue("content-type").orElse("")} body=${res.body().take(120).replace("\n", " ")}")
        }.onFailure { println("DIAG     http failed: $it") }
        val proc = ProcessBuilder(args).redirectErrorStream(true).start()
        val out = proc.inputStream.bufferedReader().readText()
        proc.waitFor()
        return "exit=${proc.exitValue()}\n" + out.lines().filter { Regex("ffmpeg|dash|demux|rror|ail|http|tls|open|stream", RegexOption.IGNORE_CASE).containsMatchIn(it) }.takeLast(6).joinToString("\n") { "DIAG       $it".take(260) }
    }
}
