package com.lagradost.cloudstream4.desktop.downloads

import com.lagradost.cloudstream4.desktop.repo.safeUri

import java.io.File
import java.io.OutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Downloads an HLS stream by fetching its segments and concatenating them (decrypting AES-128 when needed). */
class HlsDownloader(private val headers: Map<String, String>, private val client: HttpClient = defaultClient) {
    class Result(val isFragmentedMp4: Boolean)

    private class Key(val uri: String, val iv: ByteArray?)
    private class Segment(val uri: String, val sequence: Long, val key: Key?)

    private fun get(url: String): ByteArray {
        val req = HttpRequest.newBuilder(safeUri(url)).timeout(Duration.ofSeconds(60)).header("User-Agent", "CloudStream-Desktop")
        headers.forEach { (k, v) -> if (!k.equals("host", true) && !k.equals("content-length", true)) runCatching { req.header(k, v) } }
        val res = client.send(req.build(), HttpResponse.BodyHandlers.ofInputStream())
        res.body().use { input ->
            check(res.statusCode() in 200..299) { "HTTP ${res.statusCode()} for $url" }
            val data = input.readNBytes(MAX_PART_BYTES + 1)
            check(data.size <= MAX_PART_BYTES) { "A playlist part is larger than ${MAX_PART_BYTES / 1024 / 1024} MB: $url" }
            return data
        }
    }

    private fun resolve(base: String, ref: String) = safeUri(base).resolve(safeUri(ref)).toString()

    /** Follows a master playlist to its highest-bandwidth media playlist. */
    private fun mediaPlaylist(url: String): Pair<String, String> {
        var current = url
        repeat(4) {
            val text = String(get(current))
            check(text.startsWith("#EXTM3U")) { "Not an HLS playlist" }
            if (!text.contains("#EXT-X-STREAM-INF")) return current to text
            val lines = text.lines()
            val best = lines.indices.filter { lines[it].startsWith("#EXT-X-STREAM-INF") }.maxByOrNull { i ->
                Regex("(?<![A-Z-])BANDWIDTH=(\\d+)").find(lines[i])?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            }!!
            current = resolve(current, lines.drop(best + 1).first { it.isNotBlank() && !it.startsWith("#") })
        }
        error("Playlist nesting too deep")
    }

    private fun attr(line: String, name: String) =
        Regex("(?<![A-Z-])$name=(\"[^\"]*\"|[^,]*)").find(line)?.groupValues?.get(1)?.trim('"')

    /**
     * The decryption key an EXT-X-KEY line announces, or null for METHOD=NONE. Only whole-segment AES-128 can be
     * undone here; saving SAMPLE-AES or DRM streams as they are would produce a file that looks fine but never plays.
     */
    private fun keyOf(line: String, base: String): Key? = when (val method = attr(line, "METHOD")) {
        null, "NONE" -> null
        "AES-128" -> Key(
            resolve(base, attr(line, "URI") ?: error("Broken playlist: AES-128 key without URI")),
            attr(line, "IV")?.removePrefix("0x")?.removePrefix("0X")?.chunked(2)?.map { it.toInt(16).toByte() }?.toByteArray(),
        )
        else -> error("This stream is protected ($method) and cannot be downloaded")
    }

    /** Writes the stream to [out]; [progress] gets 0..1; [checkCancelled] should throw to abort. */
    fun download(playlistUrl: String, out: File, progress: (Float) -> Unit, checkCancelled: () -> Unit): Result {
        val (mediaUrl, text) = mediaPlaylist(playlistUrl)
        val segments = ArrayList<Segment>()
        var key: Key? = null
        var sequence = Regex("#EXT-X-MEDIA-SEQUENCE:(\\d+)").find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        var initUri: String? = null
        for (line in text.lines()) {
            when {
                line.startsWith("#EXT-X-KEY") -> key = keyOf(line, mediaUrl)
                line.startsWith("#EXT-X-MAP") -> initUri = resolve(mediaUrl, attr(line, "URI") ?: error("Broken playlist: EXT-X-MAP without URI"))
                line.isNotBlank() && !line.startsWith("#") -> segments += Segment(resolve(mediaUrl, line.trim()), sequence++, key)
            }
        }
        check(segments.isNotEmpty()) { "Playlist has no segments" }
        check(segments.size <= MAX_SEGMENTS) { "Playlist has too many segments (live stream?)" }
        val keys = HashMap<String, ByteArray>()
        out.parentFile?.mkdirs()
        out.outputStream().buffered().use { sink ->
            var written = 0L
            initUri?.let { get(it).also { d -> written += d.size; sink.write(d) } }
            segments.forEachIndexed { i, seg ->
                checkCancelled()
                val data = get(seg.uri)
                written += data.size
                check(written <= MAX_TOTAL_BYTES) { "Download is larger than ${MAX_TOTAL_BYTES / 1024 / 1024 / 1024} GB" }
                writeSegment(sink, data, seg, keys)
                progress((i + 1f) / segments.size)
            }
        }
        return Result(isFragmentedMp4 = initUri != null)
    }

    private fun writeSegment(sink: OutputStream, data: ByteArray, seg: Segment, keys: MutableMap<String, ByteArray>) {
        val key = seg.key ?: return sink.write(data)
        val keyBytes = keys.getOrPut(key.uri) { get(key.uri) }
        val iv = key.iv ?: ByteArray(16).also { for (j in 0 until 8) it[15 - j] = (seg.sequence shr (8 * j)).toByte() }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv)) }
        sink.write(cipher.doFinal(data))
    }

    companion object {
        /** Limits so a hostile or endless (live) playlist cannot fill memory or disk. */
        private const val MAX_PART_BYTES = 64 * 1024 * 1024
        private const val MAX_SEGMENTS = 20_000
        private const val MAX_TOTAL_BYTES = 20L * 1024 * 1024 * 1024
        private val defaultClient: HttpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build()
    }
}
