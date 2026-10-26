package com.lagradost.cloudstream4.desktop.repo

import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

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

    private fun request(url: String) = HttpRequest.newBuilder(URI.create(url))
        .timeout(Duration.ofSeconds(60))
        .header("User-Agent", "CloudStream-Desktop")
        .build()

    fun getText(url: String): String {
        val res = client.send(request(url), HttpResponse.BodyHandlers.ofString())
        check(res.statusCode() in 200..299) { "HTTP ${res.statusCode()} for $url" }
        return res.body()
    }

    /** The Location header of a redirect, used to resolve shortener codes. */
    fun redirectTarget(url: String): String? =
        noRedirect.send(request(url), HttpResponse.BodyHandlers.discarding()).headers().firstValue("Location").orElse(null)

    fun download(url: String, to: File) {
        val res = client.send(request(url), HttpResponse.BodyHandlers.ofFile(to.toPath()))
        check(res.statusCode() in 200..299) { "HTTP ${res.statusCode()} for $url" }
    }
}
