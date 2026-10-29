package com.lagradost.cloudstream4.desktop.repo

import java.io.File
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

/** Minimal JDK HTTP client for repo/plugin traffic; independent of the provider network stack. */
object Http {
    private val client = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(15))
        .build()
    private val noRedirect = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NEVER)
        .connectTimeout(Duration.ofSeconds(15))
        .build()

    private fun request(url: String) = HttpRequest.newBuilder(safeUri(url))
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

    fun getText(url: String): String {
        val res = client.send(request(rewrite(url)), HttpResponse.BodyHandlers.ofString())
        check(res.statusCode() in 200..299) { "HTTP ${res.statusCode()} for $url" }
        return res.body()
    }

    /** The Location header of a redirect, used to resolve shortener codes. */
    fun redirectTarget(url: String): String? =
        noRedirect.send(request(url), HttpResponse.BodyHandlers.discarding()).headers().firstValue("Location").orElse(null)

    fun download(url: String, to: File) {
        val res = client.send(request(rewrite(url)), HttpResponse.BodyHandlers.ofFile(to.toPath()))
        check(res.statusCode() in 200..299) { "HTTP ${res.statusCode()} for $url" }
    }
}
