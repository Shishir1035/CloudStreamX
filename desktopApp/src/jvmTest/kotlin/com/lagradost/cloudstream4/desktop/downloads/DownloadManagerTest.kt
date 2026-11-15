package com.lagradost.cloudstream4.desktop.downloads

import com.lagradost.cloudstream4.desktop.SavedCard
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.net.InetSocketAddress
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Needs DL_TEST_FILE (a short video) and DL_HLS_DIR (plain/ and enc/ HLS folders); tests skip when unset. */
class DownloadManagerTest {
    private val card = SavedCard("My Show", "u", "api")

    private fun manager(dir: File) = DownloadManager({ File(dir, "dl").apply { mkdirs() } }, File(dir, "dl.json"), 2, CoroutineScope(SupervisorJob() + Dispatchers.IO))

    private fun waitDone(m: DownloadManager, id: String): DownloadItem {
        val end = System.currentTimeMillis() + 60_000
        while (System.currentTimeMillis() < end) {
            m.items.value.first { it.id == id }.let { if (it.status != DownloadStatus.Queued && it.status != DownloadStatus.Downloading) return it }
            Thread.sleep(100)
        }
        error("timed out")
    }

    @Test
    fun httpDownloadSendsHeadersAndWritesFile() {
        val src = System.getenv("DL_TEST_FILE")?.let(::File)?.takeIf { it.exists() } ?: return
        val dir = createTempDirectory("dl").toFile()
        var referer: String? = null
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/v.mp4") { ex -> referer = ex.requestHeaders.getFirst("Referer"); val b = src.readBytes(); ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) } }
            start()
        }
        try {
            val m = manager(dir)
            val item = m.enqueue(card, "Ep 1", "e1", DownloadSource("http://127.0.0.1:${server.address.port}/v.mp4", "https://ref/", emptyMap(), "VIDEO"))
            val done = waitDone(m, item.id)
            assertEquals(DownloadStatus.Done, done.status, done.error)
            assertEquals("https://ref/", referer)
            assertEquals(src.length(), m.fileOf(done).length())
            assertEquals("My Show - Ep 1.mp4", done.fileName)
            // survives a restart
            assertEquals(1, manager(dir).items.value.size)
        } finally { server.stop(0) }
    }

    private fun hlsRoundTrip(subdir: String) {
        val root = System.getenv("DL_HLS_DIR")?.let(::File)?.takeIf { File(it, subdir).isDirectory } ?: return
        val dir = createTempDirectory("dl").toFile()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { ex ->
                val f = File(root, ex.requestURI.path.removePrefix("/"))
                if (!f.isFile) { ex.sendResponseHeaders(404, -1); ex.close(); return@createContext }
                val b = f.readBytes(); ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
            start()
        }
        try {
            val m = manager(dir)
            val item = m.enqueue(card, null, "e", DownloadSource("http://127.0.0.1:${server.address.port}/$subdir/index.m3u8", "", emptyMap(), "M3U8"))
            val done = waitDone(m, item.id)
            assertEquals(DownloadStatus.Done, done.status, done.error)
            val out = m.fileOf(done)
            assertTrue(out.length() > 10_000, "output too small: ${out.length()}")
            // The result must be a playable video of the original length
            val probe = ProcessBuilder("ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", out.absolutePath).start()
            val seconds = probe.inputStream.bufferedReader().readText().trim().toDouble()
            assertTrue(seconds in 5.0..7.5, "duration was $seconds")
        } finally { server.stop(0) }
    }

    @Test
    fun hlsDownloadConcatenatesSegments() = hlsRoundTrip("plain")

    @Test
    fun hlsDownloadDecryptsAes128() = hlsRoundTrip("enc")

    @Test
    fun protectedHlsStreamFailsInsteadOfSavingGarbage() {
        val playlist = "#EXTM3U\n#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"skd://key\"\n#EXTINF:6,\nseg0.ts\n#EXT-X-ENDLIST\n".toByteArray()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { ex -> ex.sendResponseHeaders(200, playlist.size.toLong()); ex.responseBody.use { it.write(playlist) } }
            start()
        }
        try {
            val m = manager(createTempDirectory("dl").toFile())
            val item = m.enqueue(card, null, "e", DownloadSource("http://127.0.0.1:${server.address.port}/index.m3u8", "", emptyMap(), "M3U8"))
            val done = waitDone(m, item.id)
            assertEquals(DownloadStatus.Failed, done.status)
            assertTrue(done.error.orEmpty().contains("SAMPLE-AES"), "error was ${done.error}")
        } finally { server.stop(0) }
    }

    @Test
    fun cancelAndRemove() {
        val dir = createTempDirectory("dl").toFile()
        val m = manager(dir)
        val item = m.enqueue(card, null, "e", DownloadSource("http://127.0.0.1:9/never", "", emptyMap(), "VIDEO"))
        m.cancel(item.id)
        m.remove(item.id, deleteFile = true)
        assertTrue(m.items.value.isEmpty())
    }
}
