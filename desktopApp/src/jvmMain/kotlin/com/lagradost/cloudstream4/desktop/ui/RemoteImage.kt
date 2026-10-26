package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** Small in-memory image cache + loader; posters are the only remote images the app shows. */
private object ImageCache {
    private val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(10)).build()
    private val cache = object : LinkedHashMap<String, ImageBitmap>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 300
    }

    @Synchronized private fun cached(url: String) = cache[url]
    @Synchronized private fun store(url: String, image: ImageBitmap) { cache[url] = image }

    suspend fun load(url: String, headers: Map<String, String>?): ImageBitmap? {
        cached(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", "CloudStream-Desktop")
                headers?.forEach { (k, v) -> runCatching { req.header(k, v) } }
                val body = client.send(req.build(), HttpResponse.BodyHandlers.ofByteArray()).body()
                SkiaImage.makeFromEncoded(body).toComposeImageBitmap().also { store(url, it) }
            }.getOrNull()
        }
    }
}

@Composable
fun RemoteImage(url: String?, modifier: Modifier = Modifier, headers: Map<String, String>? = null, contentScale: ContentScale = ContentScale.Crop) {
    val image by produceState<ImageBitmap?>(null, url) { value = url?.takeIf { it.startsWith("http") }?.let { ImageCache.load(it, headers) } }
    val loaded = image
    if (loaded != null) Image(loaded, null, modifier, contentScale = contentScale)
    else Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
}
