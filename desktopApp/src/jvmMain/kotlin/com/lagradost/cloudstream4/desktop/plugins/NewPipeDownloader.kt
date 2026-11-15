package com.lagradost.cloudstream4.desktop.plugins

import com.lagradost.cloudstream3.USER_AGENT
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.util.concurrent.TimeUnit

/**
 * HTTP transport for NewPipeExtractor, which the YouTube extension and trailer extractors rely on. The Android app
 * registers one at startup; without it every NewPipe call fails with "downloader is null".
 */
object NewPipeDownloader : Downloader() {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    private val installed = java.util.concurrent.atomic.AtomicBoolean()

    /** Registers this downloader with NewPipe; later calls do nothing. */
    fun install() { if (installed.compareAndSet(false, true)) NewPipe.init(this) }

    override fun execute(request: Request): Response {
        val builder = okhttp3.Request.Builder().url(request.url()).header("User-Agent", USER_AGENT)
            .method(request.httpMethod(), request.dataToSend()?.toRequestBody())
        for ((name, values) in request.headers()) {
            builder.removeHeader(name)
            values.forEach { builder.addHeader(name, it) }
        }
        client.newCall(builder.build()).execute().use { res ->
            if (res.code == 429) throw ReCaptchaException("reCaptcha Challenge requested", request.url())
            return Response(res.code, res.message, res.headers.toMultimap(), res.body.string(), res.request.url.toString())
        }
    }
}
