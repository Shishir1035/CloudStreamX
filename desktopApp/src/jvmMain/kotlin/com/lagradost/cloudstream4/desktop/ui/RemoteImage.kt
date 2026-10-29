package com.lagradost.cloudstream4.desktop.ui

import com.lagradost.cloudstream4.desktop.repo.safeUri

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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import org.jetbrains.skia.Image as SkiaImage
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Remote image cache. Images are downloaded a few at a time, decoded off the UI thread and shrunk to the size they are
 * shown at: drawing a 3000 px poster into a 130 px tile on every frame is what makes scrolling stutter.
 */
private object ImageCache {
    private val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(10)).build()
    private val gate = Semaphore(6)
    private val cache = object : LinkedHashMap<String, ImageBitmap>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 400
    }

    @Synchronized private fun cached(key: String) = cache[key]
    @Synchronized private fun store(key: String, image: ImageBitmap) { cache[key] = image }

    suspend fun load(url: String, headers: Map<String, String>?, maxSize: Int): ImageBitmap? {
        val key = "$maxSize|$url"
        cached(key)?.let { return it }
        return gate.withPermit {
            cached(key) ?: withContext(Dispatchers.IO) {
                runCatching {
                    val req = HttpRequest.newBuilder(safeUri(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", "CloudStream-Desktop")
                    headers?.forEach { (k, v) -> runCatching { req.header(k, v) } }
                    val body = client.send(req.build(), HttpResponse.BodyHandlers.ofByteArray()).body()
                    shrink(SkiaImage.makeFromEncoded(body), maxSize).toComposeImageBitmap().also { store(key, it) }
                }.getOrNull()
            }
        }
    }

    /** Scales so the longest side is at most [maxSize]; smaller images are kept as they are. */
    private fun shrink(image: SkiaImage, maxSize: Int): SkiaImage {
        val longest = maxOf(image.width, image.height)
        if (longest <= maxSize) return image
        val scale = maxSize.toFloat() / longest
        val w = (image.width * scale).toInt().coerceAtLeast(1)
        val h = (image.height * scale).toInt().coerceAtLeast(1)
        val surface = Surface.makeRasterN32Premul(w, h)
        surface.canvas.drawImageRect(image, Rect.makeWH(image.width.toFloat(), image.height.toFloat()), Rect.makeWH(w.toFloat(), h.toFloat()), SamplingMode.LINEAR, null, true)
        return surface.makeImageSnapshot().also { surface.close(); image.close() }
    }
}

/**
 * @param displaySize the longest side the image is shown at. Images are decoded to exactly that many screen pixels
 * (respecting display scaling): larger bitmaps waste memory and overflow the GPU texture cache, which then
 * re-uploads images while scrolling and causes stutter.
 */
@Composable
fun RemoteImage(url: String?, modifier: Modifier = Modifier, headers: Map<String, String>? = null, contentScale: ContentScale = ContentScale.Crop, displaySize: Dp = 220.dp) {
    // Rounded up to 32 px steps so slightly different sizes share one cached bitmap
    val maxSize = with(LocalDensity.current) { ((displaySize.toPx() + 31) / 32).toInt() * 32 }
    val image by produceState<ImageBitmap?>(null, url, maxSize) { value = url?.takeIf { it.startsWith("http") }?.let { ImageCache.load(it, headers, maxSize) } }
    val loaded = image
    if (loaded != null) Image(loaded, null, modifier, contentScale = contentScale)
    else Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
}
