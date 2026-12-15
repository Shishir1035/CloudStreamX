package com.lagradost.cloudstream4.desktop.downloads

import com.lagradost.cloudstream4.desktop.repo.safeUri

import com.lagradost.cloudstream4.desktop.AppDirs
import com.lagradost.cloudstream4.desktop.JsonStore
import com.lagradost.cloudstream4.desktop.SavedCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.io.RandomAccessFile
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.UUID

/**
 * A small persistent download queue. Direct video files are fetched over HTTP with resume support;
 * HLS streams are fetched segment by segment (AES-128 supported) and saved as .ts, or .mp4 for fragmented-MP4 playlists.
 */
class DownloadManager(
    private val folder: () -> File = { File(System.getProperty("user.home"), "Videos/CloudStream").apply { mkdirs() } },
    storeFile: File = File(AppDirs.configDir, "downloads.json"),
    parallel: Int = 2,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val store = JsonStore(storeFile, ListSerializer(DownloadItem.serializer())) { emptyList() }
    private val _items = MutableStateFlow(store.read().map { if (it.status == DownloadStatus.Downloading || it.status == DownloadStatus.Queued) it.copy(status = DownloadStatus.Failed, error = "Interrupted") else it })
    val items: StateFlow<List<DownloadItem>> = _items
    private val slots = Semaphore(parallel)
    private val jobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
    private val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build()

    fun fileOf(item: DownloadItem) = File(folder(), item.fileName)

    fun enqueue(card: SavedCard, episodeName: String?, episodeData: String, source: DownloadSource): DownloadItem {
        val ext = if (source.type == "VIDEO") extensionOf(source.url) else "ts"
        val base = sanitize(listOfNotNull(card.name, episodeName?.takeIf { it != card.name }).joinToString(" - "))
        val item = DownloadItem(UUID.randomUUID().toString(), card, episodeName, episodeData, source, uniqueName(base, ext))
        update { it + item }
        start(item)
        return item
    }

    fun cancel(id: String) { jobs.remove(id)?.cancel(); change(id) { it.copy(status = DownloadStatus.Cancelled) } }

    fun retry(id: String) { _items.value.firstOrNull { it.id == id }?.let { change(id) { i -> i.copy(status = DownloadStatus.Queued, error = null) }; start(it) } }

    fun remove(id: String, deleteFile: Boolean) {
        jobs.remove(id)?.cancel()
        _items.value.firstOrNull { it.id == id }?.let { if (deleteFile) { fileOf(it).delete(); File(fileOf(it).path + ".part").delete() } }
        update { list -> list.filterNot { it.id == id } }
    }

    private fun start(item: DownloadItem) {
        jobs[item.id] = scope.launch {
            slots.withPermit {
                change(item.id) { it.copy(status = DownloadStatus.Downloading) }
                runCatching {
                    if (item.source.type == "VIDEO") httpDownload(item) else hlsDownload(item)
                }.onSuccess {
                    change(item.id) { it.copy(status = DownloadStatus.Done, progress = 1f) }
                }.onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    change(item.id) { it.copy(status = DownloadStatus.Failed, error = e.message ?: e.javaClass.simpleName) }
                }
            }
        }
    }

    private suspend fun httpDownload(item: DownloadItem) {
        val target = fileOf(item).also { it.parentFile.mkdirs() }
        val part = File(target.path + ".part")
        val have = if (part.exists()) part.length() else 0L
        val req = HttpRequest.newBuilder(safeUri(item.source.url)).header("User-Agent", "CloudStream-Desktop")
        if (item.source.referer.isNotBlank()) req.header("Referer", item.source.referer)
        item.source.headers.forEach { (k, v) -> if (!k.equals("host", true) && !k.equals("content-length", true)) runCatching { req.header(k, v) } }
        if (have > 0) req.header("Range", "bytes=$have-")
        val res = client.send(req.build(), HttpResponse.BodyHandlers.ofInputStream())
        val resumed = res.statusCode() == 206
        check(res.statusCode() in 200..299) { "HTTP ${res.statusCode()}" }
        val total = res.headers().firstValueAsLong("Content-Length").orElse(0) + if (resumed) have else 0
        RandomAccessFile(part, "rw").use { out ->
            if (resumed) out.seek(have) else out.setLength(0)
            var done = if (resumed) have else 0L
            var lastReport = 0L
            val buffer = ByteArray(64 * 1024)
            res.body().use { input ->
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    done += n
                    check(done <= MAX_FILE_BYTES) { "File is larger than ${MAX_FILE_BYTES / 1024 / 1024 / 1024} GB" }
                    currentCoroutineContext().ensureActive()
                    val now = System.currentTimeMillis()
                    if (now - lastReport > 500) { lastReport = now; val d = done; change(item.id) { it.copy(bytes = d, totalBytes = total, progress = if (total > 0) d.toFloat() / total else 0f) } }
                }
            }
        }
        java.nio.file.Files.move(part.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        change(item.id) { it.copy(bytes = target.length(), totalBytes = target.length()) }
    }

    private fun hlsDownload(item: DownloadItem) {
        check(item.source.type == "M3U8") { "${item.source.type} streams cannot be downloaded yet" }
        val target = fileOf(item).also { it.parentFile.mkdirs() }
        val part = File(target.path + ".part")
        val headers = item.source.headers + (if (item.source.referer.isNotBlank()) mapOf("Referer" to item.source.referer) else emptyMap())
        val result = HlsDownloader(headers).download(item.source.url, part, { p -> change(item.id) { it.copy(progress = p) } }) {
            if (jobs[item.id]?.isCancelled == true) throw kotlinx.coroutines.CancellationException()
        }
        // Fragmented MP4 playlists produce a valid .mp4; classic ones a transport stream
        val final = if (result.isFragmentedMp4) File(target.parentFile, target.nameWithoutExtension + ".mp4") else target
        java.nio.file.Files.move(part.toPath(), final.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        change(item.id) { it.copy(fileName = final.name, bytes = final.length(), totalBytes = final.length()) }
    }

    private fun change(id: String, transform: (DownloadItem) -> DownloadItem) = update { list -> list.map { if (it.id == id) transform(it) else it } }

    private fun update(transform: (List<DownloadItem>) -> List<DownloadItem>) {
        _items.update(transform)
        store.write(_items.value)
    }

    private fun uniqueName(base: String, ext: String): String {
        var name = "$base.$ext"
        var n = 2
        while (File(folder(), name).exists() || _items.value.any { it.fileName == name }) name = "$base ($n).$ext".also { n++ }
        return name
    }

    private fun sanitize(text: String) = text.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+"), " ").replace(Regex("\\s+"), " ").trim().take(120).ifBlank { "video" }

    private companion object { const val MAX_FILE_BYTES = 50L * 1024 * 1024 * 1024 }

    private fun extensionOf(url: String) = url.substringBefore('?').substringAfterLast('.', "mp4").lowercase().takeIf { it.length in 2..4 && it.all(Char::isLetterOrDigit) } ?: "mp4"
}
