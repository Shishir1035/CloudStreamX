package com.lagradost.cloudstream4.desktop.repo

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Like URI.create, but tolerates characters that repositories and providers often leave unencoded (spaces in
 * "CNC Verse.cs3", "|", quotes...): they are percent-encoded, while existing %XX escapes are kept.
 */
fun safeUri(url: String): URI = URI.create(buildString(url.length) {
    for (c in url.trim()) {
        if (c.code <= 0x20 || c.code >= 0x7f || c in "\"<>\\^`{|}") c.toString().toByteArray(Charsets.UTF_8).forEach { append('%').append("%02X".format(it.toInt() and 0xFF)) }
        else append(c)
    }
})

/**
 * Repositories and extensions are code that runs with the user's full rights, so they are only fetched over https:
 * plain http would let anyone on the network path swap in their own extension. Loopback is allowed for local testing.
 */
fun secureUri(url: String): URI = safeUri(url).also { uri ->
    val loopback = uri.host?.lowercase() in setOf("localhost", "127.0.0.1", "[::1]")
    require(uri.scheme.equals("https", true) || (uri.scheme.equals("http", true) && loopback)) { "Refusing $url: repositories and extensions must use https" }
}

/** Minimal JDK HTTP client for repo/plugin traffic; independent of the provider network stack. */
object Http {
    /** Largest repo.json / plugins.json and largest extension file accepted; real ones are a few MB at most. */
    const val MAX_TEXT_BYTES = 16L * 1024 * 1024
    const val MAX_FILE_BYTES = 256L * 1024 * 1024

    private val client = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(15))
        .build()
    private val noRedirect = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NEVER)
        .connectTimeout(Duration.ofSeconds(15))
        .build()

    private fun request(url: String) = HttpRequest.newBuilder(secureUri(url))
        .timeout(Duration.ofSeconds(60))
        .header("User-Agent", "CloudStream-Desktop")
        .build()

    /** Optional url rewrite applied to repo/plugin downloads (e.g. the jsDelivr mirror for GitHub raw links). */
    @Volatile var rewrite: (String) -> String = { it }

    private val githubRaw = Regex("^https://raw.githubusercontent.com/([A-Za-z0-9-]+)/([A-Za-z0-9_.-]+)/(.*)$")

    /** raw.githubusercontent.com/user/repo/ref/path -> cdn.jsdelivr.net/gh/user/repo@ref/path */
    fun toJsDelivr(url: String): String {
        val (user, repo, rest) = githubRaw.find(url)?.destructured ?: return url
        return "https://cdn.jsdelivr.net/gh/$user/$repo@$rest"
    }

    /** Streams the response body of [url] into [sink], failing once it exceeds [limit] bytes. */
    private fun fetch(url: String, limit: Long, sink: OutputStream) {
        val res = client.send(request(rewrite(url)), HttpResponse.BodyHandlers.ofInputStream())
        res.body().use { input ->
            check(res.statusCode() in 200..299) { "HTTP ${res.statusCode()} for $url" }
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                check(total <= limit) { "$url is larger than ${limit / 1024 / 1024} MB" }
                sink.write(buffer, 0, n)
            }
        }
    }

    fun getText(url: String): String = ByteArrayOutputStream().also { fetch(url, MAX_TEXT_BYTES, it) }.toString(Charsets.UTF_8)

    /** The Location header of a redirect, used to resolve shortener codes. */
    fun redirectTarget(url: String): String? =
        noRedirect.send(request(url), HttpResponse.BodyHandlers.discarding()).headers().firstValue("Location").orElse(null)

    fun download(url: String, to: File) = to.outputStream().use { fetch(url, MAX_FILE_BYTES, it) }
}
